package com.lovetwo.chat

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

data class ChatMessage(
    val id: String,
    val senderId: String,
    val text: String,
    val createdAt: Timestamp?
)

class MessageManager {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    fun sendMessage(
        pairId: String,
        text: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = auth.currentUser?.uid

        if (uid == null) {
            onError("يجب تسجيل الدخول أولاً")
            return
        }

        val cleanText = text.trim()

        if (pairId.isBlank()) {
            onError("تعذر العثور على المحادثة")
            return
        }

        if (cleanText.isEmpty() || cleanText.length > 4000) {
            onError("الرسالة فارغة أو طويلة جداً")
            return
        }

        val message = hashMapOf<String, Any>(
            "senderId" to uid,
            "text" to cleanText,
            "createdAt" to FieldValue.serverTimestamp()
        )

        db.collection("pairs")
            .document(pairId)
            .collection("messages")
            .add(message)
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر إرسال الرسالة")
            }
    }

    fun listenMessages(
        pairId: String,
        onMessages: (List<ChatMessage>) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration {
        return db.collection("pairs")
            .document(pairId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error.localizedMessage ?: "تعذر استقبال الرسائل")
                    return@addSnapshotListener
                }

                val messages = snapshot?.documents?.mapNotNull { document ->
                    val sender = document.getString("senderId")
                    val content = document.getString("text")

                    if (sender != null && content != null) {
                        ChatMessage(
                            id = document.id,
                            senderId = sender,
                            text = content,
                            createdAt = document.getTimestamp("createdAt")
                        )
                    } else {
                        null
                    }
                } ?: emptyList()

                onMessages(messages.reversed())
            }
    }
}
