package com.lovetwo.chat

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun ContactInviteSection() {
    val context = LocalContext.current
    var selectedContact by remember { mutableStateOf<ContactItem?>(null) }
    var message by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
    ) {
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        Text(
            "ادعُ من تحب إلى LOVE TWO ❤️",
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(Modifier.height(12.dp))

        ContactsScreen { contact ->
            selectedContact = contact
            message = ""
        }

        selectedContact?.let { contact ->
            Spacer(Modifier.height(12.dp))

            Text("جهة الاتصال المختارة: ${contact.name}")

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = {
                    val number = contact.phoneNumber.filter { it.isDigit() }
                    val text = Uri.encode(
                        "مرحبًا ${contact.name} ❤️\n" +
                        "أدعوك للانضمام إلى تطبيق LOVE TWO، " +
                        "مساحتنا الخاصة التي تجمع قلبين فقط."
                    )

                    try {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://wa.me/$number?text=$text")
                        )
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        message = "تعذر فتح واتساب"
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("إرسال دعوة عبر واتساب ❤️")
            }
        }

        if (message.isNotBlank()) {
            Text(message, color = MaterialTheme.colorScheme.error)
        }
    }
}
