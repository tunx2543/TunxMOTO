package com.example.firebase

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Unwraps nested ContextWrappers to safely locate the hosting ComponentActivity
 * required by Jetpack Credential Manager.
 */
tailrec fun Context?.findActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun resolveWebClientId(context: Context): String {
    val resId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName
    )
    return if (resId != 0) context.getString(resId) else ""
}

/**
 * Attempts silent Google Sign-In on startup using GetGoogleIdOption.
 * Never displays an error banner if the user has no cached account or dismisses silently.
 */
suspend fun attemptAutoSignIn(context: Context): FirebaseUser? {
    val existing = Firebase.auth.currentUser
    if (existing != null) return existing
    val activity = context.findActivity() ?: return null
    val webClientId = resolveWebClientId(context)
    if (webClientId.isBlank()) return null

    return try {
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(webClientId)
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        val result = CredentialManager.create(activity).getCredential(activity, request)
        exchangeCredentialForFirebaseUser(result.credential)
    } catch (e: CancellationException) {
        throw e
    } catch (_: NoCredentialException) {
        null
    } catch (_: GetCredentialCancellationException) {
        null
    } catch (_: GetCredentialException) {
        null
    } catch (_: Exception) {
        null
    }
}

/**
 * Explicit interactive Google Sign-In flow invoked from a button tap.
 * Strictly uses GetSignInWithGoogleOption via Jetpack Credential Manager.
 */
suspend fun signInWithGoogle(context: Context): Result<FirebaseUser> {
    val activity = context.findActivity()
        ?: return Result.failure(IllegalStateException("ไม่พบหน้าจอ Activity สำหรับเปิด Google Sign-In"))
    val webClientId = resolveWebClientId(context)
    if (webClientId.isBlank()) {
        return Result.failure(IllegalStateException("ไม่พบค่า default_web_client_id กรุณาตรวจสอบการตั้งค่า Firebase"))
    }
    return try {
        val option = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        val result = CredentialManager.create(activity).getCredential(activity, request)
        val user = exchangeCredentialForFirebaseUser(result.credential)
            ?: return Result.failure(IllegalStateException("ไม่สามารถยืนยันตัวตนบัญชี Google ได้"))
        Result.success(user)
    } catch (e: CancellationException) {
        throw e
    } catch (_: GetCredentialCancellationException) {
        Result.failure(IllegalStateException("ยกเลิกการเข้าสู่ระบบด้วย Google"))
    } catch (e: GetCredentialException) {
        Result.failure(IllegalStateException("เข้าสู่ระบบไม่สำเร็จ: ${e.message ?: "โปรดลองอีกครั้ง"}"))
    } catch (e: Exception) {
        Result.failure(e)
    }
}

private suspend fun exchangeCredentialForFirebaseUser(credential: androidx.credentials.Credential): FirebaseUser? {
    if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        val googleId = GoogleIdTokenCredential.createFrom(credential.data)
        val authCredential = GoogleAuthProvider.getCredential(googleId.idToken, null)
        return Firebase.auth.signInWithCredential(authCredential).await().user
    }
    return null
}

/**
 * Signs out from Firebase Auth and clears Credential Manager state under NonCancellable
 * so the coroutine cleanup cannot be interrupted mid-transition.
 */
suspend fun signOutGoogle(context: Context) {
    withContext(NonCancellable) {
        runCatching { Firebase.auth.signOut() }
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }
}

@Composable
fun GoogleSignInButton(
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "เข้าสู่ระบบด้วย Google"
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = ChassisSurfaceHigh,
            contentColor = TextPrimary
        ),
        border = BorderStroke(1.dp, ChassisOutline),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("google_sign_in_btn")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = TextPrimary
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = if (isLoading) "กำลังเข้าสู่ระบบ..." else label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
