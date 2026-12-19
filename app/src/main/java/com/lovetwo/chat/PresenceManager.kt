package com.lovetwo.chat

import android.os.Handler
import android.os.Looper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class PresenceManager {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val handler = Handler(Looper.getMainLooper())

    private var activeUid: String? = null

    private val heartbeat = object : Runnable {
        override fun run() {
            val uid = activeUid ?: return

            if (auth.currentUser?.uid != uid) {
                stopPresence(uid)
                return
            }

            updateOnline(uid)
            handler.postDelayed(this, 45_000)
        }
    }

    fun startPresence(uid: String) {
        if (auth.currentUser?.uid != uid) return

        handler.removeCallbacks(heartbeat)
        activeUid = uid

        updateOnline(uid)
        handler.postDelayed(heartbeat, 45_000)
    }

    fun stopPresence(uid: String) {
        if (activeUid == uid) {
            handler.removeCallbacks(heartbeat)
            activeUid = null
        }

        if (auth.currentUser?.uid != uid) return

        db.collection("presence")
            .document(uid)
            .set(
                mapOf(
                    "online" to false,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
    }

    private fun updateOnline(uid: String) {
        db.collection("presence")
            .document(uid)
            .set(
                mapOf(
                    "online" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
    }
}
