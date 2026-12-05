package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CallDirection
import com.example.data.model.CallLog
import com.example.data.model.CallType
import com.example.data.model.ChatThread
import com.example.data.model.ContactEntry
import com.example.data.model.CountryConfig
import com.example.data.model.MessageType
import com.example.data.model.UserProfile
import com.example.data.model.VoiceServer
import com.example.ui.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ActiveFreeServerBanner(
    server: VoiceServer,
    onSwitchServer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onSwitchServer)
            .testTag("active_free_server_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = server.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (server.freeServer) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.secondary,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "FREE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${server.region} • ${server.latencyMs}ms • Unlimited Free Calls",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
            Text(
                text = "Switch",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 1. CHATS TAB
// -----------------------------------------------------------------------------

@Composable
fun ChatsTabScreen(
    chatsState: UiState<List<ChatThread>>,
    contacts: List<ContactEntry>,
    countries: List<CountryConfig>,
    activeServer: VoiceServer,
    onSwitchServerClick: () -> Unit,
    onOpenChat: (ChatThread) -> Unit,
    onStartNewChat: (name: String, fullPhone: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var showNewChatDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            ActiveFreeServerBanner(
                server = activeServer,
                onSwitchServer = onSwitchServerClick,
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search chats or numbers") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            when (chatsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    EmptyTabPlaceholder(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = "Unable to load chats",
                        subtitle = chatsState.message,
                        actionLabel = "Start New Chat",
                        onAction = { showNewChatDialog = true }
                    )
                }
                is UiState.Success -> {
                    val filtered = remember(chatsState.data, search) {
                        if (search.isBlank()) chatsState.data
                        else chatsState.data.filter {
                            it.peerName.contains(search, true) || it.peerPhone.contains(search, true)
                        }
                    }
                    if (filtered.isEmpty()) {
                        EmptyTabPlaceholder(
                            icon = Icons.Outlined.ChatBubbleOutline,
                            title = "No conversations yet",
                            subtitle = "Start a free encrypted chat, voice note, photo, or HD call on EFecall.",
                            actionLabel = "New Chat",
                            onAction = { showNewChatDialog = true }
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 88.dp)
                        ) {
                            items(filtered, key = { it.id }) { thread ->
                                ChatThreadCard(
                                    thread = thread,
                                    onClick = { onOpenChat(thread) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showNewChatDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("new_chat_fab")
        ) {
            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "New chat")
        }
    }

    if (showNewChatDialog) {
        NewChatOrCallDialog(
            title = "Start New Chat",
            confirmLabel = "Open Chat",
            contacts = contacts,
            countries = countries,
            onConfirm = { name, fullPhone ->
                showNewChatDialog = false
                onStartNewChat(name, fullPhone)
            },
            onDismiss = { showNewChatDialog = false }
        )
    }
}

@Composable
private fun ChatThreadCard(thread: ChatThread, onClick: () -> Unit) {
    val timeText = remember(thread.updatedAt, thread.createdAt) {
        val ts = thread.updatedAt ?: thread.createdAt
        ts?.toDate()?.let { SimpleDateFormat("hh:mm a", Locale.getDefault()).format(it) } ?: "Now"
    }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("chat_card_${thread.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarInitials(name = thread.peerName, sizeDp = 50)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = thread.peerName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val typeIcon = when (thread.resolvedLastMessageType()) {
                        MessageType.PHOTO -> Icons.Filled.Image
                        MessageType.VIDEO -> Icons.Filled.Videocam
                        MessageType.VOICE -> Icons.Filled.Mic
                        MessageType.FILE -> Icons.Filled.AttachFile
                        MessageType.CALL -> Icons.Filled.Call
                        MessageType.TEXT -> null
                    }
                    if (typeIcon != null) {
                        Icon(
                            imageVector = typeIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = thread.lastMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 2. CALLS TAB
// -----------------------------------------------------------------------------

@Composable
fun CallsTabScreen(
    callsState: UiState<List<CallLog>>,
    contacts: List<ContactEntry>,
    countries: List<CountryConfig>,
    activeServer: VoiceServer,
    onSwitchServerClick: () -> Unit,
    onPlaceCall: (peerName: String, peerPhone: String, callType: CallType) -> Unit,
    onTestIncomingRing: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            ActiveFreeServerBanner(
                server = activeServer,
                onSwitchServer = onSwitchServerClick,
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onTestIncomingRing,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("test_incoming_call_button")
            ) {
                Icon(Icons.Filled.CallReceived, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test Incoming Call Top Alert")
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (callsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    EmptyTabPlaceholder(
                        icon = Icons.Filled.Call,
                        title = "Could not load call logs",
                        subtitle = callsState.message,
                        actionLabel = "Make Free Call",
                        onAction = { showDialDialog = true }
                    )
                }
                is UiState.Success -> {
                    if (callsState.data.isEmpty()) {
                        EmptyTabPlaceholder(
                            icon = Icons.Filled.Call,
                            title = "No calls yet",
                            subtitle = "Enjoy free HD voice & video calls worldwide via ${activeServer.name}.",
                            actionLabel = "Start Free Call",
                            onAction = { showDialDialog = true }
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 88.dp)
                        ) {
                            items(callsState.data, key = { it.id }) { call ->
                                CallLogCard(
                                    call = call,
                                    onVoiceCall = { onPlaceCall(call.peerName, call.peerPhone, CallType.VOICE) },
                                    onVideoCall = { onPlaceCall(call.peerName, call.peerPhone, CallType.VIDEO) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showDialDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("new_call_fab")
        ) {
            Icon(Icons.Filled.Dialpad, contentDescription = "Dial free call")
        }
    }

    if (showDialDialog) {
        QuickDialDialog(
            contacts = contacts,
            countries = countries,
            activeServer = activeServer,
            onCall = { name, phone, type ->
                showDialDialog = false
                onPlaceCall(name, phone, type)
            },
            onDismiss = { showDialDialog = false }
        )
    }
}

@Composable
private fun CallLogCard(
    call: CallLog,
    onVoiceCall: () -> Unit,
    onVideoCall: () -> Unit
) {
    val dateStr = remember(call.createdAt) {
        call.createdAt?.toDate()?.let {
            SimpleDateFormat("MMM d, hh:mm a", Locale.getDefault()).format(it)
        } ?: "Just now"
    }
    val dirIcon = when (call.resolvedDirection()) {
        CallDirection.OUTGOING -> Icons.Filled.CallMade
        CallDirection.INCOMING -> Icons.Filled.CallReceived
        CallDirection.MISSED -> Icons.Filled.CallMissed
    }
    val dirTint = if (call.resolvedDirection() == CallDirection.MISSED)
        MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarInitials(name = call.peerName, sizeDp = 46)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = call.peerName, style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(dirIcon, contentDescription = null, tint = dirTint, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$dateStr • ${call.durationSec}s",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${if (call.freeCall) "FREE • " else ""}${call.serverName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onVoiceCall) {
                Icon(Icons.Filled.Call, contentDescription = "Voice call", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onVideoCall) {
                Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 3. CONTACTS TAB
// -----------------------------------------------------------------------------

@Composable
fun ContactsTabScreen(
    contactsState: UiState<List<ContactEntry>>,
    countries: List<CountryConfig>,
    onAddContact: (name: String, dialCode: String, phone: String) -> Unit,
    onToggleFavorite: (ContactEntry) -> Unit,
    onDeleteContact: (String) -> Unit,
    onChatContact: (ContactEntry) -> Unit,
    onVoiceCallContact: (ContactEntry) -> Unit,
    onVideoCallContact: (ContactEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search contacts by name or number") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))

            when (contactsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    EmptyTabPlaceholder(
                        icon = Icons.Filled.PersonAdd,
                        title = "Contacts unavailable",
                        subtitle = contactsState.message,
                        actionLabel = "Add Contact",
                        onAction = { showAddDialog = true }
                    )
                }
                is UiState.Success -> {
                    val filtered = remember(contactsState.data, search) {
                        if (search.isBlank()) contactsState.data
                        else contactsState.data.filter {
                            it.name.contains(search, true) || it.phoneNumber.contains(search, true)
                        }
                    }
                    if (filtered.isEmpty()) {
                        EmptyTabPlaceholder(
                            icon = Icons.Filled.PersonAdd,
                            title = "Your EFecall Contacts",
                            subtitle = "Save friends & family in +968 Oman or worldwide for one-tap free calls.",
                            actionLabel = "Add Contact",
                            onAction = { showAddDialog = true }
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 88.dp)
                        ) {
                            items(filtered, key = { it.id }) { contact ->
                                ContactCard(
                                    contact = contact,
                                    onChat = { onChatContact(contact) },
                                    onVoiceCall = { onVoiceCallContact(contact) },
                                    onVideoCall = { onVideoCallContact(contact) },
                                    onToggleFavorite = { onToggleFavorite(contact) },
                                    onDelete = { onDeleteContact(contact.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_contact_fab")
        ) {
            Icon(Icons.Filled.PersonAdd, contentDescription = "Add contact")
        }
    }

    if (showAddDialog) {
        AddContactDialog(
            countries = countries,
            onSave = { name, code, phone ->
                showAddDialog = false
                onAddContact(name, code, phone)
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
private fun ContactCard(
    contact: ContactEntry,
    onChat: () -> Unit,
    onVoiceCall: () -> Unit,
    onVideoCall: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarInitials(name = contact.name, sizeDp = 46)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = contact.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${contact.countryCode} ${contact.phoneNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = contact.statusNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (contact.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = "Favorite",
                    tint = if (contact.favorite) Color(0xFFE09112) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onChat) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Chat", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onVoiceCall) {
                Icon(Icons.Filled.Call, contentDescription = "Voice call", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onVideoCall) {
                Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = MaterialTheme.colorScheme.secondary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete contact", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 4. PROFILE TAB
// -----------------------------------------------------------------------------

@Composable
fun ProfileTabScreen(
    profileState: UiState<UserProfile?>,
    activeServer: VoiceServer,
    isAdmin: Boolean,
    onSwitchServerClick: () -> Unit,
    onUpdateProfile: (name: String, about: String, photoUrl: String?) -> Unit,
    onEditPhoneClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data
    var showEditDialog by remember { mutableStateOf(false) }

    // Zero-permission Photo Picker for profile avatar
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null && profile != null) {
            onUpdateProfile(profile.displayName, profile.about, uri.toString())
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        if (!profile?.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = profile?.photoUrl,
                                contentDescription = "Profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                            )
                        } else {
                            AvatarInitials(
                                name = profile?.displayName ?: "EF",
                                sizeDp = 92
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "Change photo",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = profile?.displayName ?: "EFecall User",
                        style = MaterialTheme.typography.headlineSmall
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onEditPhoneClick)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Phone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (profile?.phoneNumber.isNullOrBlank()) "Tap to verify mobile"
                            else "${profile?.countryCode} ${profile?.phoneNumber}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = profile?.about ?: "Available on EFecall Free Calling",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedButton(
                        onClick = { showEditDialog = true },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.testTag("edit_profile_button")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit Name & About")
                    }
                }
            }
        }

        item {
            ProfileMenuCard(
                icon = Icons.Filled.Dns,
                title = "Free Calling Server",
                subtitle = "${activeServer.name} (${activeServer.latencyMs}ms • FREE)",
                onClick = onSwitchServerClick,
                testTag = "profile_server_menu"
            )
        }

        item {
            ProfileMenuCard(
                icon = Icons.Filled.Settings,
                title = "Settings",
                subtitle = "HD Audio, Low Data Mode, Notifications & Theme",
                onClick = onOpenSettings,
                testTag = "profile_settings_menu"
            )
        }

        item {
            ProfileMenuCard(
                icon = Icons.Filled.AdminPanelSettings,
                title = "Admin Panel",
                subtitle = if (isAdmin) "Total/Active Users, Block/Unblock, Countries & Free Servers"
                else "View admin tools & platform controls",
                onClick = onOpenAdminPanel,
                badge = if (isAdmin) "ADMIN" else null,
                testTag = "profile_admin_menu"
            )
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onLogout,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("logout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Logout", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showEditDialog && profile != null) {
        EditProfileDialog(
            currentName = profile.displayName,
            currentAbout = profile.about,
            onSave = { name, about ->
                showEditDialog = false
                onUpdateProfile(name, about, null)
            },
            onDismiss = { showEditDialog = false }
        )
    }
}

@Composable
private fun ProfileMenuCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    badge: String? = null,
    testTag: String
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = title, style = MaterialTheme.typography.titleMedium)
                    if (badge != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// SHARED COMPONENTS & DIALOGS
// -----------------------------------------------------------------------------

@Composable
fun AvatarInitials(name: String, sizeDp: Int) {
    val initials = remember(name) {
        name.trim().split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "EF" }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary
                    )
                )
            )
    ) {
        Text(
            text = initials,
            style = if (sizeDp >= 72) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun EmptyTabPlaceholder(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(text = title, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(onClick = onAction, shape = MaterialTheme.shapes.medium) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(actionLabel)
        }
    }
}

@Composable
private fun AddContactDialog(
    countries: List<CountryConfig>,
    onSave: (name: String, dialCode: String, phone: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedCountry by remember { mutableStateOf(countries.firstOrNull { it.dialCode == "+968" } ?: countries.first()) }
    var phone by remember { mutableStateOf("") }
    var showCountries by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add EFecall Contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = { showCountries = true }) {
                        Text("${selectedCountry.flagEmoji} ${selectedCountry.dialCode}")
                    }
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.filter { c -> c.isDigit() }.take(15) },
                        label = { Text("Mobile") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, selectedCountry.dialCode, phone) },
                enabled = name.isNotBlank() && phone.length >= 3
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showCountries) {
        CountryPickerDialog(
            countries = countries,
            selectedCountry = selectedCountry,
            onSelect = {
                selectedCountry = it
                showCountries = false
            },
            onDismiss = { showCountries = false }
        )
    }
}

@Composable
private fun NewChatOrCallDialog(
    title: String,
    confirmLabel: String,
    contacts: List<ContactEntry>,
    countries: List<CountryConfig>,
    onConfirm: (name: String, fullPhone: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedCountry by remember { mutableStateOf(countries.firstOrNull { it.dialCode == "+968" } ?: countries.first()) }
    var phone by remember { mutableStateOf("") }
    var showCountries by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (contacts.isNotEmpty()) {
                    Text("Quick Pick from Contacts", style = MaterialTheme.typography.labelMedium)
                    LazyColumn(modifier = Modifier.height(120.dp)) {
                        items(contacts, key = { it.id }) { contact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onConfirm(contact.name, "${contact.countryCode} ${contact.phoneNumber}")
                                    }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(contact.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${contact.countryCode} ${contact.phoneNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Recipient Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = { showCountries = true }) {
                        Text("${selectedCountry.flagEmoji} ${selectedCountry.dialCode}")
                    }
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.filter { c -> c.isDigit() }.take(15) },
                        label = { Text("Mobile") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val full = "${selectedCountry.dialCode} $phone"
                    onConfirm(name.ifBlank { full }, full)
                },
                enabled = phone.length >= 3
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showCountries) {
        CountryPickerDialog(
            countries = countries,
            selectedCountry = selectedCountry,
            onSelect = {
                selectedCountry = it
                showCountries = false
            },
            onDismiss = { showCountries = false }
        )
    }
}

@Composable
private fun QuickDialDialog(
    contacts: List<ContactEntry>,
    countries: List<CountryConfig>,
    activeServer: VoiceServer,
    onCall: (name: String, fullPhone: String, type: CallType) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedCountry by remember { mutableStateOf(countries.firstOrNull { it.dialCode == "+968" } ?: countries.first()) }
    var phone by remember { mutableStateOf("") }
    var showCountries by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Free Call via ${activeServer.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (contacts.isNotEmpty()) {
                    Text("Contacts", style = MaterialTheme.typography.labelMedium)
                    LazyColumn(modifier = Modifier.height(120.dp)) {
                        items(contacts, key = { it.id }) { contact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(contact.name, style = MaterialTheme.typography.bodyMedium)
                                    Text("${contact.countryCode} ${contact.phoneNumber}", style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { onCall(contact.name, "${contact.countryCode} ${contact.phoneNumber}", CallType.VOICE) }) {
                                    Icon(Icons.Filled.Call, contentDescription = "Voice call", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onCall(contact.name, "${contact.countryCode} ${contact.phoneNumber}", CallType.VIDEO) }) {
                                    Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = { showCountries = true }) {
                        Text("${selectedCountry.flagEmoji} ${selectedCountry.dialCode}")
                    }
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.filter { c -> c.isDigit() }.take(15) },
                        label = { Text("Mobile") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val full = "${selectedCountry.dialCode} $phone"
                        onCall(name.ifBlank { full }, full, CallType.VOICE)
                    },
                    enabled = phone.length >= 3
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Voice")
                }
                Button(
                    onClick = {
                        val full = "${selectedCountry.dialCode} $phone"
                        onCall(name.ifBlank { full }, full, CallType.VIDEO)
                    },
                    enabled = phone.length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Video")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )

    if (showCountries) {
        CountryPickerDialog(
            countries = countries,
            selectedCountry = selectedCountry,
            onSelect = {
                selectedCountry = it
                showCountries = false
            },
            onDismiss = { showCountries = false }
        )
    }
}

@Composable
private fun EditProfileDialog(
    currentName: String,
    currentAbout: String,
    onSave: (name: String, about: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var about by remember { mutableStateOf(currentAbout) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = about,
                    onValueChange = { about = it },
                    label = { Text("About") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, about) }, enabled = name.isNotBlank()) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
