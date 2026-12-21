package com.lovetwo.chat

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.paint
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Background = Color(0xFF100B12)
private val Pink = Color(0xFFF28AB2)
private val White = Color(0xFFFFF5FA)
private val Muted = Color(0xFFB9AAB5)
private val Panel = Color(0xFF1A111C)

@Composable
private fun PulsingHeart(size: Int = 58) {
    val activity = LocalContext.current as? MainActivity
    var active by remember {
        mutableStateOf(
            activity?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == true
        )
    }

    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            active = event == Lifecycle.Event.ON_START ||
                event == Lifecycle.Event.ON_RESUME
            if (event == Lifecycle.Event.ON_STOP ||
                event == Lifecycle.Event.ON_PAUSE) {
                active = false
            }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose {
            activity?.lifecycle?.removeObserver(observer)
        }
    }

    if (active) {
        val transition = rememberInfiniteTransition(label = "heartPulse")
        val scale = transition.animateFloat(
            initialValue = 0.90f,
            targetValue = 1.10f,
            animationSpec = infiniteRepeatable(
                animation = tween(700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "heartScale"
        )
        Text(
            "❤️",
            fontSize = size.sp,
            modifier = Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
        )
    } else {
        Text("❤️", fontSize = size.sp)
    }
}


class MainActivity : ComponentActivity() {
    private val incomingInviteToken = mutableStateOf("")

    private fun readInviteLink(intent: android.content.Intent?) {
        val uri = intent?.data ?: return
        val segments = uri.pathSegments
        val token = when {
            uri.scheme == "https" &&
                uri.host == "love-two-chat.web.app" &&
                segments.size >= 2 &&
                segments[0] == "invite" -> segments[1]

            uri.scheme == "lovetwo" &&
                uri.host == "invite" &&
                segments.isNotEmpty() -> segments[0]

            else -> ""
        }

        if (token.isNotBlank()) {
            incomingInviteToken.value = token.take(100)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readInviteLink(intent)

        setContent {
            MaterialTheme {
                EmailLoginScreen(incomingInviteToken.value)
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readInviteLink(intent)
    }
}

@Composable
fun EmailLoginScreen(initialInviteToken: String = "") {
    val activity = androidx.compose.ui.platform.LocalContext.current as ComponentActivity
    val authManager = remember { EmailAuthManager() }
    val profileManager = remember { ProfileManager() }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isCreatingAccount by remember { mutableStateOf(false) }

    var profilePhone by remember { mutableStateOf("+967") }
    var loggedIn by remember {
        mutableStateOf(authManager.currentUserId() != null)
    }
    var emailVerified by remember {
        mutableStateOf(authManager.isEmailVerified())
    }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    var profileName by remember { mutableStateOf("") }
    var profileLoaded by remember { mutableStateOf(false) }
    var profileNameLoaded by remember { mutableStateOf(false) }
    var profilePhoneLoaded by remember { mutableStateOf(false) }
    var profileSaving by remember { mutableStateOf(false) }
    var profileSaved by remember { mutableStateOf(false) }
    var inviteToken by remember { mutableStateOf("") }

    LaunchedEffect(initialInviteToken) {
        if (initialInviteToken.isNotBlank()) {
            inviteToken = initialInviteToken
            message = "تم استلام رمز الدعوة ❤️"
        }
    }
    var acceptingInvite by remember { mutableStateOf(false) }
    var pairId by remember { mutableStateOf<String?>(null) }
    var pairStatusLoaded by remember { mutableStateOf(false) }
    var pairStatusError by remember { mutableStateOf(false) }

    val pairManager = remember { PairManager() }

    val uid = authManager.currentUserId()

    LaunchedEffect(loggedIn, emailVerified, uid) {
        if (loggedIn && emailVerified && uid != null) {
            profileLoaded = false
            profileNameLoaded = false
            profilePhoneLoaded = false

            profileManager.loadProfile(
                uid = uid,
                onResult = { name ->
                    profileName = name ?: ""
                    profileNameLoaded = true
                    if (profilePhoneLoaded) {
                        profileLoaded = true
                        profileSaved = profileName.isNotBlank() &&
                            profilePhone.isNotBlank()
                    }
                },
                onError = {
                    message = it
                    profileNameLoaded = true
                    if (profilePhoneLoaded) profileLoaded = true
                }
            )

            profileManager.loadPhoneNumber(
                uid = uid,
                onResult = { savedPhone ->
                    profilePhone = savedPhone ?: ""
                    profilePhoneLoaded = true
                    if (profileNameLoaded) {
                        profileLoaded = true
                        profileSaved = profileName.isNotBlank() &&
                            profilePhone.isNotBlank()
                    }
                },
                onError = {
                    message = it
                    profilePhoneLoaded = true
                    if (profileNameLoaded) profileLoaded = true
                }
            )
        }
    }

    DisposableEffect(loggedIn, emailVerified, uid) {
        pairId = null
        pairStatusLoaded = false
        pairStatusError = false

        if (loggedIn && emailVerified && uid != null) {
            val registration = profileManager.listenPairId(
                uid = uid,
                onResult = { newPairId ->
                    pairId = newPairId
                    pairStatusError = false
                    pairStatusLoaded = true
                },
                onError = { error ->
                    message = error
                    pairStatusError = true
                    pairStatusLoaded = true
                }
            )

            onDispose {
                registration.remove()
            }
        } else {
            onDispose { }
        }
    }

    val presenceManager = remember { PresenceManager() }

    DisposableEffect(loggedIn, emailVerified, uid) {
        val observer = LifecycleEventObserver { _, event ->
            if (loggedIn && emailVerified && uid != null) {
                when (event) {
                    Lifecycle.Event.ON_START -> presenceManager.startPresence(uid)
                    Lifecycle.Event.ON_STOP -> presenceManager.stopPresence(uid)
                    else -> Unit
                }
            }
        }

        activity.lifecycle.addObserver(observer)

        if (
            loggedIn &&
            emailVerified &&
            uid != null &&
            activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        ) {
            presenceManager.startPresence(uid)
        }

        onDispose {
            activity.lifecycle.removeObserver(observer)
            if (loggedIn && uid != null) {
                presenceManager.stopPresence(uid)
            }
        }
    }

    val activePairId = pairId

    if (loggedIn && !emailVerified) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            IconButton(
                onClick = {
                    authManager.signOut()
                    loggedIn = false
                    emailVerified = false
                    isCreatingAccount = false
                    loading = false
                    message = "حسابك محفوظ ❤️ يمكنك تسجيل الدخول لاحقاً."
                },
                modifier = Modifier.align(Alignment.Start)
            ) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = "رجوع",
                    tint = Pink
                )
            }

            PulsingHeart()

            Spacer(Modifier.height(20.dp))

            Text(
                "تأكيد بريدك الإلكتروني ❤️",
                color = White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))

            Text(
                "أرسلنا لك رسالة تأكيد. افتح بريدك واضغط رابط التأكيد، ثم ارجع إلى التطبيق.",
                color = Muted,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(22.dp))

            Button(
                onClick = {
                    loading = true
                    message = ""
                    authManager.sendVerificationEmail(
                        onSuccess = {
                            loading = false
                            message = "تم إرسال رسالة التأكيد ❤️"
                        },
                        onError = {
                            loading = false
                            message = it
                        }
                    )
                },
                enabled = !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("إعادة إرسال رسالة التأكيد")
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {
                    loading = true
                    message = ""
                    authManager.reloadUser(
                        onSuccess = { verified ->
                            emailVerified = verified
                            loading = false
                            message = if (verified) {
                                "تم تأكيد بريدك بنجاح ❤️"
                            } else {
                                "لم يتم تأكيد البريد بعد. افتح رسالة التأكيد أولاً."
                            }
                        },
                        onError = {
                            loading = false
                            message = it
                        }
                    )
                },
                enabled = !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("تحققت من بريدي")
            }

            if (loading) {
                Spacer(Modifier.height(16.dp))
                CircularProgressIndicator(color = Pink)
            }

            if (message.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    message,
                    color = Pink,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    if (
        loggedIn &&
        emailVerified &&
        profileSaved &&
        pairStatusLoaded &&
        !pairStatusError &&
        activePairId != null &&
        uid != null
    ) {
        ChatScreen(
            pairId = activePairId,
            currentUserId = uid
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (!loggedIn) {
                    Modifier.paint(
                        painterResource(R.drawable.love_two_login_bg),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Modifier.background(Background)
                }
            )
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.love_two_login),
            contentDescription = "LOVE TWO - AS",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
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
                        profileName = it.take(10)
                        profileSaved = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("اسمك الشخصي") },
                    placeholder = { Text("اكتب اسمك هنا") },
                    supportingText = { Text("${profileName.length} / 10", color = Muted) },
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

                OutlinedTextField(
                    value = profilePhone,
                    onValueChange = {
                        profilePhone = it.filter { c -> c.isDigit() || c == '+' }.take(13)
                        profileSaved = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("رقم هاتفك اليمني") },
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
                                phoneNumber = profilePhone,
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
                            if (profileSaved) "تحديث بياناتي" else "حفظ بياناتي",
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

            if (profileSaved && pairStatusLoaded && !pairStatusError) {
                if (pairId != null) {
                    Text(
                        "أصبحتما مرتبطين في LOVE TWO ❤️",
                        color = Pink,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        "لديك رمز دعوة؟ أدخله هنا للارتباط بالشخص الذي دعاك.",
                        color = White,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = inviteToken,
                        onValueChange = { inviteToken = it.trim().take(50) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("رمز الدعوة") },
                        singleLine = true
                    )

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = {
                            acceptingInvite = true
                            message = ""
                            pairManager.acceptInvite(
                                inviteToken = inviteToken,
                                onSuccess = { newPairId ->
                                    pairId = newPairId
                                    inviteToken = ""
                                    acceptingInvite = false
                                    message = "تم قبول الدعوة وأصبحتم مرتبطين ❤️"
                                },
                                onError = { error ->
                                    acceptingInvite = false
                                    message = error
                                }
                            )
                        },
                        enabled = !acceptingInvite && inviteToken.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (acceptingInvite) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("قبول الدعوة ❤️")
                        }
                    }

                    ContactInviteSection()
                }
            } else if (profileSaved && pairStatusError) {
                Text(
                    "تعذر التحقق من حالة الارتباط. تحقق من اتصال الإنترنت ثم أعد فتح التطبيق.",
                    color = Pink,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp
                )
            } else if (profileSaved) {
                CircularProgressIndicator(color = Pink)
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

        } else {
            Text(
                if (isCreatingAccount) "إنشاء حساب جديد" else "تسجيل الدخول",
                color = White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(18.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it.trim() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("البريد الإلكتروني") },
                placeholder = { Text("example@email.com") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email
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

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("كلمة المرور") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password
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

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    message = ""
                    val cleanEmail = email.trim()

                    if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                        message = "أدخل بريداً إلكترونياً صحيحاً"
                    } else if (password.length < 6) {
                        message = "كلمة المرور يجب أن تكون 6 أحرف على الأقل"
                    } else {
                        loading = true

                        val onError: (String) -> Unit = {
                            message = it
                            loading = false
                        }

                        if (isCreatingAccount) {
                            authManager.createAccount(
                                email = cleanEmail,
                                password = password,
                                onSuccess = {
                                    loggedIn = true
                                    emailVerified = false
                                    authManager.sendVerificationEmail(
                                        onSuccess = {
                                            loading = false
                                            message = "أنشأنا حسابك وأرسلنا رسالة تأكيد إلى بريدك ❤️"
                                        },
                                        onError = {
                                            loading = false
                                            message = "تم إنشاء الحساب، لكن تعذر إرسال رسالة التأكيد. يمكنك إعادة إرسالها من الشاشة التالية."
                                        }
                                    )
                                },
                                onError = onError
                            )
                        } else {
                            authManager.signIn(
                                email = cleanEmail,
                                password = password,
                                onSuccess = {
                                    authManager.reloadUser(
                                        onSuccess = { verified ->
                                            emailVerified = verified
                                            loggedIn = true
                                            loading = false
                                            message = if (verified) {
                                                "تم تسجيل الدخول بنجاح ❤️"
                                            } else {
                                                "يرجى تأكيد بريدك الإلكتروني للمتابعة."
                                            }
                                        },
                                        onError = {
                                            loading = false
                                            message = it
                                        }
                                    )
                                },
                                onError = onError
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
                        if (isCreatingAccount) "إنشاء الحساب ❤️" else "دخول ❤️",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            TextButton(
                onClick = {
                    isCreatingAccount = !isCreatingAccount
                    message = ""
                }
            ) {
                Text(
                    if (isCreatingAccount) "لديك حساب؟ سجّل الدخول" else "ليس لديك حساب؟ أنشئ حساباً",
                    color = Pink
                )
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
