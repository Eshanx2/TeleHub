@file:OptIn(ExperimentalMaterial3Api::class)

package com.telemulti.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = (application as TeleApp).manager
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF1565C0),
                    primaryContainer = Color(0xFFD6E6FB),
                    tertiary = Color(0xFFFFC107),
                )
            ) {
                Root(manager)
            }
        }
    }
}

@Composable
fun Root(mgr: AccountManager) {
    val current = mgr.sessions.firstOrNull { it.id == mgr.currentId }
    when {
        current == null -> {
            LaunchedEffect(Unit) { mgr.addNew() }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        current.step != Step.READY -> LoginScreen(mgr, current)
        else -> HomeScreen(mgr, current)
    }
}

// ======================= লগইন =======================

@Composable
fun LoginScreen(mgr: AccountManager, s: AccountSession) {
    var input by remember(s.id, s.step) { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { mgr.setBangla(!Lang.bn) }) {
                Text(if (Lang.bn) "English" else "বাংলা")
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            tr("টেলিমাল্টি", "TeleMulti"),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Text(
            tr("একসাথে একাধিক টেলিগ্রাম অ্যাকাউন্ট", "Multiple Telegram accounts in one app"),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(32.dp))

        when (s.step) {
            Step.INIT, Step.CLOSED -> CircularProgressIndicator()

            Step.UNSUPPORTED -> Text(
                tr(
                    "এই অ্যাকাউন্টে অতিরিক্ত যাচাই লাগছে যা এই ভার্সনে নেই। অনুগ্রহ করে অন্য অ্যাকাউন্ট চেষ্টা করুন।",
                    "This account needs an extra verification step not supported in this version.",
                )
            )

            else -> {
                val label = when (s.step) {
                    Step.PHONE -> tr("ফোন নম্বর (দেশের কোডসহ)", "Phone number (with country code)")
                    Step.CODE -> tr("টেলিগ্রাম থেকে আসা কোড", "Code sent by Telegram")
                    else -> tr("টু-স্টেপ পাসওয়ার্ড", "Two-step password")
                }
                val hint = if (s.step == Step.PHONE) "+8801XXXXXXXXX" else ""
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(label) },
                    placeholder = { Text(hint) },
                    singleLine = true,
                    visualTransformation = if (s.step == Step.PASSWORD) PasswordVisualTransformation() else VisualTransformation.None,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    enabled = !s.busy && input.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        when (s.step) {
                            Step.PHONE -> s.submitPhone(input)
                            Step.CODE -> s.submitCode(input)
                            else -> s.submitPassword(input)
                        }
                    },
                ) {
                    Text(if (s.busy) tr("অপেক্ষা করুন...", "Please wait...") else tr("এগিয়ে যান", "Continue"))
                }
            }
        }

        val err = s.error
        if (err != null) {
            Spacer(Modifier.height(12.dp))
            Text(err, color = MaterialTheme.colorScheme.error)
        }

        if (mgr.sessions.size > 1) {
            Spacer(Modifier.height(24.dp))
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { mgr.remove(s, logout = false) },
            ) {
                Text(tr("বাতিল করে আগের অ্যাকাউন্টে ফিরুন", "Cancel and go back"))
            }
        }
    }
}

// ======================= হোম (ড্রয়ার + চ্যাট লিস্ট) =======================

