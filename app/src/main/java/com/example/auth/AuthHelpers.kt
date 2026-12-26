package com.example.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError(context.getString(R.string.auth_error_missing_client_id))
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val activityContext = context as? Activity
                ?: throw IllegalStateException("Activity context required for CredentialManager")
            val cred = credentialManager.getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError(context.getString(R.string.auth_error_generic))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: context.getString(R.string.auth_error_generic))
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

enum class EmailAuthError {
    INVALID_CREDENTIALS,
    EMAIL_ALREADY_IN_USE,
    WEAK_PASSWORD,
    INVALID_EMAIL,
    NETWORK,
    TOO_MANY_REQUESTS,
    RECENT_LOGIN_REQUIRED,
    USER_NOT_FOUND,
    GENERIC
}

class AuthFailureException(
    val error: EmailAuthError,
    cause: Throwable? = null
) : Exception(cause?.message, cause)

enum class EmailFormValidationError {
    EMPTY_NAME,
    INVALID_EMAIL,
    WEAK_PASSWORD,
    PASSWORD_MISMATCH,
    CURRENT_PASSWORD_REQUIRED,
    SAME_PASSWORD
}

object EmailAuthValidator {
    private val emailRegex = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    fun isValidEmail(raw: String): Boolean = emailRegex.matches(raw.trim())

    fun validateSignIn(email: String, password: String): EmailFormValidationError? = when {
        !isValidEmail(email) -> EmailFormValidationError.INVALID_EMAIL
        password.length < MIN_PASSWORD_LENGTH -> EmailFormValidationError.WEAK_PASSWORD
        else -> null
    }

    fun validateRegister(
        displayName: String,
        email: String,
        password: String,
        confirmPassword: String
    ): EmailFormValidationError? = when {
        displayName.trim().isEmpty() -> EmailFormValidationError.EMPTY_NAME
        !isValidEmail(email) -> EmailFormValidationError.INVALID_EMAIL
        password.length < MIN_PASSWORD_LENGTH -> EmailFormValidationError.WEAK_PASSWORD
        password != confirmPassword -> EmailFormValidationError.PASSWORD_MISMATCH
        else -> null
    }

    fun validateChangePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): EmailFormValidationError? = when {
        currentPassword.isEmpty() -> EmailFormValidationError.CURRENT_PASSWORD_REQUIRED
        newPassword.length < MIN_PASSWORD_LENGTH -> EmailFormValidationError.WEAK_PASSWORD
        newPassword != confirmPassword -> EmailFormValidationError.PASSWORD_MISMATCH
        currentPassword == newPassword -> EmailFormValidationError.SAME_PASSWORD
        else -> null
    }

    const val MIN_PASSWORD_LENGTH = 6
}

fun com.google.firebase.auth.FirebaseUser.hasPasswordProvider(): Boolean =
    providerData.any { it.providerId == com.google.firebase.auth.EmailAuthProvider.PROVIDER_ID }

fun com.google.firebase.auth.FirebaseUser.hasGoogleProvider(): Boolean =
    providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }

