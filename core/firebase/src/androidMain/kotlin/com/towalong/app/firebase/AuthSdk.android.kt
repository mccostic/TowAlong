package com.towalong.app.firebase

import android.annotation.SuppressLint
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.towalong.app.model.AppError
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await

internal actual fun authSdk(): AuthSdk = object : AuthSdk {
    private val auth = FirebaseAuth.getInstance()
    private var verificationId: String? = null
    private var resend: Pair<String, PhoneAuthProvider.ForceResendingToken>? = null

    override val userId: Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }
    override val currentUserId: String? get() = auth.currentUser?.uid
    override val knownName: String? get() = auth.currentUser?.displayName?.ifBlank { null }
    override val knownPhone: String? get() = auth.currentUser?.phoneNumber?.ifBlank { null }

    override suspend fun sendCode(phone: String) = translating {
        suspendCancellableCoroutine { continuation ->
            val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                // Android may read the message itself, before or after onCodeSent.
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    auth.signInWithCredential(credential).addOnCompleteListener { task ->
                        if (!continuation.isActive) return@addOnCompleteListener
                        val failure = task.exception
                        if (failure == null) continuation.resume(Unit) else continuation.resumeWithException(failure)
                    }
                }

                override fun onVerificationFailed(e: FirebaseException) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                }

                override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
                    verificationId = id
                    resend = phone to token
                    if (continuation.isActive) continuation.resume(Unit)
                }
            }
            val options = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(phone)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(requireActivity())
                .setCallbacks(callbacks)
            resend?.takeIf { it.first == phone }?.let { options.setForceResendingToken(it.second) }
            PhoneAuthProvider.verifyPhoneNumber(options.build())
        }
    }

    override suspend fun confirmCode(code: String) {
        val id = verificationId ?: throw FirebaseFailure(AuthProblem.CODE_EXPIRED.error)
        translating { auth.signInWithCredential(PhoneAuthProvider.getCredential(id, code)).await() }
    }

    @SuppressLint("DiscouragedApi")
    override suspend fun signInWithGoogle(): Boolean = translating {
        val activity = requireActivity()
        // Generated from google-services.json once Google sign-in is enabled in the console.
        val resource = activity.resources.getIdentifier("default_web_client_id", "string", activity.packageName)
        if (resource == 0) throw FirebaseFailure(AuthProblem.SIGN_IN_NOT_SET_UP.error)
        val option = GetSignInWithGoogleOption.Builder(activity.getString(resource)).build()
        val response = try {
            CredentialManager.create(activity)
                .getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(option).build())
        } catch (e: GetCredentialCancellationException) {
            return@translating false
        } catch (e: NoCredentialException) {
            throw FirebaseFailure(AuthProblem.NO_GOOGLE_ACCOUNT.error)
        }
        val credential = response.credential as? CustomCredential
            ?: throw FirebaseFailure(AppError.Unexpected("Google returned no account"))
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        true
    }

    override suspend fun signOut() {
        auth.signOut()
        // So the next person on this phone is asked which Google account to use.
        try {
            CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Signed out of Firebase either way.
        }
    }
}

private suspend fun <T> translating(block: suspend () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: FirebaseFailure) {
    throw e
} catch (e: Exception) {
    val code = (e as? FirebaseAuthException)?.errorCode
    throw FirebaseFailure(
        when {
            code == "ERROR_INVALID_VERIFICATION_CODE" -> AuthProblem.WRONG_CODE.error

            code == "ERROR_SESSION_EXPIRED" -> AuthProblem.CODE_EXPIRED.error

            code == "ERROR_INVALID_PHONE_NUMBER" -> AuthProblem.BAD_PHONE.error

            // Reported as error 17006, "region not enabled", with no code of its own.
            e.message.orEmpty().contains("region enabled") -> AuthProblem.REGION_BLOCKED.error

            code == "ERROR_OPERATION_NOT_ALLOWED" -> AuthProblem.SIGN_IN_NOT_SET_UP.error

            e.message.orEmpty().contains("BILLING_NOT_ENABLED") -> AuthProblem.TEXTS_NOT_ENABLED.error

            e is FirebaseTooManyRequestsException -> AuthProblem.TOO_MANY_REQUESTS.error

            e is FirebaseNetworkException -> AppError.Network

            else -> AppError.Unexpected(e.message)
        },
    )
}
