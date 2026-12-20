package com.lovetwo.chat

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Locale

data class PartnerProfile(
    val uid: String,
    val displayName: String,
    val phoneNumber: String
)



class PairManager {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    fun acceptInvite(
        inviteToken: String,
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

        val userEmail = user.email?.trim()?.lowercase(Locale.ROOT)

        if (userEmail.isNullOrBlank()) {
            onError("تعذر تحديد بريدك الإلكتروني")
            return
        }

        val token = inviteToken.trim()

        if (!token.matches(Regex("^[A-Za-z0-9_-]{40,50}$"))) {
            onError("رمز الدعوة غير صحيح")
            return
        }

        val inviteRef = db.collection("invites").document(token)
        val userRef = db.collection("users").document(user.uid)
        val pairRef = db.collection("pairs").document()
        val pairId = pairRef.id

        db.runTransaction { transaction ->
            val invite = transaction.get(inviteRef)
            val profile = transaction.get(userRef)

            if (!invite.exists()) {
                throw IllegalStateException("الدعوة غير موجودة")
            }

            if (!profile.exists()) {
                throw IllegalStateException("احفظ اسمك الشخصي أولاً")
            }

            if (invite.getString("status") != "pending") {
                throw IllegalStateException("الدعوة استُخدمت أو انتهت")
            }

            val recipientEmail = invite.getString("recipientEmail")
                ?.trim()
                ?.lowercase(Locale.ROOT)

            if (recipientEmail != userEmail) {
                throw IllegalStateException("الدعوة ليست مخصصة لبريدك الإلكتروني")
            }

            val creatorId = invite.getString("createdBy")
                ?: throw IllegalStateException("بيانات الدعوة غير مكتملة")

            if (creatorId == user.uid) {
                throw IllegalStateException("لا يمكنك قبول دعوتك بنفسك")
            }

            val expiresAt = invite.getTimestamp("expiresAt")
                ?: throw IllegalStateException("تاريخ انتهاء الدعوة غير صالح")

            if (expiresAt <= Timestamp.now()) {
                throw IllegalStateException("انتهت صلاحية الدعوة")
            }

            if (profile.getString("pairId") != null) {
                throw IllegalStateException("حسابك مرتبط بالفعل بشخص آخر")
            }

            val creatorRef = db.collection("users").document(creatorId)
            val creatorProfile = transaction.get(creatorRef)

            if (!creatorProfile.exists()) {
                throw IllegalStateException("حساب صاحب الدعوة غير موجود")
            }

            if (creatorProfile.getString("pairId") != null) {
                throw IllegalStateException("صاحب الدعوة مرتبط بالفعل بشخص آخر")
            }

            transaction.set(
                pairRef,
                mapOf(
                    "members" to listOf(creatorId, user.uid),
                    "status" to "active",
                    "inviteId" to token,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            transaction.update(userRef, "pairId", pairId)
            transaction.update(creatorRef, "pairId", pairId)

            transaction.update(
                inviteRef,
                mapOf(
                    "status" to "accepted",
                    "acceptedBy" to user.uid,
                    "pairId" to pairId,
                    "acceptedAt" to FieldValue.serverTimestamp()
                )
            )

            pairId
        }.addOnSuccessListener { result ->
            onSuccess(result)
        }.addOnFailureListener { error ->
            onError(error.localizedMessage ?: "تعذر قبول الدعوة")
        }
    }

    fun loadPartnerProfile(
        pairId: String,
        onResult: (PartnerProfile) -> Unit,
        onError: (String) -> Unit
    ) {
        val currentUid = auth.currentUser?.uid

        if (currentUid == null) {
            onError("يجب تسجيل الدخول أولاً")
            return
        }

        db.collection("pairs").document(pairId).get()
            .addOnSuccessListener { pair ->
                val members = pair.get("members") as? List<*>
                val partnerUid = members
                    ?.filterIsInstance<String>()
                    ?.firstOrNull { it != currentUid }

                if (!pair.exists() || pair.getString("status") != "active"
                    || currentUid !in (members ?: emptyList<Any>())
                    || partnerUid.isNullOrBlank()
                ) {
                    onError("تعذر العثور على الشريك المرتبط")
                    return@addOnSuccessListener
                }

                db.collection("users").document(partnerUid).get()
                    .addOnSuccessListener { profile ->
                        if (!profile.exists()) {
                            onError("ملف الشريك غير موجود")
                            return@addOnSuccessListener
                        }

                        onResult(
                            PartnerProfile(
                                uid = partnerUid,
                                displayName = profile.getString("displayName") ?: "الشريك",
                                phoneNumber = profile.getString("phoneNumber") ?: ""
                            )
                        )
                    }
                    .addOnFailureListener {
                        onError(it.localizedMessage ?: "تعذر تحميل بيانات الشريك")
                    }
            }
            .addOnFailureListener {
                onError(it.localizedMessage ?: "تعذر تحميل بيانات الارتباط")
            }
    }

}