fun mapFirebaseAuthErrorCode(errorCode: String?, throwable: Throwable? = null): EmailAuthError {
    return when {
        throwable is com.google.firebase.auth.FirebaseAuthUserCollisionException ->
            EmailAuthError.EMAIL_ALREADY_IN_USE
        throwable is com.google.firebase.auth.FirebaseAuthWeakPasswordException ->
            EmailAuthError.WEAK_PASSWORD
        throwable is com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException ->
            EmailAuthError.RECENT_LOGIN_REQUIRED
        throwable is com.google.firebase.auth.FirebaseAuthInvalidUserException ->
            EmailAuthError.USER_NOT_FOUND
        throwable is com.google.firebase.auth.FirebaseAuthInvalidCredentialsException -> {
            if (errorCode == "ERROR_INVALID_EMAIL" || throwable.errorCode == "ERROR_INVALID_EMAIL") {
                EmailAuthError.INVALID_EMAIL
            } else {
                EmailAuthError.INVALID_CREDENTIALS
            }
        }
        throwable is com.google.firebase.FirebaseTooManyRequestsException ->
            EmailAuthError.TOO_MANY_REQUESTS
        throwable is com.google.firebase.FirebaseNetworkException ->
            EmailAuthError.NETWORK
        errorCode == "ERROR_EMAIL_ALREADY_IN_USE" -> EmailAuthError.EMAIL_ALREADY_IN_USE
        errorCode == "ERROR_WEAK_PASSWORD" -> EmailAuthError.WEAK_PASSWORD
        errorCode == "ERROR_INVALID_EMAIL" -> EmailAuthError.INVALID_EMAIL
        errorCode == "ERROR_WRONG_PASSWORD" ||
            errorCode == "ERROR_INVALID_CREDENTIAL" ||
            errorCode == "INVALID_LOGIN_CREDENTIALS" -> EmailAuthError.INVALID_CREDENTIALS
        errorCode == "ERROR_REQUIRES_RECENT_LOGIN" -> EmailAuthError.RECENT_LOGIN_REQUIRED
        errorCode == "ERROR_USER_NOT_FOUND" -> EmailAuthError.USER_NOT_FOUND
        errorCode == "ERROR_TOO_MANY_REQUESTS" -> EmailAuthError.TOO_MANY_REQUESTS
        else -> EmailAuthError.GENERIC
    }
}

fun mapFirebaseAuthError(throwable: Throwable): EmailAuthError =
    mapFirebaseAuthErrorCode(errorCode = null, throwable = throwable)

fun resolveAuthErrorText(
    resources: android.content.res.Resources,
    error: EmailAuthError
): String = when (error) {
    EmailAuthError.INVALID_CREDENTIALS -> resources.getString(R.string.auth_error_invalid_credentials)
    EmailAuthError.EMAIL_ALREADY_IN_USE -> resources.getString(R.string.auth_error_email_in_use)
    EmailAuthError.WEAK_PASSWORD -> resources.getString(R.string.auth_error_weak_password)
    EmailAuthError.INVALID_EMAIL -> resources.getString(R.string.auth_error_invalid_email)
    EmailAuthError.NETWORK -> resources.getString(R.string.auth_error_network)
    EmailAuthError.TOO_MANY_REQUESTS -> resources.getString(R.string.auth_error_too_many_requests)
    EmailAuthError.RECENT_LOGIN_REQUIRED -> resources.getString(R.string.auth_error_recent_login)
    EmailAuthError.USER_NOT_FOUND -> resources.getString(R.string.auth_error_user_not_found)
    EmailAuthError.GENERIC -> resources.getString(R.string.auth_error_generic)
}

suspend fun signInWithEmailPassword(
    email: String,
    password: String
): Result<com.google.firebase.auth.FirebaseUser> = runCatchingAuth {
    val cleanEmail = email.trim().lowercase()
    val result = Firebase.auth
        .signInWithEmailAndPassword(cleanEmail, password)
        .await()
    result.user ?: throw AuthFailureException(EmailAuthError.GENERIC)
}

suspend fun registerWithEmailPassword(
    displayName: String,
    email: String,
    password: String,
    languageTag: String
): Result<com.google.firebase.auth.FirebaseUser> = runCatchingAuth {
    // Run inside NonCancellable because AuthStateListener immediately unmounts
    // AuthScreen after createUserWithEmailAndPassword succeeds, which otherwise
    // cancels rememberCoroutineScope() before sendEmailVerification() is called.
    withContext(NonCancellable) {
        val auth = Firebase.auth
        auth.setLanguageCode(languageTag)
        val cleanEmail = email.trim().lowercase()
        val cleanName = displayName.trim().take(80)

        val result = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
        val user = result.user ?: throw AuthFailureException(EmailAuthError.GENERIC)

        if (cleanName.isNotEmpty()) {
            try {
                val profileUpdate = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                    .setDisplayName(cleanName)
                    .build()
                user.updateProfile(profileUpdate).await()
            } catch (e: Exception) {
                Log.w("Auth", "Failed to update displayName after registration", e)
            }
        }

        user.sendEmailVerification().await()
        Log.i("Auth", "Verification email sent for uid=${user.uid}")

        try {
            user.reload().await()
        } catch (e: Exception) {
            Log.w("Auth", "Failed to reload user after registration", e)
        }
        auth.currentUser ?: user
    }
}

