package com.lovetwo.chat

import android.app.Activity
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import java.util.concurrent.TimeUnit

class PhoneAuthManager(private val activity: Activity) {

    private val auth = FirebaseAuth.getInstance()
    private var verificationId: String? = null
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null

    fun sendCode(
        phoneNumber: String,
        onCodeSent: () -> Unit,
        onVerified: () -> Unit,
        onError: (String) -> Unit
    ) {
        val callbacks =
            object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {

                override fun onVerificationCompleted(
                    credential: PhoneAuthCredential
                ) {
                    auth.signInWithCredential(credential)
                        .addOnSuccessListener { onVerified() }
                        .addOnFailureListener {
                            onError(it.localizedMessage ?: "فشل تسجيل الدخول")
                        }
                }

                override fun onVerificationFailed(e: FirebaseException) {
                    onError(e.localizedMessage ?: "تعذر إرسال رمز التحقق")
                }

                override fun onCodeSent(
                    id: String,
                    token: PhoneAuthProvider.ForceResendingToken
                ) {
                    verificationId = id
                    resendToken = token
                    onCodeSent()
                }
            }

        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phoneNumber)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
            .build()

        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    fun verifyCode(
        code: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val id = verificationId

        if (id == null) {
            onError("اطلب رمز التحقق أولاً")
            return
        }

        val credential = PhoneAuthProvider.getCredential(id, code)

        auth.signInWithCredential(credential)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "رمز التحقق غير صحيح")
            }
    }

    fun currentUserId(): String? = auth.currentUser?.uid
}
