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
import java.text.SimpleDateFormat
import java.util.Locale

private val ChatBackground = Color(0xFF100B12)
private val ChatPink = Color(0xFFF28AB2)
private val ChatWhite = Color(0xFFFFF5FA)
private val ChatMuted = Color(0xFFB9AAB5)
private val MyBubble = Color(0xFF573044)
private val PartnerBubble = Color(0xFF251B27)

@Composable
fun ChatScreen(
    pairId: String,
    currentUserId: String
) {
    val messageManager = remember { MessageManager() }
    val pairManager = remember { PairManager() }

    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var partner by remember { mutableStateOf<PartnerProfile?>(null) }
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
            Text("❤️", fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    partner?.displayName ?: "LOVE TWO",
                    color = ChatWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    partner?.phoneNumber ?: "محادثتكما الخاصة",
                    color = ChatMuted,
                    fontSize = 12.sp
                )
            }
            Text("♡", color = ChatPink, fontSize = 30.sp)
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
                                Text(
                                    formatMessageTime(it),
                                    color = ChatMuted,
                                    fontSize = 10.sp,
                                    modifier = Modifier.align(Alignment.End)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (error.isNotBlank()) {
            Text(
                error,
                color = ChatPink,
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
                    color = ChatPink,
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
                Text("▧", color = ChatPink, fontSize = 25.sp)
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
                    color = ChatPink,
                    fontSize = 27.sp
                )
            }
        }
    }
}

private fun formatMessageTime(timestamp: Timestamp): String {
    return SimpleDateFormat("hh:mm a", Locale.getDefault())
        .format(timestamp.toDate())
}
