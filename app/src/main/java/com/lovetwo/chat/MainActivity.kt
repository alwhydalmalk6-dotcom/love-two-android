package com.lovetwo.chat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Background = Color(0xFF100B12)
private val Pink = Color(0xFFF28AB2)
private val White = Color(0xFFFFF5FA)
private val Muted = Color(0xFFB9AAB5)
private val Panel = Color(0xFF1A111C)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                PhoneLoginScreen()
            }
        }
    }
}

@Composable
fun PhoneLoginScreen() {
    val activity = androidx.compose.ui.platform.LocalContext.current as ComponentActivity
    val authManager = remember { PhoneAuthManager(activity) }
    val profileManager = remember { ProfileManager() }

    var phone by remember { mutableStateOf("+967") }
    var code by remember { mutableStateOf("") }
    var codeSent by remember { mutableStateOf(false) }
    var loggedIn by remember {
        mutableStateOf(authManager.currentUserId() != null)
    }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    var profileName by remember { mutableStateOf("") }
    var profileLoaded by remember { mutableStateOf(false) }
    var profileSaving by remember { mutableStateOf(false) }
    var profileSaved by remember { mutableStateOf(false) }

    val uid = authManager.currentUserId()

    LaunchedEffect(loggedIn) {
        if (loggedIn && uid != null) {
            profileManager.loadProfile(
                uid = uid,
                onResult = { name ->
                    profileName = name ?: ""
                    profileLoaded = true
                    profileSaved = !name.isNullOrBlank()
                },
                onError = {
                    message = it
                    profileLoaded = true
                }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.Favorite,
            contentDescription = null,
            tint = Pink,
            modifier = Modifier.size(58.dp)
        )

        Spacer(Modifier.height(14.dp))

        Text(
            "LOVE TWO ❤️",
            color = White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            "عالم خاص يجمع قلبين فقط",
            color = Muted,
            fontSize = 14.sp
        )

        Spacer(Modifier.height(38.dp))

        if (loggedIn) {
            Text(
                "مرحبًا بك في LOVE TWO ❤️",
                color = Pink,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))

            Text(
                "أنشئ اسمك الشخصي الذي سيظهر للطرف الآخر.",
                color = White,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(20.dp))

            if (!profileLoaded) {
                CircularProgressIndicator(color = Pink)
            } else {
                OutlinedTextField(
                    value = profileName,
                    onValueChange = {
                        profileName = it.take(30)
                        profileSaved = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("اسمك الشخصي") },
                    placeholder = { Text("اكتب اسمك هنا") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = White,
                        unfocusedTextColor = White,
                        focusedBorderColor = Pink,
                        unfocusedBorderColor = Muted,
                        focusedLabelColor = Pink,
                        unfocusedLabelColor = Muted,
                        cursorColor = Pink
                    )
                )

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = {
                        val cleanName = profileName.trim()
                        if (cleanName.length < 2) {
                            message = "الاسم يجب أن يحتوي على حرفين على الأقل"
                        } else if (uid == null) {
                            message = "تعذر العثور على حسابك"
                        } else {
                            profileSaving = true
                            message = ""

                            profileManager.saveProfile(
                                uid = uid,
                                displayName = cleanName,
                                onSuccess = {
                                    profileSaving = false
                                    profileSaved = true
                                    message = "تم حفظ اسمك بنجاح ❤️"
                                },
                                onError = {
                                    profileSaving = false
                                    message = it
                                }
                            )
                        }
                    },
                    enabled = !profileSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Pink,
                        contentColor = Background
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (profileSaving) {
                        CircularProgressIndicator(
                            color = Background,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Text(
                            if (profileSaved) "تحديث الاسم" else "حفظ الاسم",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (profileSaved) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "اسمك المحفوظ: $profileName",
                        color = Pink,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            ContactInviteSection()

            if (message.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    message,
                    color = Pink,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp
                )
            }

        } else {
            Text(
                if (codeSent) "أدخل رمز التحقق" else "تسجيل الدخول برقم الهاتف",
                color = White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(18.dp))

            if (!codeSent) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("رقم الهاتف مع مفتاح الدولة") },
                    placeholder = { Text("+9677XXXXXXXX") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone
                    ),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = White,
                        unfocusedTextColor = White,
                        focusedBorderColor = Pink,
                        unfocusedBorderColor = Muted,
                        focusedLabelColor = Pink,
                        unfocusedLabelColor = Muted,
                        cursorColor = Pink
                    )
                )
            } else {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter(Char::isDigit).take(6) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("رمز SMS") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = White,
                        unfocusedTextColor = White,
                        focusedBorderColor = Pink,
                        unfocusedBorderColor = Muted,
                        focusedLabelColor = Pink,
                        unfocusedLabelColor = Muted,
                        cursorColor = Pink
                    )
                )
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    message = ""
                    loading = true

                    if (!codeSent) {
                        if (!phone.startsWith("+") || phone.length < 8) {
                            message = "أدخل الرقم بصيغة دولية صحيحة مثل +9677XXXXXXXX"
                            loading = false
                        } else {
                            authManager.sendCode(
                                phoneNumber = phone.trim(),
                                onCodeSent = {
                                    codeSent = true
                                    loading = false
                                    message = "تم إرسال الرمز. تحقق من رسائلك."
                                },
                                onVerified = {
                                    loggedIn = true
                                    loading = false
                                },
                                onError = {
                                    message = it
                                    loading = false
                                }
                            )
                        }
                    } else {
                        if (code.length < 6) {
                            message = "أدخل رمز التحقق المكوّن من 6 أرقام"
                            loading = false
                        } else {
                            authManager.verifyCode(
                                code = code,
                                onSuccess = {
                                    loggedIn = true
                                    loading = false
                                },
                                onError = {
                                    message = it
                                    loading = false
                                }
                            )
                        }
                    }
                },
                enabled = !loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Pink,
                    contentColor = Background
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        color = Background,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Text(
                        if (codeSent) "تأكيد الرمز" else "إرسال رمز التحقق",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (codeSent) {
                TextButton(onClick = {
                    codeSent = false
                    code = ""
                    message = ""
                }) {
                    Text("تغيير رقم الهاتف", color = Pink)
                }
            }

            if (message.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    message,
                    color = Pink,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        Text(
            "خصوصيتك تجمعنا ❤️",
            color = Muted,
            fontSize = 12.sp
        )
    }
}
