package com.example.hardware

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import com.example.domain.EcuMapEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Real Android hardware reader for USB-OTG serial/K-Line adapters and Bluetooth SPP (ELM327).
 * Strictly reports real hardware state and responses — never injects fake or simulated telemetry.
 */
class LiveDiagnosticClient(private val context: Context) {

    private val usbManager: UsbManager? =
        context.getSystemService(Context.USB_SERVICE) as? UsbManager
    private val bluetoothAdapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private var btSocket: BluetoothSocket? = null
    private var btIn: InputStream? = null
    private var btOut: OutputStream? = null

    private var usbConnection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var usbInEp: UsbEndpoint? = null
    private var usbOutEp: UsbEndpoint? = null

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B4375")
    private val ioMutex = Mutex()

    fun scanUsbDevices(): List<HardwareDeviceItem> {
        val manager = usbManager ?: return emptyList()
        return manager.deviceList.values.map { device ->
            val name = device.productName?.takeIf { it.isNotBlank() }
                ?: ObdProtocols.describeUsbChip(device.vendorId)
            val detail = String.format(
                "VID:%04X PID:%04X · %s",
                device.vendorId,
                device.productId,
                ObdProtocols.describeUsbChip(device.vendorId)
            )
            HardwareDeviceItem(
                id = "usb_${device.deviceName}",
                name = name,
                detail = detail,
                transport = ConnectionTransport.USB_OTG_FTDI,
                vendorId = device.vendorId,
                productId = device.productId
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun scanPairedBluetoothDevices(): Result<List<HardwareDeviceItem>> {
        val adapter = bluetoothAdapter
            ?: return Result.failure(IllegalStateException("อุปกรณ์นี้ไม่รองรับ Bluetooth"))
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("กรุณาเปิด Bluetooth ก่อนค้นหาอแดปเตอร์ OBD2"))
        }
        return runCatching {
            adapter.bondedDevices.orEmpty().map { dev ->
                HardwareDeviceItem(
                    id = "bt_${dev.address}",
                    name = dev.name ?: "อุปกรณ์ Bluetooth",
                    detail = dev.address,
                    transport = ConnectionTransport.BLUETOOTH_SPP,
                    macAddress = dev.address
                )
            }
        }
    }

    fun requestUsbPermission(deviceItem: HardwareDeviceItem): Boolean {
        val manager = usbManager ?: return false
        val usbDevice = manager.deviceList.values.firstOrNull {
            "usb_${it.deviceName}" == deviceItem.id
        } ?: return false
        if (manager.hasPermission(usbDevice)) return true
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else 0
        val intent = Intent("com.aistudio.mototune.USB_PERMISSION").setPackage(context.packageName)
        val pendingIntent = PendingIntent.getBroadcast(context, 0, intent, flags)
        manager.requestPermission(usbDevice, pendingIntent)
        return false
    }

    @SuppressLint("MissingPermission")
    suspend fun connectBluetooth(macAddress: String, onLog: (String) -> Unit): Result<Unit> =
        withContext(Dispatchers.IO) {
            disconnect()
            val adapter = bluetoothAdapter
                ?: return@withContext Result.failure(IllegalStateException("ไม่พบโมดูล Bluetooth"))
            runCatching {
                val device: BluetoothDevice = adapter.getRemoteDevice(macAddress)
                val socket = device.createRfcommSocketToServiceRecord(sppUuid)
                adapter.cancelDiscovery()
                onLog("กำลังเชื่อม RFCOMM SPP → ${device.name ?: macAddress}")
                socket.connect()
                btSocket = socket
                btIn = socket.inputStream
                btOut = socket.outputStream
                onLog("ส่ง ATZ / ATE0 / ATL0 / ATS0 / ATSP0")
                sendAndRead("ATZ", 1200L)
                sendAndRead("ATE0", 400L)
                sendAndRead("ATL0", 400L)
                sendAndRead("ATS0", 400L)
                val sp = sendAndRead("ATSP0", 700L)
                onLog("ELM327 พร้อมใช้งาน (${sp.ifBlank { "OK" }})")
                Unit
            }.onFailure { disconnect() }
        }

    suspend fun connectUsb(deviceItem: HardwareDeviceItem, onLog: (String) -> Unit): Result<Unit> =
        withContext(Dispatchers.IO) {
            disconnect()
            val manager = usbManager
                ?: return@withContext Result.failure(IllegalStateException("อุปกรณ์ไม่รองรับ USB Host (OTG)"))
            val usbDevice: UsbDevice = manager.deviceList.values.firstOrNull {
                "usb_${it.deviceName}" == deviceItem.id
            } ?: return@withContext Result.failure(IllegalStateException("ไม่พบสาย USB ที่เลือกแล้ว กรุณาสแกนใหม่"))

            if (!manager.hasPermission(usbDevice)) {
                requestUsbPermission(deviceItem)
                return@withContext Result.failure(
                    IllegalStateException("กรุณากดอนุญาตการใช้ USB บนหน้าต่างระบบแล้วลองเชื่อมต่ออีกครั้ง")
                )
            }

            runCatching {
                val iface = (0 until usbDevice.interfaceCount)
                    .map { usbDevice.getInterface(it) }
                    .firstOrNull { it.endpointCount >= 2 }
                    ?: error("ไม่พบอินเทอร์เฟซ Serial/Bulk บนอุปกรณ์ USB นี้")

                var inEp: UsbEndpoint? = null
                var outEp: UsbEndpoint? = null
                for (i in 0 until iface.endpointCount) {
                    val ep = iface.getEndpoint(i)
                    if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                        if (ep.direction == UsbConstants.USB_DIR_IN) inEp = ep
                        else outEp = ep
                    }
                }
                if (inEp == null || outEp == null) {
                    error("อุปกรณ์ USB นี้ไม่มีช่องทาง Bulk IN/OUT ที่รองรับ")
                }

                val conn = manager.openDevice(usbDevice)
                    ?: error("เปิดการเชื่อมต่อ USB ไม่สำเร็จ")
                if (!conn.claimInterface(iface, true)) {
                    conn.close()
                    error("ไม่สามารถยึดสิทธิ์พอร์ต USB ได้")
                }

                // Attempt standard FTDI / CDC baud initialization if applicable (10400 bps K-Line / 38400 ELM)
                if (usbDevice.vendorId == 0x0403) {
                    // FTDI reset + baud divisor for 10,400 bps (3,000,000 / 10,400 ≈ 288 = 0x0120)
                    conn.controlTransfer(0x40, 0x00, 0x0000, 0, null, 0, 500)
                    conn.controlTransfer(0x40, 0x03, 0x0120, 0, null, 0, 500)
                    conn.controlTransfer(0x40, 0x04, 0x0008, 0, null, 0, 500) // 8N1
                    onLog("ตั้งค่า FTDI → 10,400 bps (8N1) สำหรับ K-Line")
                }

                usbConnection = conn
                usbInterface = iface
                usbInEp = inEp
                usbOutEp = outEp
                onLog("เปิดพอร์ต USB สำเร็จ: ${deviceItem.name}")
                Unit
            }.onFailure { disconnect() }
        }