suspend fun sendPasswordReset(
    email: String,
    languageTag: String
): Result<Unit> = runCatchingAuth {
    val auth = Firebase.auth
    auth.setLanguageCode(languageTag)
    auth.sendPasswordResetEmail(email.trim().lowercase()).await()
}

suspend fun resendVerificationEmail(
    languageTag: String
): Result<Unit> = runCatchingAuth {
    withContext(NonCancellable) {
        val auth = Firebase.auth
        auth.setLanguageCode(languageTag)
        val user = auth.currentUser ?: throw AuthFailureException(EmailAuthError.USER_NOT_FOUND)
        user.sendEmailVerification().await()
        Log.i("Auth", "Verification email resent for uid=${user.uid}")
    }
}

suspend fun reloadAndCheckEmailVerified(): Result<Boolean> = runCatchingAuth {
    withContext(NonCancellable) {
        val auth = Firebase.auth
        val user = auth.currentUser ?: return@withContext false
        user.reload().await()
        val verified = auth.currentUser?.isEmailVerified == true
        if (verified) {
            auth.currentUser?.getIdToken(true)?.await()
        }
        verified
    }
}

suspend fun reauthenticateWithPassword(currentPassword: String): Result<Unit> = runCatchingAuth {
    val user = Firebase.auth.currentUser ?: throw AuthFailureException(EmailAuthError.USER_NOT_FOUND)
    val email = user.email ?: throw AuthFailureException(EmailAuthError.INVALID_EMAIL)
    val credential = com.google.firebase.auth.EmailAuthProvider.getCredential(email, currentPassword)
    user.reauthenticate(credential).await()
}

suspend fun reauthenticateWithGoogle(
    context: Context,
    credentialManager: CredentialManager
): Result<Unit> = runCatchingAuth {
    val user = Firebase.auth.currentUser ?: throw AuthFailureException(EmailAuthError.USER_NOT_FOUND)
    val activity = context as? Activity
        ?: throw IllegalStateException("Activity context required for Google re-authentication")
    val clientId = context.getString(R.string.default_web_client_id)
    val option = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(option)
        .build()
    val cred = credentialManager.getCredential(activity, request).credential
    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        user.reauthenticate(GoogleAuthProvider.getCredential(token, null)).await()
    } else {
        throw AuthFailureException(EmailAuthError.GENERIC)
    }
}

suspend fun changeUserPassword(
    currentPassword: String,
    newPassword: String
): Result<Unit> = runCatchingAuth {
    val user = Firebase.auth.currentUser ?: throw AuthFailureException(EmailAuthError.USER_NOT_FOUND)
    val email = user.email ?: throw AuthFailureException(EmailAuthError.INVALID_EMAIL)
    user.reauthenticate(com.google.firebase.auth.EmailAuthProvider.getCredential(email, currentPassword)).await()
    user.updatePassword(newPassword).await()
}

suspend fun deleteFirebaseAuthAccount(): Result<Unit> = runCatchingAuth {
    val user = Firebase.auth.currentUser ?: throw AuthFailureException(EmailAuthError.USER_NOT_FOUND)
    user.delete().await()
}

private suspend fun <T> runCatchingAuth(block: suspend () -> T): Result<T> {
    return try {
        Result.success(block())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: AuthFailureException) {
        Result.failure(e)
    } catch (e: Throwable) {
        Log.w("Auth", "Email/Password auth operation failed", e)
        Result.failure(AuthFailureException(mapFirebaseAuthError(e), e))
    }
}
