package com.lovetwo.chat

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun ContactInviteSection() {
    val context = LocalContext.current
    val inviteManager = remember { InviteManager() }
    var message by remember { mutableStateOf("") }
    var creatingInvite by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(16.dp))
        Text("اربط قلبك بالشخص الذي تحب", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text("أنشئ دعوة وشاركها معه عبر WhatsApp أو أي تطبيق. لا تحتاج إلى إدخال بريده الإلكتروني.")
        Spacer(Modifier.height(12.dp))
        Button(
            enabled = !creatingInvite,
            onClick = {
                creatingInvite = true
                message = "جارٍ تجهيز رابط الدعوة..."
                inviteManager.createInvite(
                    onSuccess = { token ->
                        val link = "https://love-two-chat.web.app/invite/$token"
                        val invitation = "مرحباً ❤️\n\nأدعوك للانضمام إليّ في LOVE TWO، عالم خاص يجمع قلبين فقط.\n\nافتح رابط الدعوة واطلب الانضمام:\n$link\n\nسيصل طلبك إليّ للموافقة عليه قبل إنشاء المحادثة."
                        try {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, invitation)
                            }
                            context.startActivity(Intent.createChooser(share, "مشاركة دعوة LOVE TWO"))
                            message = "تم إنشاء رابط الدعوة. شاركه مع الشخص المقصود."
                        } catch (_: Exception) {
                            message = "تم إنشاء الدعوة، لكن تعذرت فتح قائمة المشاركة."
                        }
                        creatingInvite = false
                    },
                    onError = { error ->
                        creatingInvite = false
                        message = error
                    }
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            if (creatingInvite) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text("مشاركة الدعوة ❤️")
        }
        if (message.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(message, color = MaterialTheme.colorScheme.primary)
        }
    }
}
