package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class LogStreamState<T>(
    val items: List<T> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

/**
 * Cloud Firestore repository for owner-private Service & Fuel logs.
 * Strictly binds to the provisioned named database ID and gates all access behind Auth UID.
 */
class MaintenanceRepository(context: Context) {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )

    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("กรุณาเข้าสู่ระบบด้วย Google ก่อนบันทึกข้อมูลขึ้นคลาวด์")

    private fun serviceCollection(uid: String) =
        db.collection("users").document(uid).collection("serviceLogs")

    private fun fuelCollection(uid: String) =
        db.collection("users").document(uid).collection("fuelLogs")

    fun observeServiceLogs(uid: String): Flow<LogStreamState<ServiceLogEntry>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(LogStreamState(items = emptyList(), isLoading = false))
            close()
            return@callbackFlow
        }
        trySend(LogStreamState(isLoading = true))
        val path = "users/$uid/serviceLogs"
        val listener = serviceCollection(uid)
            .orderBy("mileageKm", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    val mapped = handleFirestoreError(error, OperationType.LIST, path)
                    trySend(
                        LogStreamState(
                            items = emptyList(),
                            isLoading = false,
                            errorMessage = mapped.message ?: "โหลดประวัติซ่อมบำรุงไม่สำเร็จ"
                        )
                    )
                    return@addSnapshotListener
                }
                val items = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    doc.toServiceLogOrNull()
                }
                trySend(LogStreamState(items = items, isLoading = false, errorMessage = null))
            }
        awaitClose { listener.remove() }
    }

    fun observeFuelLogs(uid: String): Flow<LogStreamState<FuelLogEntry>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(LogStreamState(items = emptyList(), isLoading = false))
            close()
            return@callbackFlow
        }
        trySend(LogStreamState(isLoading = true))
        val path = "users/$uid/fuelLogs"
        val listener = fuelCollection(uid)
            .orderBy("odometerKm", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    val mapped = handleFirestoreError(error, OperationType.LIST, path)
                    trySend(
                        LogStreamState(
                            items = emptyList(),
                            isLoading = false,
                            errorMessage = mapped.message ?: "โหลดประวัติเติมน้ำมันไม่สำเร็จ"
                        )
                    )
                    return@addSnapshotListener
                }
                val items = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    doc.toFuelLogOrNull()
                }
                trySend(LogStreamState(items = items, isLoading = false, errorMessage = null))
            }
        awaitClose { listener.remove() }
    }

    suspend fun addServiceLog(
        partName: String,
        category: String,
        mileageKm: Int,
        intervalKm: Int,
        costThb: Double,
        note: String
    ): Result<String> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docRef = serviceCollection(uid).document()
        val data = mapOf(
            "userId" to uid,
            "partName" to partName.trim().take(80),
            "category" to category.trim().take(40),
            "mileageKm" to mileageKm.coerceIn(0, 999999),
            "intervalKm" to intervalKm.coerceIn(500, 100000),
            "costThb" to costThb.coerceIn(0.0, 500000.0),
            "note" to note.trim().take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.set(data).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, docRef.path))
        }
    }

    suspend fun deleteServiceLog(logId: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docRef = serviceCollection(uid).document(logId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, docRef.path))
        }
    }

    suspend fun addFuelLog(
        odometerKm: Int,
        liters: Double,
        pricePerLiter: Double,
        totalThb: Double,
        fuelType: String,
        note: String
    ): Result<String> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docRef = fuelCollection(uid).document()
        val data = mapOf(
            "userId" to uid,
            "odometerKm" to odometerKm.coerceIn(0, 999999),
            "liters" to liters.coerceIn(0.01, 100.0),
            "pricePerLiter" to pricePerLiter.coerceIn(0.0, 500.0),
            "totalThb" to totalThb.coerceIn(0.0, 50000.0),
            "fuelType" to fuelType.trim().take(30),
            "note" to note.trim().take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.set(data).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, docRef.path))
        }
    }

    suspend fun deleteFuelLog(logId: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docRef = fuelCollection(uid).document(logId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, docRef.path))
        }
    }

    private fun DocumentSnapshot.toServiceLogOrNull(): ServiceLogEntry? {
        if (!exists()) return null
        return ServiceLogEntry(
            id = id,
            userId = getString("userId").orEmpty(),
            partName = getString("partName").orEmpty(),
            category = getString("category") ?: "engine_oil",
            mileageKm = (getLong("mileageKm") ?: 0L).toInt(),
            intervalKm = (getLong("intervalKm") ?: 2000L).toInt(),
            costThb = getDouble("costThb") ?: (getLong("costThb")?.toDouble() ?: 0.0),
            note = getString("note").orEmpty(),
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun DocumentSnapshot.toFuelLogOrNull(): FuelLogEntry? {
        if (!exists()) return null
        return FuelLogEntry(
            id = id,
            userId = getString("userId").orEmpty(),
            odometerKm = (getLong("odometerKm") ?: 0L).toInt(),
            liters = getDouble("liters") ?: (getLong("liters")?.toDouble() ?: 0.0),
            pricePerLiter = getDouble("pricePerLiter") ?: (getLong("pricePerLiter")?.toDouble() ?: 0.0),
            totalThb = getDouble("totalThb") ?: (getLong("totalThb")?.toDouble() ?: 0.0),
            fuelType = getString("fuelType") ?: "แก๊สโซฮอล์ 95",
            note = getString("note").orEmpty(),
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }
}
