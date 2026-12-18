package com.lovetwo.chat

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class ProfileManager {

    private val db = FirebaseFirestore.getInstance()

    fun loadProfile(
        uid: String,
        onResult: (String?) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("users").document(uid)
            .get()
            .addOnSuccessListener { document ->
                onResult(document.getString("displayName"))
            }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر تحميل الملف الشخصي")
            }
    }

    fun saveProfile(
        uid: String,
        displayName: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val ref = db.collection("users").document(uid)

        ref.get().addOnSuccessListener { document ->
            val updates = hashMapOf<String, Any>(
                "displayName" to displayName,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val task = if (document.exists()) {
                ref.update(updates)
            } else {
                ref.set(
                    updates + ("createdAt" to FieldValue.serverTimestamp())
                )
            }

            task.addOnSuccessListener {
                onSuccess()
            }.addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر حفظ الاسم")
            }
        }.addOnFailureListener {
            onError(it.localizedMessage ?: "تعذر الاتصال بقاعدة البيانات")
        }
    }
}
