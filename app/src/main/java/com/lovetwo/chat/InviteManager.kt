package com.lovetwo.chat

import android.util.Base64
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class JoinRequest(
    val inviteId: String,
    val requesterUid: String,
    val requesterName: String
)

class InviteManager {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val random = SecureRandom()

    fun createInvite(onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        val user = auth.currentUser
        if (user == null || !user.isEmailVerified) {
            onError("سجّل الدخول وأكّد بريدك الإلكتروني أولاً")
            return
        }
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        val token = Base64.encodeToString(
            bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        val now = Timestamp.now()
        val expiresAt = Timestamp(now.seconds + TimeUnit.DAYS.toSeconds(7), now.nanoseconds)
        db.collection("invites").document(token).set(
            mapOf(
                "createdBy" to user.uid,
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "expiresAt" to expiresAt
            )
        ).addOnSuccessListener { onSuccess(token) }
            .addOnFailureListener { onError(it.localizedMessage ?: "تعذر إنشاء الدعوة") }
    }

    fun listenJoinRequests(
        creatorUid: String,
        onResult: (List<JoinRequest>) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration = db.collection("invites")
        .whereEqualTo("createdBy", creatorUid)
        .addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError(error.localizedMessage ?: "تعذر تحميل طلبات الانضمام")
                return@addSnapshotListener
            }
            onResult(snapshot?.documents?.mapNotNull { doc ->
                if (doc.getString("requestStatus") != "waiting_creator") return@mapNotNull null
                val requesterUid = doc.getString("requestUid") ?: return@mapNotNull null
                JoinRequest(
                    inviteId = doc.id,
                    requesterUid = requesterUid,
                    requesterName = doc.getString("requestDisplayName") ?: "شريك محتمل"
                )
            } ?: emptyList())
        }
}
