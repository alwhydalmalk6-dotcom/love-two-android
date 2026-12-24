package com.lovetwo.chat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Background = Color(0xFF202020)
private val Accent = Color(0xFFFFFFFF) // لون التمييز أبيض
private val White = Color(0xFFFFFFFF)
private val Muted = Color(0xFFBDBDBD)
private val Panel = Color(0xFF303030)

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
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFFFFFFF),
                    onPrimary = Color(0xFF111111),
                    secondary = Color(0xFFBDBDBD),
                    onSecondary = Color(0xFF111111),
                    background = Color(0xFF202020),
                    onBackground = Color(0xFFFFFFFF),
                    surface = Color(0xFF303030),
                    onSurface = Color(0xFFFFFFFF),
                    surfaceVariant = Color(0xFF424242),
                    onSurfaceVariant = Color(0xFFBDBDBD),
                    outline = Color(0xFF757575)
                )
            ) {
                EmailLoginScreen(incomingInviteToken.value)
                    UpdatePrompt()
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
private fun UpdatePrompt() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var updateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var dismissed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        updateInfo = withContext(Dispatchers.IO) {
            AppUpdateChecker.check(context.applicationContext)
        }
    }

    val update = updateInfo

    if (update != null && !dismissed) {
        AlertDialog(
            onDismissRequest = { dismissed = true },
            title = {
                Text("تحديث جديد متوفر ❤️")
            },
            text = {
                Column {
                    Text("يتوفر إصدار جديد من LOVE TWO: ${update.version}")
                    Spacer(Modifier.height(10.dp))
                    Text("اضغط تحديث الآن لتنزيل النسخة الرسمية.")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "إذا طلب Android السماح بالتثبيت، فعّل السماح ثم ارجع واضغط تحديث الآن مرة أخرى.",
                        color = Muted
                    )
                    if (downloading) {
                        Spacer(Modifier.height(12.dp))
                        Text("جارٍ تنزيل التحديث...")
                    }
                    if (error.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(error, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !downloading,
                    onClick = {
                        scope.launch {
                            downloading = true
                            error = ""
                            try {
                                val file = UpdateInstaller.download(
                                    context,
                                    update.apkUrl
                                )
                                UpdateInstaller.install(context, file)
                            } catch (e: Exception) {
                                error = e.message ?: "تعذر تثبيت التحديث"
                            } finally {
                                downloading = false
                            }
                        }
                    }
                ) {
                    Text("تحديث الآن")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !downloading,
                    onClick = { dismissed = true }
                ) {
                    Text("لاحقاً")
                }
            }
        )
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

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            // Token registration is handled by LaunchedEffect.
        }

    val isOwner = authManager.currentUserEmail()?.equals(LOVE_TWO_OWNER_EMAIL, ignoreCase = true) == true
    var showOwnerDashboard by remember { mutableStateOf(false) }
    var loggingOut by remember { mutableStateOf(false) }
    var logoutMessage by remember { mutableStateOf("") }
    var verificationMessage by remember { mutableStateOf("") }
    var requestingVerification by remember { mutableStateOf(false) }
    val verificationManager = remember { VerificationManager() }
    val inviteManager = remember { InviteManager() }
    var joinRequests by remember { mutableStateOf<List<JoinRequest>>(emptyList()) }
    var approvingInviteId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(loggedIn, emailVerified, uid, pairId) {
        if (loggedIn && emailVerified && uid != null && pairId == null) {
            val registration = inviteManager.listenJoinRequests(
                creatorUid = uid,
                onResult = { joinRequests = it },
                onError = { message = "خطأ طلبات الدعوة: $it" }
            )
            onDispose { registration.remove() }
        } else {
            joinRequests = emptyList()
            onDispose { }
        }
    }

    if (showOwnerDashboard && isOwner && emailVerified) {
        OwnerDashboard(onBack = { showOwnerDashboard = false })
        return
    }

    LaunchedEffect(loggedIn, emailVerified, uid) {
        if (loggedIn && emailVerified && uid != null) {
            profileLoaded = false
            profileNameLoaded = false

            profileManager.loadProfile(
                uid = uid,
                onResult = { name ->
                    profileName = name ?: ""
                    profileNameLoaded = true
                    profileLoaded = true
                    profileSaved = !profileName.isBlank()
                },
                onError = {
                    message = "خطأ تحميل الملف الشخصي: $it"
                    profileNameLoaded = true
                    profileLoaded = true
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
                    message = "خطأ حالة الارتباط: $error"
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

    // FCM_TOKEN_REGISTRATION_EFFECT
    LaunchedEffect(loggedIn, emailVerified, uid) {
        if (loggedIn && emailVerified && uid != null) {
            FcmTokenManager().registerCurrentToken { error ->
                message = "تعذر تسجيل الإشعارات: $error"
            }

            if (
                Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(
                    activity,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(
                    Manifest.permission.POST_NOTIFICATIONS
                )
            }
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
                    tint = White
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
                CircularProgressIndicator(color = Accent)
            }

            if (message.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    message,
                    color = Accent,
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
        LoveTwoHomeScreen(
            pairId = activePairId,
            currentUserId = uid,
            isOwner = isOwner,
            onOpenOwnerDashboard = { showOwnerDashboard = true },
            isLoggingOut = loggingOut,
            logoutMessage = logoutMessage,
            onLogout = {
                if (!loggingOut) {
                    loggingOut = true
                    logoutMessage = ""

                    FcmTokenManager().unregisterCurrentUserTokens(
                        onSuccess = {
                            authManager.signOut()
                            loggedIn = false
                            emailVerified = false
                            profileSaved = false
                            profileLoaded = false
                            profileNameLoaded = false
                            pairStatusLoaded = false
                            pairStatusError = false
                            pairId = null
                            showOwnerDashboard = false
                            loggingOut = false
                            logoutMessage = ""
                        },
                        onError = { error ->
                            loggingOut = false
                            logoutMessage = "تعذر تسجيل الخروج بأمان: $error"
                        }
                    )
                }
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        PulsingHeart(size = 68)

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
                color = Accent,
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
                CircularProgressIndicator(color = Accent)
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
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = Muted,
                        focusedLabelColor = Accent,
                        unfocusedLabelColor = Muted,
                        cursorColor = Accent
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
                        containerColor = Accent,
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
                        color = Accent,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            if (isOwner) {
                OutlinedButton(
                    onClick = { showOwnerDashboard = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("لوحة تحكم المالك 🔐", color = Accent)
                }
            } else if (profileSaved) {
                OutlinedButton(
                    enabled = !requestingVerification,
                    onClick = {
                        requestingVerification = true
                        verificationManager.requestVerification(
                            onSuccess = {
                                requestingVerification = false
                                verificationMessage = "تم إرسال طلب التوثيق إلى المالك ❤️"
                            },
                            onError = {
                                requestingVerification = false
                                verificationMessage = it
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (requestingVerification) "جارٍ إرسال الطلب..." else "طلب التوثيق الأزرق")
                }
            }

            if (verificationMessage.isNotBlank()) {
                Text(verificationMessage, color = Accent, textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(12.dp))

            if (profileSaved && pairStatusLoaded && !pairStatusError) {
                if (pairId != null) {
                    Text(
                        "أصبحتما مرتبطين في LOVE TWO ❤️",
                        color = Accent,
                        textAlign = TextAlign.Center
                    )
                } else {
                    if (inviteToken.isNotBlank()) {
                        Text(
                            "وصلتك دعوة للانضمام إلى LOVE TWO. أرسل طلبك لصاحب الدعوة، ولن يتم الربط إلا بعد موافقته.",
                            color = White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                acceptingInvite = true
                                message = ""
                                pairManager.requestJoinInvite(
                                    inviteToken = inviteToken,
                                    onSuccess = {
                                        inviteToken = ""
                                        acceptingInvite = false
                                        message = "تم إرسال طلب الانضمام. انتظر موافقة صاحب الدعوة."
                                    },
                                    onError = { error ->
                                        acceptingInvite = false
                                        message = error
                                    }
                                )
                            },
                            enabled = !acceptingInvite,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (acceptingInvite) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            else Text("طلب الانضمام")
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    if (joinRequests.isNotEmpty()) {
                        Text("طلبات الانضمام إلى دعوتك", color = White, fontWeight = FontWeight.Bold)
                        joinRequests.forEach { request ->
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                colors = CardDefaults.cardColors(containerColor = Panel)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(request.requesterName, color = White, fontWeight = FontWeight.Bold)
                                    Text("يريد الانضمام إلى محادثتك الخاصة.", color = Muted)
                                    Button(
                                        enabled = approvingInviteId == null,
                                        onClick = {
                                            approvingInviteId = request.inviteId
                                            pairManager.approveJoinRequest(
                                                inviteId = request.inviteId,
                                                onSuccess = {
                                                    approvingInviteId = null
                                                    message = "تمت الموافقة وإنشاء المحادثة الخاصة."
                                                },
                                                onError = {
                                                    approvingInviteId = null
                                                    message = it
                                                }
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                    ) {
                                        Text(if (approvingInviteId == request.inviteId) "جارٍ الربط..." else "موافقة وربط الحسابين")
                                    }
                                }
                            }
                        }
                    }

                    ContactInviteSection()
                }
            } else if (profileSaved && pairStatusError) {
                Text(
                    "تعذر التحقق من حالة الارتباط. تحقق من اتصال الإنترنت ثم أعد فتح التطبيق.",
                    color = Accent,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp
                )
            } else if (profileSaved) {
                CircularProgressIndicator(color = Accent)
            }

            if (message.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    message,
                    color = Accent,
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
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = Muted,
                    focusedLabelColor = Accent,
                    unfocusedLabelColor = Muted,
                    cursorColor = Accent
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
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = Muted,
                    focusedLabelColor = Accent,
                    unfocusedLabelColor = Muted,
                    cursorColor = Accent
                )
            )

            TextButton(
                onClick = {
                    if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
                        message = "أدخل بريدك الإلكتروني أولاً لاستعادة كلمة المرور"
                    } else {
                        loading = true
                        authManager.sendPasswordReset(
                            email = email,
                            onSuccess = {
                                loading = false
                                message = "أرسلنا رابط استعادة كلمة المرور إلى بريدك ❤️"
                            },
                            onError = {
                                loading = false
                                message = it
                            }
                        )
                    }
                },
                enabled = !loading && !isCreatingAccount
            ) {
                Text("نسيت كلمة المرور؟", color = Accent)
            }

            Spacer(Modifier.height(8.dp))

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
                    containerColor = Accent,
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
                    color = Accent
                )
            }

            if (message.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    message,
                    color = Accent,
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
