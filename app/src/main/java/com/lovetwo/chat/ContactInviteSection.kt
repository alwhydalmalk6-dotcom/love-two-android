package com.lovetwo.chat

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private fun normalizeYemenPhone(raw: String): String? {
    var digits = raw.mapNotNull { char ->
        char.digitToIntOrNull()?.toString()
    }.joinToString("")

    if (digits.startsWith("00")) {
        digits = digits.drop(2)
    }

    val international = when {
        digits.startsWith("967") -> "+$digits"
        digits.startsWith("0") && digits.length == 10 ->
            "+967${digits.drop(1)}"
        digits.startsWith("7") && digits.length == 9 ->
            "+967$digits"
        else -> return null
    }

    return international.takeIf {
        it.matches(Regex("^\\+9677[0-9]{8}$"))
    }
}

@Composable
fun ContactInviteSection() {
    val context = LocalContext.current
    val inviteManager = remember { InviteManager() }

    var selectedContact by remember {
        mutableStateOf<ContactItem?>(null)
    }
    var message by remember { mutableStateOf("") }
    var creatingInvite by remember { mutableStateOf(false) }
    var recipientEmail by remember { mutableStateOf("") }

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
              OutlinedTextField(
                  value = recipientEmail,
                  onValueChange = { recipientEmail = it },
                  label = { Text("بريد الشريك الإلكتروني") },
                  placeholder = { Text("example@email.com") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth()
              )

            Spacer(Modifier.height(10.dp))

            Button(
                enabled = !creatingInvite,
                onClick = {
                    val phone = normalizeYemenPhone(contact.phoneNumber)

                    if (phone == null) {
                        message = "رقم الهاتف غير صالح. نحتاج رقمًا يمنيًا صحيحًا."
                        return@Button
                    }

                      if (recipientEmail.isBlank()) {
                          message = "أدخل بريد الشريك الإلكتروني أولاً"
                          return@Button
                      }

                    creatingInvite = true
                    message = "جارٍ إنشاء الدعوة..."

                    inviteManager.createInvite(
                          recipientEmail = recipientEmail,
                        recipientPhone = phone,
                        onSuccess = { token ->
                            val invitationLink =
                                "https://love-two-chat.web.app/invite/$token"

                            val invitationText =
                                "مرحبًا ${contact.name} ❤️\n\n" +
                                "أدعوك للانضمام إلى LOVE TWO، " +
                                "مساحتنا الخاصة التي تجمع قلبين فقط.\n\n" +
                                "اضغط على رابط الدعوة للانضمام:\n" +
                                "$invitationLink\n\n" +
                                "أو استخدم رمز الدعوة:\n$token\n\n" +
                                "يجب التسجيل ببريدك الإلكتروني المؤكد. " +
                                "صلاحية الرابط 7 أيام."

                            val encoded = Uri.encode(invitationText)
                            val whatsappNumber = phone.removePrefix("+")

                            try {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(
                                        "https://wa.me/$whatsappNumber?text=$encoded"
                                    )
                                )
                                context.startActivity(intent)
                                message = "تم تجهيز الدعوة. راجع الرسالة واضغط إرسال في واتساب ❤️"
                            } catch (_: Exception) {
                                try {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, invitationText)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(
                                            shareIntent,
                                            "مشاركة دعوة LOVE TWO ❤️"
                                        )
                                    )
                                    message = "تم تجهيز الدعوة. اختر وسيلة المشاركة واضغط إرسال."
                                } catch (_: Exception) {
                                    message = "تعذر فتح المشاركة. لم تُرسل الدعوة."
                                }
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
                if (creatingInvite) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("جارٍ إنشاء الدعوة...")
                } else {
                    Text("إنشاء رابط الدعوة ومشاركته ❤️")
                }
            }
        }

        if (message.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                message,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
