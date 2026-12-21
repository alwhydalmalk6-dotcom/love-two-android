package com.lovetwo.chat

import com.google.firebase.auth.FirebaseAuth

class EmailAuthManager {
    private val auth = FirebaseAuth.getInstance()

    fun createAccount(
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        auth.createUserWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر إنشاء الحساب")
            }
    }

    fun signIn(
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        auth.signInWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر تسجيل الدخول")
            }
    }

    fun sendVerificationEmail(
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = auth.currentUser

        if (user == null) {
            onError("يجب تسجيل الدخول أولاً")
            return
        }

        user.sendEmailVerification()
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر إرسال رسالة التأكيد")
            }
    }

    fun reloadUser(
        onSuccess: (Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        val user = auth.currentUser

        if (user == null) {
            onError("يجب تسجيل الدخول أولاً")
            return
        }

        user.reload()
            .addOnSuccessListener {
                user.getIdToken(true)
                    .addOnSuccessListener {
                        onSuccess(user.isEmailVerified)
                    }
                    .addOnFailureListener {
                        onError(it.localizedMessage ?: "تعذر تحديث رمز التحقق")
                    }
            }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر تحديث حالة البريد")
            }
    }


    fun sendPasswordReset(
        email: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank()) {
            onError("أدخل بريدك الإلكتروني أولاً")
            return
        }
        auth.sendPasswordResetEmail(cleanEmail)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر إرسال رابط استعادة كلمة المرور")
            }
    }

    fun isEmailVerified(): Boolean {
        return auth.currentUser?.isEmailVerified == true
    }

    fun signOut() {
        auth.signOut()
    }

    fun currentUserId(): String? = auth.currentUser?.uid

    fun currentUserEmail(): String? = auth.currentUser?.email
}
