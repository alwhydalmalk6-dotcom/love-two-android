package com.lovetwo.chat

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

const val LOVE_TWO_OWNER_EMAIL = "alwhydalmalk6@gmail.com"

data class VerificationRequest(
    val id: String,
    val uid: String,
    val email: String,
    val displayName: String,
    val status: String
)

class VerificationManager {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    fun requestVerification(onSuccess: () -> Unit, onError: (String) -> Unit) {
        val user = auth.currentUser
        if (user == null || !user.isEmailVerified) {
            onError("سجّل الدخول وأكّد بريدك الإلكتروني أولاً")
            return
        }
        val uid = user.uid
        val profileRef = db.collection("users").document(uid)
        profileRef.get().addOnSuccessListener { profile ->
            if (!profile.exists()) {
                onError("احفظ ملفك الشخصي أولاً")
                return@addOnSuccessListener
            }
            if (profile.getBoolean("isVerified") == true) {
                onError("حسابك موثّق بالفعل ❤️")
                return@addOnSuccessListener
            }
            db.collection("verificationRequests").document(uid).set(
                mapOf(
                    "uid" to uid,
                    "email" to user.email.orEmpty().trim().lowercase(),
                    "displayName" to (profile.getString("displayName") ?: ""),
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).addOnSuccessListener { onSuccess() }
                .addOnFailureListener { onError(it.localizedMessage ?: "تعذر إرسال طلب التوثيق") }
        }.addOnFailureListener { onError(it.localizedMessage ?: "تعذر قراءة الملف الشخصي") }
    }

    fun listenRequests(
        onResult: (List<VerificationRequest>) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration = db.collection("verificationRequests")
        .whereEqualTo("status", "pending")
        .addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError(error.localizedMessage ?: "تعذر تحميل طلبات التوثيق")
                return@addSnapshotListener
            }
            onResult(snapshot?.documents?.mapNotNull { doc ->
                val uid = doc.getString("uid") ?: return@mapNotNull null
                VerificationRequest(
                    id = doc.id,
                    uid = uid,
                    email = doc.getString("email") ?: "",
                    displayName = doc.getString("displayName") ?: "مستخدم",
                    status = doc.getString("status") ?: "pending"
                )
            } ?: emptyList())
        }

    fun reviewRequest(
        request: VerificationRequest,
        approve: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val requestRef = db.collection("verificationRequests").document(request.id)
        val userRef = db.collection("users").document(request.uid)
        db.runTransaction { transaction ->
            val current = transaction.get(requestRef)
            if (current.getString("status") != "pending") {
                throw IllegalStateException("تمت مراجعة هذا الطلب مسبقاً")
            }
            transaction.update(
                requestRef,
                mapOf(
                    "status" to if (approve) "approved" else "rejected",
                    "reviewedAt" to FieldValue.serverTimestamp()
                )
            )
            if (approve) {
                transaction.update(
                    userRef,
                    mapOf(
                        "isVerified" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            true
        }.addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onError(it.localizedMessage ?: "تعذرت مراجعة الطلب") }
    }
}
