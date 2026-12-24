package com.lovetwo.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import android.text.format.DateUtils
import java.text.SimpleDateFormat
import java.util.Locale

private val ChatBackground = Color(0xFF202020)
private val ChatAccent = Color(0xFFFFFFFF) // أبيض بدلاً من الوردي
private val ChatWhite = Color(0xFFFFFFFF)
private val ChatMuted = Color(0xFFBDBDBD)
private val MyBubble = Color(0xFF424242)
private val PartnerBubble = Color(0xFF303030)

@Composable
fun ChatScreen(
    pairId: String,
    currentUserId: String,
    isOwner: Boolean = false,
    onOpenOwnerDashboard: () -> Unit = {},
    onBack: (() -> Unit)? = null
) {
    val messageManager = remember { MessageManager() }
    val pairManager = remember { PairManager() }

    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var partner by remember { mutableStateOf<PartnerProfile?>(null) }
    var partnerOnline by remember { mutableStateOf<Boolean?>(null) }
    var partnerLastSeen by remember { mutableStateOf<Timestamp?>(null) }
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var showEmoji by remember { mutableStateOf(false) }
    var showStickers by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(pairId) {
        pairManager.loadPartnerProfile(
            pairId = pairId,
            onResult = { partner = it },
            onError = { error = it }
        )
    }

    DisposableEffect(partner?.uid) {
        val partnerUid = partner?.uid

        if (partnerUid == null) {
            partnerOnline = null
            partnerLastSeen = null
            onDispose { }
        } else {
            val registration = FirebaseFirestore.getInstance()
                .collection("presence")
                .document(partnerUid)
                .addSnapshotListener { snapshot, exception ->
                    if (exception == null && snapshot != null && snapshot.exists()) {
                        partnerOnline = snapshot.getBoolean("online") == true
                        partnerLastSeen = snapshot.getTimestamp("lastSeen")
                    }
                }

            onDispose {
                registration.remove()
            }
        }
    }

    DisposableEffect(pairId) {
        val registration = messageManager.listenMessages(
            pairId = pairId,
            onMessages = {
                messages = it
                error = ""
            },
            onError = { error = it }
        )
        onDispose { registration.remove() }
    }

    LaunchedEffect(messages, pairId, currentUserId) {
        messages.forEach { message ->
            if (message.senderId != currentUserId) {
                messageManager.markRead(pairId, message.id)
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChatBackground)
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PartnerBubble)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                TextButton(onClick = onBack) {
                    Text("‹", color = ChatWhite, fontSize = 32.sp)
                }
            }
            Text("❤️", fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        partner?.displayName ?: "LOVE TWO",
                        color = ChatWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    if (partner?.isVerified == true) {
                        Spacer(Modifier.width(5.dp))
                        Text("✓", color = Color(0xFF42A5F5), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    }
                }
                Text(
                    when (partnerOnline) {
                        true -> "● متصل الآن"
                        false -> partnerLastSeen?.let {
                            formatPartnerLastSeen(it)
                        } ?: "غير متصل"
                        null -> "جاري تحديث الحالة..."
                    },
                    color = if (partnerOnline == true) {
                        Color(0xFF4CAF50)
                    } else {
                        ChatMuted
                    },
                    fontSize = 12.sp
                )
            }
            if (isOwner) {
                TextButton(onClick = onOpenOwnerDashboard) {
                    Text("🔐", fontSize = 20.sp)
                }
            } else {
                Text("♡", color = ChatAccent, fontSize = 30.sp)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                Text(
                    "ابدأ أول رسالة بين قلبيكما ❤️",
                    color = ChatMuted,
                    modifier = Modifier.align(Alignment.Center),
                    textAlign = TextAlign.Center
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    val mine = message.senderId == currentUserId

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (mine) {
                            Arrangement.End
                        } else {
                            Arrangement.Start
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 300.dp)
                                .background(
                                    if (mine) MyBubble else PartnerBubble,
                                    RoundedCornerShape(18.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                message.text,
                                color = ChatWhite,
                                fontSize = 16.sp
                            )
                            message.createdAt?.let {
                                Row(
                                    modifier = Modifier.align(Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        formatMessageTime(it),
                                        color = ChatMuted,
                                        fontSize = 10.sp
                                    )

                                    if (mine) {
                                        val receiptColor = when {
                                            message.readBy == partner?.uid ->
                                                Color(0xFF42A5F5)
                                            else -> ChatMuted
                                        }

                                        val receipt = when {
                                            message.readBy == partner?.uid &&
                                                partner?.uid != null -> "✓✓"
                                            message.deliveredTo == partner?.uid &&
                                                partner?.uid != null -> "✓✓"
                                            else -> "✓"
                                        }

                                        Text(
                                            receipt,
                                            color = receiptColor,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (error.isNotBlank()) {
            Text(
                error,
                color = ChatAccent,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        if (showEmoji) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PartnerBubble)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf(
                    "❤️", "😍", "😘", "🥰", "😂", "😊",
                    "💕", "💋", "🌹", "🥺", "🤗", "😉"
                ).forEach { emoji ->
                    TextButton(onClick = { text += emoji }) {
                        Text(emoji, fontSize = 23.sp)
                    }
                }
            }
        }

        if (showStickers) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PartnerBubble)
                    .padding(16.dp)
            ) {
                Text(
                    "ملصقات LOVE TWO ❤️",
                    color = ChatAccent,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "سيظهر هنا متجر الحزم المتحركة المجانية، مع معاينة وتنزيل الملصقات.",
                    color = ChatWhite,
                    fontSize = 13.sp
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PartnerBubble)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = {
                showEmoji = !showEmoji
                showStickers = false
                if (showEmoji) keyboard?.hide()
            }) {
                Text("😊", fontSize = 25.sp)
            }

            TextButton(onClick = {
                showStickers = !showStickers
                showEmoji = false
                keyboard?.hide()
            }) {
                Text("▧", color = ChatAccent, fontSize = 25.sp)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(
                        ChatBackground,
                        RoundedCornerShape(22.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (text.isEmpty()) {
                    Text("اكتب رسالة...", color = ChatMuted)
                }

                BasicTextField(
                    value = text,
                    onValueChange = { text = it.take(4000) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    textStyle = TextStyle(
                        color = ChatWhite,
                        fontSize = 16.sp
                    ),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Default
                    )
                )
            }

            Spacer(Modifier.width(6.dp))

            TextButton(
                enabled = text.trim().isNotEmpty() && !sending,
                onClick = {
                    val outgoing = text.trim()
                    if (outgoing.isNotEmpty()) {
                        sending = true
                        messageManager.sendMessage(
                            pairId = pairId,
                            text = outgoing,
                            onSuccess = {
                                text = ""
                                sending = false
                                error = ""
                            },
                            onError = {
                                error = it
                                sending = false
                            }
                        )
                    }
                }
            ) {
                Text(
                    if (sending) "…" else "➤",
                    color = ChatAccent,
                    fontSize = 27.sp
                )
            }
        }
    }
}

private fun formatPartnerLastSeen(timestamp: Timestamp): String {
    val date = timestamp.toDate()

    return if (DateUtils.isToday(date.time)) {
        "آخر ظهور اليوم الساعة " +
            SimpleDateFormat("hh:mm a", Locale.getDefault()).format(date)
    } else {
        "آخر ظهور " +
            SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(date)
    }
}

private fun formatMessageTime(timestamp: Timestamp): String {
    return SimpleDateFormat("hh:mm a", Locale.getDefault())
        .format(timestamp.toDate())
}
