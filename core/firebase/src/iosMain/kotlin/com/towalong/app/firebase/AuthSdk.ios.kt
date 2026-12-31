@file:OptIn(ExperimentalForeignApi::class)

package com.towalong.app.firebase

import com.towalong.app.model.AppError
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import platform.Foundation.NSError
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import swiftPMImport.com.towalong.core.firebase.FIRAuth
import swiftPMImport.com.towalong.core.firebase.FIRAuthCredential
import swiftPMImport.com.towalong.core.firebase.FIRGoogleAuthProvider
import swiftPMImport.com.towalong.core.firebase.FIRPhoneAuthProvider
import swiftPMImport.com.towalong.core.firebase.GIDConfiguration
import swiftPMImport.com.towalong.core.firebase.GIDSignIn
import swiftPMImport.com.towalong.core.firebase.GIDSignInResult

internal actual fun authSdk(): AuthSdk = object : AuthSdk {
    private val auth = FIRAuth.auth()
    private var verificationId: String? = null

    override val userId: Flow<String?> = callbackFlow {
        val handle = auth.addAuthStateDidChangeListener { _, user -> trySend(user?.uid()) }
        awaitClose { auth.removeAuthStateDidChangeListener(handle) }
    }
    override val currentUserId: String? get() = auth.currentUser()?.uid()
    override val knownName: String? get() = auth.currentUser()?.displayName()?.ifBlank { null }
    override val knownPhone: String? get() = auth.currentUser()?.phoneNumber()?.ifBlank { null }

    override suspend fun sendCode(phone: String) {
        // Without this URL scheme the SDK stops the app instead of returning an error.
        if (!hasUrlScheme(appUrlScheme())) throw FirebaseFailure(AuthProblem.SIGN_IN_NOT_SET_UP.error)
        verificationId = withContext(Dispatchers.Main) {
            awaitCompletion<String>(::translate) { done ->
                FIRPhoneAuthProvider.provider()
                    .verifyPhoneNumber(phone, UIDelegate = null) { id, error -> done(id, error) }
            }
        }
    }

    override suspend fun confirmCode(code: String) {
        val id = verificationId ?: throw FirebaseFailure(AuthProblem.CODE_EXPIRED.error)
        signInWith(FIRPhoneAuthProvider.provider().credentialWithVerificationID(id, verificationCode = code))
    }

    override suspend fun signInWithGoogle(): Boolean {
        val clientId = googleClientId()
        if (clientId == null || !hasUrlScheme(reversed(clientId))) {
            throw FirebaseFailure(AuthProblem.SIGN_IN_NOT_SET_UP.error)
        }
        var closed = false
        val result = withContext(Dispatchers.Main) {
            GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID = clientId)
            val screen = topViewController() ?: throw FirebaseFailure(AppError.Unexpected("No screen to sign in from"))
            awaitCompletion<GIDSignInResult>(::translate) { done ->
                GIDSignIn.sharedInstance.signInWithPresentingViewController(screen) { result, error ->
                    // -5 is "the person closed it".
                    closed = error?.code?.toInt() == -5
                    done(result, if (closed) null else error)
                }
            }
        }
        if (closed || result == null) return false
        val idToken = result.user.idToken?.tokenString
            ?: throw FirebaseFailure(AppError.Unexpected("Google returned no account"))
        signInWith(FIRGoogleAuthProvider.credentialWithIDToken(idToken, accessToken = result.user.accessToken.tokenString))
        return true
    }

    private suspend fun signInWith(credential: FIRAuthCredential) {
        awaitCompletion<Any>(::translate) { done ->
            auth.signInWithCredential(credential) { result, error -> done(result, error) }
        }
    }

    override suspend fun signOut() {
        GIDSignIn.sharedInstance.signOut()
        auth.signOut(null)
    }
}

private fun topViewController(): UIViewController? {
    var top = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (top?.presentedViewController != null) top = top.presentedViewController
    return top
}

/** The numbers are FIRAuthErrorCode values. */
private fun translate(error: NSError) = FirebaseFailure(
    when (error.code.toInt()) {
        17006 -> if (error.localizedDescription.contains("region")) {
            AuthProblem.REGION_BLOCKED.error
        } else {
            AuthProblem.SIGN_IN_NOT_SET_UP.error
        }

        17010, 17052 -> AuthProblem.TOO_MANY_REQUESTS.error

        17020 -> AppError.Network

        17041, 17042 -> AuthProblem.BAD_PHONE.error

        17044 -> AuthProblem.WRONG_CODE.error

        17051 -> AuthProblem.CODE_EXPIRED.error

        else -> if (error.userInfo.toString().contains("BILLING_NOT_ENABLED")) {
            AuthProblem.TEXTS_NOT_ENABLED.error
        } else {
            AppError.Unexpected(error.localizedDescription)
        }
    },
)
