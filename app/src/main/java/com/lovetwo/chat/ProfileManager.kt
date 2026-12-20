package com.lovetwo.chat

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class ProfileManager {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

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

    fun loadPhoneNumber(
        uid: String,
        onResult: (String?) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("users").document(uid)
            .get()
            .addOnSuccessListener { document ->
                onResult(document.getString("phoneNumber"))
            }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر تحميل رقم الهاتف")
            }
    }

    fun loadPairId(
        uid: String,
        onResult: (String?) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("users").document(uid)
            .get()
            .addOnSuccessListener { document ->
                onResult(document.getString("pairId"))
            }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر التحقق من حالة الارتباط")
            }
    }

    fun listenPairId(
        uid: String,
        onResult: (String?) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration {
        return db.collection("users").document(uid)
            .addSnapshotListener { document, error ->
                if (error != null) {
                    onError(error.localizedMessage ?: "تعذر تحديث حالة الارتباط")
                    return@addSnapshotListener
                }

                onResult(document?.getString("pairId"))
            }
    }

    fun saveProfile(
        uid: String,
        displayName: String,
        phoneNumber: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val currentUser = auth.currentUser

        if (currentUser == null || currentUser.uid != uid) {
            onError("يجب تسجيل الدخول أولاً")
            return
        }

        val cleanName = displayName.trim()
        val cleanPhone = phoneNumber.trim()

        if (cleanName.length !in 2..30) {
            onError("الاسم يجب أن يكون بين حرفين و30 حرفًا")
            return
        }

        if (!cleanPhone.matches(Regex("^\\+9677[0-9]{8}$"))) {
            onError("أدخل رقم يمنياً صحيحاً مثل +9677XXXXXXXX")
            return
        }

        val ref = db.collection("users").document(uid)

        ref.get().addOnSuccessListener { document ->
            val updates = hashMapOf<String, Any>(
                "displayName" to cleanName,
                "phoneNumber" to cleanPhone,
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
                onError(it.localizedMessage ?: "تعذر حفظ الملف الشخصي")
            }
        }.addOnFailureListener {
            onError(it.localizedMessage ?: "تعذر الاتصال بقاعدة البيانات")
        }
    }
}
