package com.lovetwo.chat

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ContactsScreen(
    onContactSelected: (ContactItem) -> Unit
) {
    val context = LocalContext.current

    var contacts by remember {
        mutableStateOf<List<ContactItem>>(emptyList())
    }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf(false) }
    var retryCount by remember { mutableIntStateOf(0) }

    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        loadError = false
    }

    LaunchedEffect(permissionGranted, retryCount) {
        if (permissionGranted) {
            loading = true
            loadError = false

            try {
                contacts = withContext(Dispatchers.IO) {
                    ContactsManager(context).loadContacts()
                }
            } catch (_: Exception) {
                contacts = emptyList()
                loadError = true
            } finally {
                loading = false
            }
        } else {
            contacts = emptyList()
            loading = false
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            "جهات الاتصال ❤️",
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(Modifier.height(12.dp))

        if (!permissionGranted) {
            Text("يلزم السماح بالوصول إلى جهات الاتصال لاختيار شخص.")

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = {
                    launcher.launch(Manifest.permission.READ_CONTACTS)
                }
            ) {
                Text("السماح بعرض جهات الاتصال")
            }
        } else if (loading) {
            CircularProgressIndicator()
        } else if (loadError) {
            Text("تعذر تحميل جهات الاتصال. تحقق من الإذن ثم أعد المحاولة.")

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = {
                    permissionGranted =
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.READ_CONTACTS
                        ) == PackageManager.PERMISSION_GRANTED
                    retryCount++
                }
            ) {
                Text("إعادة المحاولة")
            }
        } else if (contacts.isEmpty()) {
            Text("لا توجد جهات اتصال")
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
            ) {
                items(contacts) { contact ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onContactSelected(contact)
                            }
                            .padding(vertical = 12.dp)
                    ) {
                        Text(contact.name)
                        Text(
                            contact.phoneNumber,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
