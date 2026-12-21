package com.lovetwo.chat

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

data class PartnerProfile(
    val uid: String,
    val displayName: String,
    val isVerified: Boolean
)



class PairManager {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    fun requestJoinInvite(
        inviteToken: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = auth.currentUser
        if (user == null || !user.isEmailVerified) {
            onError("يجب تسجيل الدخول وتأكيد البريد الإلكتروني أولاً")
            return
        }
        val token = inviteToken.trim()
        if (!token.matches(Regex("^[A-Za-z0-9_-]{40,50}$"))) {
            onError("رابط الدعوة غير صحيح")
            return
        }
        val inviteRef = db.collection("invites").document(token)
        val userRef = db.collection("users").document(user.uid)
        db.runTransaction { transaction ->
            val invite = transaction.get(inviteRef)
            val profile = transaction.get(userRef)
            if (!invite.exists()) throw IllegalStateException("الدعوة غير موجودة")
            if (!profile.exists()) throw IllegalStateException("احفظ اسمك الشخصي أولاً")
            if (invite.getString("status") != "pending") throw IllegalStateException("الدعوة مستخدمة أو منتهية")
            val expiresAt = invite.getTimestamp("expiresAt") ?: throw IllegalStateException("تاريخ الدعوة غير صالح")
            if (expiresAt <= Timestamp.now()) throw IllegalStateException("انتهت صلاحية الدعوة")
            val creatorId = invite.getString("createdBy") ?: throw IllegalStateException("الدعوة غير مكتملة")
            if (creatorId == user.uid) throw IllegalStateException("لا يمكنك استخدام دعوتك بنفسك")
            if (profile.getString("pairId") != null) throw IllegalStateException("حسابك مرتبط بالفعل")
            if (invite.getString("requestStatus") == "waiting_creator") throw IllegalStateException("تم إرسال طلب لهذه الدعوة بالفعل")
            transaction.update(inviteRef, mapOf(
                "requestUid" to user.uid,
                "requestDisplayName" to (profile.getString("displayName") ?: "مستخدم"),
                "requestStatus" to "waiting_creator",
                "requestAt" to FieldValue.serverTimestamp()
            ))
            true
        }.addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onError(it.localizedMessage ?: "تعذر إرسال طلب الانضمام") }
    }

    fun approveJoinRequest(
        inviteId: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val owner = auth.currentUser
        if (owner == null || !owner.isEmailVerified) {
            onError("يجب تسجيل الدخول وتأكيد البريد الإلكتروني أولاً")
            return
        }
        val inviteRef = db.collection("invites").document(inviteId)
        val creatorRef = db.collection("users").document(owner.uid)
        val pairRef = db.collection("pairs").document()
        val pairId = pairRef.id
        db.runTransaction { transaction ->
            val invite = transaction.get(inviteRef)
            val creator = transaction.get(creatorRef)
            if (!invite.exists() || invite.getString("createdBy") != owner.uid) {
                throw IllegalStateException("هذه الدعوة ليست ملكك")
            }
            if (invite.getString("status") != "pending" || invite.getString("requestStatus") != "waiting_creator") {
                throw IllegalStateException("طلب الانضمام لم يعد متاحاً")
            }
            val expiresAt = invite.getTimestamp("expiresAt") ?: throw IllegalStateException("تاريخ الدعوة غير صالح")
            if (expiresAt <= Timestamp.now()) throw IllegalStateException("انتهت صلاحية الدعوة")
            val requesterUid = invite.getString("requestUid") ?: throw IllegalStateException("لا يوجد طلب انضمام")
            if (requesterUid == owner.uid) throw IllegalStateException("لا يمكنك الارتباط بنفسك")
            val requesterRef = db.collection("users").document(requesterUid)
            val requester = transaction.get(requesterRef)
            if (!creator.exists() || !requester.exists()) throw IllegalStateException("ملف أحد الحسابين غير موجود")
            if (creator.getString("pairId") != null || requester.getString("pairId") != null) {
                throw IllegalStateException("أحد الحسابين مرتبط بالفعل بشخص آخر")
            }
            transaction.set(pairRef, mapOf(
                "members" to listOf(owner.uid, requesterUid),
                "status" to "active",
                "inviteId" to inviteId,
                "createdAt" to FieldValue.serverTimestamp()
            ))
            transaction.update(creatorRef, "pairId", pairId)
            transaction.update(requesterRef, "pairId", pairId)
            transaction.update(inviteRef, mapOf(
                "status" to "accepted",
                "acceptedBy" to requesterUid,
                "pairId" to pairId,
                "acceptedAt" to FieldValue.serverTimestamp(),
                "requestStatus" to "approved"
            ))
            pairId
        }.addOnSuccessListener { onSuccess(it) }
            .addOnFailureListener { onError(it.localizedMessage ?: "تعذرت الموافقة على طلب الانضمام") }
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
                                isVerified = profile.getBoolean("isVerified") == true ||
                                    profile.getString("email")?.equals(LOVE_TWO_OWNER_EMAIL, ignoreCase = true) == true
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