@Composable
fun HomeScreen(mgr: AccountManager, s: AccountSession) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var openChat by remember(s.id) { mutableStateOf<ChatItem?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }

    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = openChat == null,
        drawerContent = {
            ModalDrawerSheet {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                    Text(
                        tr("অ্যাকাউন্টসমূহ", "Accounts"),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                    mgr.sessions.forEach { acc ->
                        val label = acc.name.ifEmpty { acc.phone }
                            .ifEmpty { tr("নতুন অ্যাকাউন্ট (লগইন বাকি)", "New account (not logged in)") }
                        NavigationDrawerItem(
                            label = {
                                Column {
                                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (acc.phone.isNotEmpty() && acc.name.isNotEmpty()) {
                                        Text(acc.phone, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            },
                            selected = acc.id == s.id,
                            onClick = {
                                mgr.select(acc.id)
                                scope.launch { drawer.close() }
                            },
                        )
                    }
                    NavigationDrawerItem(
                        label = { Text("＋ " + tr("আরেকটি অ্যাকাউন্ট যোগ করুন", "Add another account")) },
                        selected = false,
                        onClick = {
                            mgr.addNew()
                            scope.launch { drawer.close() }
                        },
                    )
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    NavigationDrawerItem(
                        label = { Text(tr("ভাষা: ", "Language: ") + if (Lang.bn) "English" else "বাংলা") },
                        selected = false,
                        onClick = { mgr.setBangla(!Lang.bn) },
                    )
                    NavigationDrawerItem(
                        label = {
                            Text(
                                tr("এই অ্যাকাউন্ট থেকে লগআউট", "Log out of this account"),
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        selected = false,
                        onClick = {
                            scope.launch { drawer.close() }
                            confirmLogout = true
                        },
                    )
                }
            }
        },
    ) {
        val chat = openChat
        if (chat == null) {
            ChatListScreen(
                s = s,
                onMenu = { scope.launch { drawer.open() } },
                onOpen = { openChat = it },
            )
        } else {
            ChatScreen(s, chat) { openChat = null }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(tr("লগআউট করবেন?", "Log out?")) },
            text = {
                Text(
                    tr(
                        "এই অ্যাকাউন্টটি এই অ্যাপ থেকে সরে যাবে। আপনার টেলিগ্রাম অ্যাকাউন্ট মুছবে না।",
                        "This account will be removed from the app. Your Telegram account is not deleted.",
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    mgr.remove(s, logout = true)
                }) { Text(tr("লগআউট", "Log out"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text(tr("বাতিল", "Cancel")) }
            },
        )
    }
}

@Composable
fun ChatListScreen(s: AccountSession, onMenu: () -> Unit, onOpen: (ChatItem) -> Unit) {
    val sorted = s.chats.values.sortedByDescending { it.date }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(s.name.ifEmpty { "TeleMulti" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (s.phone.isNotEmpty()) {
                            Text(s.phone, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onMenu) { Text("☰", style = MaterialTheme.typography.titleLarge) } },
            )
        },
    ) { pad ->
        if (sorted.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                Text(tr("চ্যাট লোড হচ্ছে...", "Loading chats..."))
            }
        } else {
            LazyColumn(Modifier.padding(pad)) {
                items(sorted, key = { it.id }) { c ->
                    ChatRow(c) { onOpen(c) }
                }
            }
        }
    }
}

@Composable
fun ChatRow(c: ChatItem, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                c.title.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(c.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                c.lastText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            if (c.date > 0) {
                Text(formatTime(c.date), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            }
            if (c.unread > 0) {
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(c.unread.toString(), color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

// ======================= চ্যাট স্ক্রিন =======================

@Composable
fun ChatScreen(s: AccountSession, chat: ChatItem, onBack: () -> Unit) {
    val messages = remember(chat.id) { mutableStateListOf<MessageItem>() }
    var text by remember(chat.id) { mutableStateOf("") }

    BackHandler(onBack = onBack)

    DisposableEffect(chat.id) {
        s.onNewMessage = { cid, m ->
            if (cid == chat.id && messages.none { it.id == m.id }) messages.add(0, m)
        }
        s.onMessageReplaced = { cid, oldId, m ->
            if (cid == chat.id) {
                val i = messages.indexOfFirst { it.id == oldId }
                if (i >= 0) messages[i] = m
                else if (messages.none { it.id == m.id }) messages.add(0, m)
            }
        }
        s.openChat(chat.id) { list ->
            val merged = (list + messages.toList())
                .distinctBy { it.id }
                .sortedWith(compareByDescending<MessageItem> { it.date }.thenByDescending { it.id })
            messages.clear()
            messages.addAll(merged)
        }
        onDispose {
            s.onNewMessage = null
            s.onMessageReplaced = null
            s.closeChat(chat.id)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(chat.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Text("←", style = MaterialTheme.typography.titleLarge) } },
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(tr("মেসেজ লিখুন", "Message")) },
                    maxLines = 4,
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    val t = text.trim()
                    if (t.isNotEmpty()) {
                        s.sendText(chat.id, t)
                        text = ""
                    }
                }) { Text(tr("পাঠান", "Send")) }
            }
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            reverseLayout = true,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        ) {
            items(messages, key = { it.id }) { m -> Bubble(m) }
        }
    }
}

@Composable
fun Bubble(m: MessageItem) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = if (m.outgoing) Arrangement.End else Arrangement.Start,
    ) {
        Box(
            Modifier
                .widthIn(max = 280.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (m.outgoing) MaterialTheme.colorScheme.primaryContainer
                    else Color(0xFFEDEDED)
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Column {
                Text(m.text)
                Text(formatTime(m.date), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            }
        }
    }
}

private fun formatTime(epochSeconds: Int): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochSeconds * 1000L))
