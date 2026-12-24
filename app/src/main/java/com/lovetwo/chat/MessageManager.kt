package com.lovetwo.chat

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ChatMessage(
    val id: String,
    val senderId: String,
    val text: String,
    val createdAt: Timestamp?,
    val deliveredTo: String? = null,
    val readBy: String? = null
)

class MessageManager {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val notificationWorkerUrl =
        "https://love-two-notifications.alwhydalmalk6.workers.dev"

    fun sendMessage(
        pairId: String,
        text: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = auth.currentUser

        if (user == null) {
            onError("يجب تسجيل الدخول أولاً")
            return
        }

        val uid = user.uid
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
            .addOnSuccessListener { messageRef ->

                // نجاح حفظ الرسالة لا يعتمد على نجاح الإشعار.
                onSuccess()

                // إرسال الإشعار في الخلفية.
                user.getIdToken(false)
                    .addOnSuccessListener { tokenResult ->
                        val idToken = tokenResult.token
                        if (!idToken.isNullOrBlank()) {
                            sendNotificationRequest(
                                idToken = idToken,
                                pairId = pairId,
                                messageId = messageRef.id
                            )
                        }
                    }
            }
            .addOnFailureListener { error ->
                onError(error.localizedMessage ?: "تعذر إرسال الرسالة")
            }
    }

    private fun sendNotificationRequest(
        idToken: String,
        pairId: String,
        messageId: String
    ) {
        Thread {
            var connection: HttpURLConnection? = null

            try {
                connection = (URL(notificationWorkerUrl)
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 20000
                    doOutput = true
                    setRequestProperty(
                        "Authorization",
                        "Bearer $idToken"
                    )
                    setRequestProperty(
                        "Content-Type",
                        "application/json; charset=utf-8"
                    )
                }

                val body = JSONObject().apply {
                    put("pairId", pairId)
                    put("messageId", messageId)
                }.toString()

                connection.outputStream.use { output ->
                    output.write(body.toByteArray(Charsets.UTF_8))
                }

                // قراءة نتيجة الطلب دون التأثير على إرسال الرسالة.
                val responseCode = connection.responseCode

                if (responseCode !in 200..299) {
                    connection.errorStream?.close()
                } else {
                    connection.inputStream?.close()
                }

            } catch (_: Exception) {
                // فشل الإشعار لا يلغي الرسالة المحفوظة.
            } finally {
                connection?.disconnect()
            }
        }.start()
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
                    onError(
                        error.localizedMessage ?: "تعذر استقبال الرسائل"
                    )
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
                            createdAt = document.getTimestamp("createdAt"),
                            deliveredTo = document.getString("deliveredTo"),
                            readBy = document.getString("readBy")
                        )
                    } else {
                        null
                    }
                } ?: emptyList()

                onMessages(messages.reversed())
            }
    }

    fun markDelivered(pairId: String, messageId: String) {
        val uid = auth.currentUser?.uid ?: return
        val ref = db.collection("pairs")
            .document(pairId)
            .collection("messages")
            .document(messageId)

        ref.get().addOnSuccessListener { snapshot ->
            if (snapshot.exists() &&
                snapshot.getString("senderId") != uid &&
                snapshot.getString("deliveredTo") == null
            ) {
                ref.update(
                    "deliveredTo", uid,
                    "deliveredAt", FieldValue.serverTimestamp()
                )
            }
        }
    }

    fun markRead(pairId: String, messageId: String) {
        val uid = auth.currentUser?.uid ?: return
        val ref = db.collection("pairs")
            .document(pairId)
            .collection("messages")
            .document(messageId)

        ref.get().addOnSuccessListener { snapshot ->
            if (!snapshot.exists() ||
                snapshot.getString("senderId") == uid ||
                snapshot.getString("readBy") != null
            ) return@addOnSuccessListener

            fun updateRead() {
                ref.update(
                    "readBy", uid,
                    "readAt", FieldValue.serverTimestamp()
                )
            }

            when (snapshot.getString("deliveredTo")) {
                uid -> updateRead()
                null -> ref.update(
                    "deliveredTo", uid,
                    "deliveredAt", FieldValue.serverTimestamp()
                ).addOnSuccessListener {
                    updateRead()
                }
            }
        }
    }
}
