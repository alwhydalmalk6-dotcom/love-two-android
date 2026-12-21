package com.lovetwo.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun OwnerDashboard(onBack: () -> Unit) {
    val manager = remember { VerificationManager() }
    var requests by remember { mutableStateOf<List<VerificationRequest>>(emptyList()) }
    var message by remember { mutableStateOf("") }
    var busyId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = manager.listenRequests(
            onResult = { requests = it },
            onError = { message = it }
        )
        onDispose { listener.remove() }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF202020)).padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color(0xFFFFFFFF))
            }
            Text("لوحة مالك LOVE TWO", color = Color(0xFFFFFFFF), fontWeight = FontWeight.Bold)
        }
        Text("طلبات توثيق الحسابات", color = Color(0xFFFFFFFF), modifier = Modifier.padding(vertical = 12.dp))
        if (requests.isEmpty()) {
            Text("لا توجد طلبات توثيق معلّقة حالياً.", color = Color(0xFFBDBDBD))
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(requests, key = { it.id }) { request ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF303030))) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(request.displayName, color = Color(0xFFFFFFFF), fontWeight = FontWeight.Bold)
                        Text(request.email, color = Color(0xFFBDBDBD))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                            Button(
                                enabled = busyId == null,
                                onClick = {
                                    busyId = request.id
                                    manager.reviewRequest(request, true,
                                        onSuccess = { busyId = null; message = "تم توثيق ${request.displayName} ❤️" },
                                        onError = { busyId = null; message = it }
                                    )
                                }
                            ) { Text(if (busyId == request.id) "جارٍ..." else "توثيق") }
                            OutlinedButton(
                                enabled = busyId == null,
                                onClick = {
                                    busyId = request.id
                                    manager.reviewRequest(request, false,
                                        onSuccess = { busyId = null; message = "تم رفض الطلب" },
                                        onError = { busyId = null; message = it }
                                    )
                                }
                            ) { Text("رفض") }
                        }
                    }
                }
            }
        }
        if (message.isNotBlank()) Text(message, color = Color(0xFFFFFFFF), modifier = Modifier.padding(top = 10.dp))
    }
}