    suspend fun queryMode01(pidCommand: String): String = withContext(Dispatchers.IO) {
        sendAndRead(pidCommand, 350L)
    }

    suspend fun readDtcCodes(): List<DtcCode> = withContext(Dispatchers.IO) {
        val raw = sendAndRead("03", 700L)
        ObdProtocols.parseDtcResponse(raw)
    }

    suspend fun clearDtcCodes(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = sendAndRead("04", 700L)
            if (raw.isBlank()) error("ไม่ได้รับการตอบกลับจากกล่อง ECU")
            raw
        }
    }

    suspend fun readFreezeFrame(): FreezeFrameSnapshot = withContext(Dispatchers.IO) {
        val pids = listOf("020C00", "021100", "020500", "020B00", "020600", "020D00")
        var snapshot = FreezeFrameSnapshot()
        val rawParts = mutableListOf<String>()
        for (cmd in pids) {
            val raw = sendAndRead(cmd, 450L)
            if (raw.isNotBlank()) {
                rawParts.add("$cmd:$raw")
                snapshot = ObdProtocols.applyMode02Response(snapshot, raw)
            }
        }
        snapshot.copy(rawSummary = rawParts.joinToString(" | ").take(320))
    }

    suspend fun detectSupportedPids(): Set<Int> = withContext(Dispatchers.IO) {
        val found = mutableSetOf<Int>()
        for (cmd in listOf("0100", "0120", "0140")) {
            val raw = sendAndRead(cmd, 500L)
            if (raw.isNotBlank()) {
                found.addAll(ObdProtocols.parseSupportedPids(raw))
            }
        }
        found
    }

    suspend fun readPendingDtcCodes(): List<DtcCode> = withContext(Dispatchers.IO) {
        val raw = sendAndRead("07", 700L)
        ObdProtocols.parseDtcResponseForMode(raw, 0x47)
    }

    suspend fun readPermanentDtcCodes(): List<DtcCode> = withContext(Dispatchers.IO) {
        val raw = sendAndRead("0A", 700L)
        ObdProtocols.parseDtcResponseForMode(raw, 0x4A)
    }

    suspend fun readReadinessInfo(): ReadinessInfo = withContext(Dispatchers.IO) {
        var info = ReadinessInfo()
        val r01 = sendAndRead("0101", 500L)
        if (r01.isNotBlank()) info = ObdProtocols.parseReadiness0101(info, r01)
        val r31 = sendAndRead("0131", 450L)
        if (r31.isNotBlank()) info = ObdProtocols.applyDistance0121Or0131(info, r31)
        val r21 = sendAndRead("0121", 450L)
        if (r21.isNotBlank()) info = ObdProtocols.applyDistance0121Or0131(info, r21)
        info
    }

    suspend fun readVehicleInfo(): VehicleInfo = withContext(Dispatchers.IO) {
        val vinRaw = sendAndRead("0902", 900L)
        val calRaw = sendAndRead("0904", 900L)
        VehicleInfo(
            vin = if (vinRaw.isNotBlank()) ObdProtocols.parseMode09Ascii(vinRaw, 0x02) else null,
            calibrationId = if (calRaw.isNotBlank()) ObdProtocols.parseMode09Ascii(calRaw, 0x04) else null,
            rawSummary = listOf(vinRaw, calRaw).filter { it.isNotBlank() }.joinToString(" | ").take(240)
        )
    }

    suspend fun sendHondaKlineInit(onLog: (String) -> Unit): Result<String> =
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val conn = usbConnection
                val outEp = usbOutEp
                val inEp = usbInEp
                if (conn == null || outEp == null || inEp == null) {
                    return@withLock Result.failure(
                        IllegalStateException("กรุณาเชื่อมต่อสาย USB-OTG FTDI ก่อนส่งคำสั่ง K-Line")
                    )
                }
                runCatching {
                    val wakeBytes = ObdProtocols.HONDA_WAKEUP_CMD.map { it.toByte() }.toByteArray()
                    val initBytes = ObdProtocols.HONDA_INIT_CMD.map { it.toByte() }.toByteArray()
                    onLog("TX → ${EcuMapEngine.formatHexPacket(ObdProtocols.HONDA_WAKEUP_CMD)}")
                    val wakeTx = conn.bulkTransfer(outEp, wakeBytes, wakeBytes.size, 400)
                    if (wakeTx < 0) throw IOException("ส่งคำสั่ง Wake-up ผ่านสาย USB ไม่สำเร็จ")
                    Thread.sleep(120L)
                    onLog("TX → ${EcuMapEngine.formatHexPacket(ObdProtocols.HONDA_INIT_CMD)}")
                    val initTx = conn.bulkTransfer(outEp, initBytes, initBytes.size, 400)
                    if (initTx < 0) throw IOException("ส่งคำสั่ง Init ผ่านสาย USB ไม่สำเร็จ")
                    val buf = ByteArray(64)
                    val readCount = conn.bulkTransfer(inEp, buf, buf.size, 600)
                    if (readCount > 0) {
                        val rxHex = buf.take(readCount).map { it.toInt() and 0xFF }
                        val msg = EcuMapEngine.formatHexPacket(rxHex)
                        onLog("RX ← $msg")
                        msg
                    } else {
                        "ไม่มีสัญญาณตอบกลับ (ตรวจปลั๊ก DLC 4-pin และเปิดสวิตช์กุญแจ ON)"
                    }
                }
            }
        }

    fun isConnected(): Boolean = (btSocket?.isConnected == true) || (usbConnection != null)

    fun disconnect() {
        runCatching { btIn?.close() }
        runCatching { btOut?.close() }
        runCatching { btSocket?.close() }
        btIn = null
        btOut = null
        btSocket = null

        val conn = usbConnection
        val iface = usbInterface
        if (conn != null && iface != null) {
            runCatching { conn.releaseInterface(iface) }
        }
        runCatching { conn?.close() }
        usbConnection = null
        usbInterface = null
        usbInEp = null
        usbOutEp = null
    }

    private suspend fun sendAndRead(command: String, timeoutMs: Long): String = ioMutex.withLock {
        val payload = (command + "\r").toByteArray(Charsets.US_ASCII)
        val outStream = btOut
        val inStream = btIn
        if (outStream != null && inStream != null) {
            try {
                // Flush any stale bytes left over from a previous timed-out response
                val drainBuf = ByteArray(128)
                while (inStream.available() > 0) {
                    inStream.read(drainBuf)
                }
                outStream.write(payload)
                outStream.flush()
                val deadline = System.currentTimeMillis() + timeoutMs
                val sb = StringBuilder()
                val buf = ByteArray(128)
                while (System.currentTimeMillis() < deadline) {
                    val available = inStream.available()
                    if (available > 0) {
                        val n = inStream.read(buf)
                        if (n < 0) throw IOException("การเชื่อมต่อ Bluetooth หลุดระหว่างอ่านข้อมูล")
                        if (n > 0) {
                            val chunk = String(buf, 0, n, Charsets.US_ASCII)
                            sb.append(chunk)
                            if (chunk.contains('>')) break
                        }
                    } else {
                        Thread.sleep(20L)
                    }
                }
                return@withLock sb.toString().replace("\r", " ").replace("\n", " ").trim()
            } catch (e: IOException) {
                disconnect()
                throw IOException("การเชื่อมต่อ Bluetooth OBD2 ขาดหาย กรุณาต่อใหม่อีกครั้ง", e)
            }
        }

        val conn = usbConnection
        val outEp = usbOutEp
        val inEp = usbInEp
        if (conn != null && outEp != null && inEp != null) {
            val tx = conn.bulkTransfer(outEp, payload, payload.size, timeoutMs.toInt())
            if (tx < 0) {
                disconnect()
                throw IOException("สาย USB-OTG หลุดการเชื่อมต่อ กรุณาเสียบและสแกนใหม่")
            }
            val deadline = System.currentTimeMillis() + timeoutMs
            val sb = StringBuilder()
            val buf = ByteArray(128)
            while (System.currentTimeMillis() < deadline) {
                val remaining = (deadline - System.currentTimeMillis()).toInt().coerceIn(50, 250)
                val n = conn.bulkTransfer(inEp, buf, buf.size, remaining)
                if (n > 0) {
                    val chunk = String(buf, 0, n, Charsets.US_ASCII)
                    sb.append(chunk)
                    if (chunk.contains('>')) break
                } else if (sb.isNotEmpty()) {
                    break
                }
            }
            return@withLock sb.toString().replace("\r", " ").replace("\n", " ").trim()
        }
        ""
    }
}
