package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CountryConfig
import com.example.data.model.UserProfile
import com.example.data.model.VoiceServer
import com.example.ui.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    isAdmin: Boolean,
    usersState: UiState<List<UserProfile>>,
    countriesState: UiState<List<CountryConfig>>,
    serversState: UiState<List<VoiceServer>>,
    onToggleUserBlocked: (UserProfile) -> Unit,
    onAddCountry: (name: String, dialCode: String, flag: String) -> Unit,
    onToggleCountryEnabled: (CountryConfig) -> Unit,
    onDeleteCountry: (String) -> Unit,
    onAddServer: (name: String, region: String, host: String, port: Long, freeServer: Boolean, latencyMs: Long) -> Unit,
    onToggleServerActive: (VoiceServer) -> Unit,
    onDeleteServer: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddCountryDialog by remember { mutableStateOf(false) }
    var showAddServerDialog by remember { mutableStateOf(false) }

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val countries = (countriesState as? UiState.Success)?.data.orEmpty()
    val servers = (serversState as? UiState.Success)?.data.orEmpty()

    val totalUsers = users.size
    val activeUsers = users.count { it.active && !it.blocked }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text(stringResource(R.string.admin_panel_title)) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            // Summary KPI Cards: Total Users & Active Users
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AdminStatCard(
                    label = "Total Users",
                    value = if (isAdmin) totalUsers.toString() else "--",
                    icon = Icons.Filled.Group,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f)
                )
                AdminStatCard(
                    label = "Active Users",
                    value = if (isAdmin) activeUsers.toString() else "--",
                    icon = Icons.Filled.CheckCircle,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!isAdmin) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Admin mutations (Block/Unblock, Countries, Servers) require the verified admin account (tv0664788@gmail.com).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Users") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Countries") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Servers") }
                )
            }

            when (selectedTab) {
                0 -> {
                    // Block / Unblock User Management
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (users.isEmpty()) {
                            item {
                                Text(
                                    text = if (isAdmin) "No registered users yet." else "Sign in with the admin account to view and manage users.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(users, key = { it.userId.ifBlank { it.id } }) { user ->
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AvatarInitials(name = user.displayName, sizeDp = 42)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${user.countryCode} ${user.phoneNumber.ifBlank { "Unverified" }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = if (user.blocked) "BLOCKED" else if (user.active) "ACTIVE" else "INACTIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (user.blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Button(
                                            onClick = { onToggleUserBlocked(user) },
                                            enabled = isAdmin,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (user.blocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                            ),
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (user.blocked) "Unblock" else "Block")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    // Country Management
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Button(
                                onClick = { showAddCountryDialog = true },
                                enabled = isAdmin,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_add_country_btn")
                            ) {
                                Icon(Icons.Filled.Public, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add Country")
                            }
                        }
                        items(countries, key = { it.id.ifBlank { it.dialCode } }) { country ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(country.flagEmoji, fontSize = 24.sp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(country.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            country.dialCode,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Switch(
                                        checked = country.enabled,
                                        enabled = isAdmin,
                                        onCheckedChange = { onToggleCountryEnabled(country) }
                                    )
                                    IconButton(
                                        onClick = { onDeleteCountry(country.id) },
                                        enabled = isAdmin
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    // Server Management (Free Servers + Standard Servers)
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Button(
                                onClick = { showAddServerDialog = true },
                                enabled = isAdmin,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_add_server_btn")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add Free Calling Server")
                            }
                        }
                        items(servers, key = { it.id.ifBlank { it.name } }) { server ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(server.name, style = MaterialTheme.typography.titleMedium)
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
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${server.region} • ${server.host}:${server.port} • ${server.latencyMs}ms",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = server.active,
                                        enabled = isAdmin,
                                        onCheckedChange = { onToggleServerActive(server) }
                                    )
                                    IconButton(
                                        onClick = { onDeleteServer(server.id) },
                                        enabled = isAdmin
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete server", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCountryDialog) {
        AddCountryAdminDialog(
            onAdd = { name, code, flag ->
                showAddCountryDialog = false
                onAddCountry(name, code, flag)
            },
            onDismiss = { showAddCountryDialog = false }
        )
    }

    if (showAddServerDialog) {
        AddFreeServerAdminDialog(
            onAdd = { name, region, host, port, free, latency ->
                showAddServerDialog = false
                onAddServer(name, region, host, port, free, latency)
            },
            onDismiss = { showAddServerDialog = false }
        )
    }
}

@Composable
private fun AdminStatCard(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(text = label, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun AddCountryAdminDialog(
    onAdd: (name: String, dialCode: String, flag: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var dialCode by remember { mutableStateOf("+") }
    var flag by remember { mutableStateOf("\uD83C\uDF10") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Country") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Country Name") }, singleLine = true)
                OutlinedTextField(value = dialCode, onValueChange = { dialCode = it }, label = { Text("Dial Code (e.g. +968)") }, singleLine = true)
                OutlinedTextField(value = flag, onValueChange = { flag = it }, label = { Text("Flag Emoji") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, dialCode, flag) },
                enabled = name.isNotBlank() && dialCode.length >= 2
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddFreeServerAdminDialog(
    onAdd: (name: String, region: String, host: String, port: Long, freeServer: Boolean, latencyMs: Long) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("Oman / Gulf") }
    var host by remember { mutableStateOf("free-node.efecall.net") }
    var port by remember { mutableStateOf("5060") }
    var latency by remember { mutableStateOf("20") }
    var isFree by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Calling Server") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Server Name") }, placeholder = { Text("Salalah Free Relay") }, singleLine = true)
                OutlinedTextField(value = region, onValueChange = { region = it }, label = { Text("Region") }, singleLine = true)
                OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it.filter { c -> c.isDigit() } },
                        label = { Text("Port") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = latency,
                        onValueChange = { latency = it.filter { c -> c.isDigit() } },
                        label = { Text("Ping (ms)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Free Calling Server", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = isFree, onCheckedChange = { isFree = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(
                        name,
                        region,
                        host,
                        port.toLongOrNull() ?: 5060L,
                        isFree,
                        latency.toLongOrNull() ?: 20L
                    )
                },
                enabled = name.isNotBlank() && region.isNotBlank() && host.isNotBlank()
            ) {
                Text("Save Server")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
