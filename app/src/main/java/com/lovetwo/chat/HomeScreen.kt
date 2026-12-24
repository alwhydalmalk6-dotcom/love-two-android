package com.lovetwo.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val HomeBackground = Color(0xFFF5F6F6)
private val HomeGreen = Color(0xFF075E54)
private val HomeLightGreen = Color(0xFF128C7E)
private val HomeText = Color(0xFF202C33)
private val HomeMuted = Color(0xFF667781)
private val HomeWhite = Color.White

private enum class LoveTwoTab(val title: String, val symbol: String) {
    CHATS("المحادثات", "💬"),
    STATUS("الحالات", "◉"),
    CALLS("المكالمات", "☎"),
    SETTINGS("الإعدادات", "⚙")
}

@Composable
fun LoveTwoHomeScreen(
    pairId: String,
    currentUserId: String,
    isOwner: Boolean = false,
    onOpenOwnerDashboard: () -> Unit = {},
    isLoggingOut: Boolean = false,
    logoutMessage: String = "",
    onLogout: () -> Unit = {}
) {
    var showLogoutConfirmation by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(LoveTwoTab.CHATS) }
    var showChat by remember { mutableStateOf(false) }
    var partner by remember { mutableStateOf<PartnerProfile?>(null) }

    val pairManager = remember { PairManager() }

    LaunchedEffect(pairId) {
        pairManager.loadPartnerProfile(
            pairId = pairId,
            onResult = { partner = it },
            onError = { }
        )
    }

    BackHandler(enabled = showChat) {
        showChat = false
    }

    if (showChat) {
        ChatScreen(
            pairId = pairId,
            currentUserId = currentUserId,
            isOwner = isOwner,
            onOpenOwnerDashboard = onOpenOwnerDashboard,
            onBack = { showChat = false }
        )
        return
    }

    Scaffold(
        containerColor = HomeBackground,
        topBar = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HomeGreen)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "LOVE TWO ❤️",
                            color = HomeWhite,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "عالم خاص يجمع قلبين فقط",
                            color = Color(0xFFD5EAE6),
                            fontSize = 12.sp
                        )
                    }

                    if (isOwner) {
                        TextButton(onClick = onOpenOwnerDashboard) {
                            Text("🔐", fontSize = 22.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HomeGreen),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(
                        LoveTwoTab.CHATS,
                        LoveTwoTab.STATUS,
                        LoveTwoTab.CALLS
                    ).forEach { tab ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedTab = tab }
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                tab.title,
                                color = HomeWhite,
                                fontSize = 14.sp,
                                fontWeight = if (selectedTab == tab) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                }
                            )
                            Spacer(Modifier.height(7.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .background(
                                        if (selectedTab == tab) {
                                            Color.White
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = HomeWhite) {
                LoveTwoTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = {
                            selectedTab = tab
                        },
                        icon = {
                            Text(tab.symbol, fontSize = 20.sp)
                        },
                        label = {
                            Text(tab.title, fontSize = 10.sp)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = HomeGreen,
                            selectedTextColor = HomeGreen,
                            indicatorColor = Color(0xFFD8F2EC),
                            unselectedIconColor = HomeMuted,
                            unselectedTextColor = HomeMuted
                        )
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                LoveTwoTab.CHATS -> {
                    Text(
                        "محادثاتك الخاصة",
                        color = HomeText,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(
                            start = 18.dp,
                            top = 20.dp,
                            bottom = 12.dp
                        )
                    )

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .clickable { showChat = true },
                        colors = CardDefaults.cardColors(
                            containerColor = HomeWhite
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .background(
                                        Color(0xFFD8F2EC),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("❤️", fontSize = 27.sp)
                            }

                            Spacer(Modifier.width(13.dp))

                            Column(Modifier.weight(1f)) {
                                Text(
                                    partner?.displayName ?: "شريك حياتك",
                                    color = HomeText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    "افتح محادثتك الخاصة ❤️",
                                    color = HomeMuted,
                                    fontSize = 13.sp
                                )
                            }

                            Text(
                                "›",
                                color = HomeGreen,
                                fontSize = 30.sp
                            )
                        }
                    }

                    Text(
                        "هذه المساحة خاصة بكما فقط.",
                        color = HomeMuted,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        textAlign = TextAlign.Center
                    )
                }

                LoveTwoTab.STATUS -> {
                    Text(
                        "الحالات",
                        color = HomeText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(18.dp)
                    )

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = HomeWhite
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("❤️", fontSize = 34.sp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    "حالتي",
                                    color = HomeText,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "ستتم إضافة نشر الحالات ومشاهدتها في المرحلة التالية.",
                                    color = HomeMuted,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                LoveTwoTab.CALLS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("☎", fontSize = 52.sp)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "المكالمات",
                            color = HomeText,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "سيُضاف سجل المكالمات والاتصال الصوتي والمرئي بعد تجهيز نظام الاتصال.",
                            color = HomeMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }

                LoveTwoTab.SETTINGS -> {
                    Text(
                        "الإعدادات",
                        color = HomeText,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(18.dp)
                    )

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = HomeWhite
                        )
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text(
                                "LOVE TWO ❤️",
                                color = HomeGreen,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "حساب خاص لشخصين فقط",
                                color = HomeText
                            )
                            HorizontalDivider(
                                Modifier.padding(vertical = 12.dp)
                            )
                            Text(
                                "الخصوصية",
                                color = HomeText,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "لا يمكن إضافة شخص ثالث إلى محادثتكما.",
                                color = HomeMuted,
                                fontSize = 13.sp
                            )
                            if (isOwner) {
                                TextButton(
                                    onClick = onOpenOwnerDashboard
                                ) {
                                    Text("لوحة المالك 🔐")
                                }
                            }

                            HorizontalDivider(
                                Modifier.padding(vertical = 12.dp)
                            )

                            if (logoutMessage.isNotBlank()) {
                                Text(
                                    logoutMessage,
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 13.sp
                                )
                            }

                            TextButton(
                                onClick = { showLogoutConfirmation = true },
                                enabled = !isLoggingOut
                            ) {
                                Text(
                                    if (isLoggingOut) "جارٍ تسجيل الخروج..." else "تسجيل الخروج 🚪",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            if (showLogoutConfirmation) {
                                AlertDialog(
                                    onDismissRequest = {
                                        if (!isLoggingOut) {
                                            showLogoutConfirmation = false
                                        }
                                    },
                                    title = {
                                        Text("تأكيد تسجيل الخروج")
                                    },
                                    text = {
                                        Text(
                                            "سيتم تسجيل الخروج من هذا الجهاز فقط. " +
                                            "سيبقى حسابك ورسائلك وربطك بالشريك محفوظًا."
                                        )
                                    },
                                    confirmButton = {
                                        TextButton(
                                            onClick = {
                                                showLogoutConfirmation = false
                                                onLogout()
                                            },
                                            enabled = !isLoggingOut
                                        ) {
                                            Text("تأكيد الخروج")
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(
                                            onClick = {
                                                showLogoutConfirmation = false
                                            },
                                            enabled = !isLoggingOut
                                        ) {
                                            Text("إلغاء")
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
