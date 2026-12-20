package com.lovetwo.chat

import android.util.Base64
import android.util.Patterns
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.TimeUnit

class InviteManager {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val random = SecureRandom()

    fun createInvite(
        recipientEmail: String,
        recipientPhone: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val user = auth.currentUser
        if (user == null) {
            onError("يجب تسجيل الدخول أولاً")
            return
        }

        if (!user.isEmailVerified) {
            onError("يجب تأكيد بريدك الإلكتروني أولاً")
            return
        }

        val ownEmail = user.email?.trim()?.lowercase(Locale.ROOT)
        val email = recipientEmail.trim().lowercase(Locale.ROOT)

        if (ownEmail.isNullOrBlank() ||
            !Patterns.EMAIL_ADDRESS.matcher(email).matches()
        ) {
            onError("أدخل بريدًا إلكترونيًا صحيحًا")
            return
        }

        if (email == ownEmail) {
            onError("لا يمكنك إرسال دعوة إلى بريدك نفسه")
            return
        }

        val phone = recipientPhone.trim()
        if (!phone.matches(Regex("^\\+9677[0-9]{8}$"))) {
            onError("أدخل رقمًا يمنيًا صحيحًا يبدأ بـ +967")
            return
        }

        val bytes = ByteArray(32)
        random.nextBytes(bytes)

        val token = Base64.encodeToString(
            bytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )

        val now = Timestamp.now()
        val expiresAt = Timestamp(
            now.seconds + TimeUnit.DAYS.toSeconds(7),
            now.nanoseconds
        )

        val invite = hashMapOf<String, Any>(
            "createdBy" to user.uid,
            "recipientEmail" to email,
            "recipientPhone" to phone,
            "status" to "pending",
            "createdAt" to FieldValue.serverTimestamp(),
            "expiresAt" to expiresAt
        )

        db.collection("invites")
            .document(token)
            .set(invite)
            .addOnSuccessListener {
                onSuccess(token)
            }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر إنشاء الدعوة")
            }
    }
}
