package com.lovetwo.chat

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import java.security.MessageDigest

class FcmTokenManager {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    fun registerCurrentToken(onError: (String) -> Unit = {}) {
        val uid = auth.currentUser?.uid ?: return

        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                if (token.isNullOrBlank()) return@addOnSuccessListener

                val tokenId = MessageDigest.getInstance("SHA-256")
                    .digest(token.toByteArray())
                    .joinToString("") { "%02x".format(it) }

                val data = hashMapOf<String, Any>(
                    "token" to token,
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                db.collection("users")
                    .document(uid)
                    .collection("fcmTokens")
                    .document(tokenId)
                    .set(data)
                    .addOnFailureListener {
                        onError(it.localizedMessage ?: "تعذر تسجيل رمز الإشعارات")
                    }
            }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر الحصول على رمز الإشعارات")
            }
    }

    fun saveRefreshedToken(token: String) {
        val uid = auth.currentUser?.uid ?: return
        if (token.isBlank()) return

        val tokenId = MessageDigest.getInstance("SHA-256")
            .digest(token.toByteArray())
            .joinToString("") { "%02x".format(it) }

        db.collection("users")
            .document(uid)
            .collection("fcmTokens")
            .document(tokenId)
            .set(
                mapOf(
                    "token" to token,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
    }

    fun unregisterCurrentUserTokens(
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            onError("لا يوجد حساب مسجل")
            return
        }

        db.collection("users")
            .document(uid)
            .collection("fcmTokens")
            .get()
            .addOnSuccessListener { snapshot ->
                val batch = db.batch()
                snapshot.documents.forEach { document ->
                    batch.delete(document.reference)
                }

                batch.commit()
                    .addOnSuccessListener { onSuccess() }
                    .addOnFailureListener {
                        onError(it.localizedMessage ?: "تعذر حذف رموز الإشعارات")
                    }
            }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر الوصول إلى رموز الإشعارات")
            }
    }

}
