package com.geniusbuild.kadeyamu.ui.profile

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geniusbuild.kadeyamu.data.model.UserProfile
import com.geniusbuild.kadeyamu.ui.list.ListViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: ProfileViewModel,
    listViewModel: ListViewModel,
    onLogout: () -> Unit,
    onShowSnackbar: (String, String, () -> Unit) -> Unit
) {
    val userProfile by viewModel.userProfile.collectAsState()
    val passwordChangeState by viewModel.passwordChangeState.collectAsState()
    var name by remember(userProfile) { mutableStateOf(userProfile?.name ?: "") }
    var newStore by remember { mutableStateOf("") }
    var showPasswordDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(passwordChangeState) {
        if (passwordChangeState is PasswordChangeState.Success) {
            showPasswordDialog = false
            onShowSnackbar("Password updated successfully", "OK") {}
            viewModel.resetPasswordChangeState()
        }
    }

    // OS-level notification permission can be revoked outside the app (system settings),
    // so the stored preference alone can't be trusted — recheck on every resume.
    var notificationsPermitted by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsPermitted = NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(userProfile?.notificationsEnabled, notificationsPermitted) {
        if (userProfile?.notificationsEnabled == true && !notificationsPermitted) {
            val timeSlot = userProfile?.preferredTimeSlot ?: "Morning"
            viewModel.updateNotificationSettings(false, timeSlot)
            listViewModel.applyReminderSettings(context, false, timeSlot)
            onShowSnackbar("Reminders were turned off because notification permission was revoked", "Settings") {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                )
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            if (isGranted) {
                val timeSlot = userProfile?.preferredTimeSlot ?: "Morning"
                viewModel.updateNotificationSettings(true, timeSlot)
                listViewModel.applyReminderSettings(context, true, timeSlot)
            } else {
                val activity = context as? Activity
                val canAskAgain = activity != null &&
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
                if (canAskAgain) {
                    onShowSnackbar("Notification permission is needed to send reminders", "OK") {}
                } else {
                    onShowSnackbar("Notifications are blocked. Enable them in system settings.", "Settings") {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                        )
                    }
                }
            }
        }
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentPadding = PaddingValues(top = 48.dp, bottom = 120.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Settings", 
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.02).sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            "Manage your account and app behavior", 
                            style = MaterialTheme.typography.bodyLarge, 
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                    
                    IconButton(
                        onClick = onLogout,
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Logout",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // User Header
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        modifier = Modifier.size(96.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = name,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = userProfile?.email ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Notifications Section
            item {
                ProfileSection(title = "Reminders") {
                    SettingsItem(
                        icon = Icons.Default.Notifications,
                        title = "Allow Reminders",
                        content = {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Notify me about shopping lists",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Switch(
                                    checked = userProfile?.notificationsEnabled ?: false,
                                    onCheckedChange = { enabled ->
                                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            val timeSlot = userProfile?.preferredTimeSlot ?: "Morning"
                                            viewModel.updateNotificationSettings(enabled, timeSlot)
                                            listViewModel.applyReminderSettings(context, enabled, timeSlot)
                                        }
                                    }
                                )
                            }
                        }
                    )
                    
                    if (userProfile?.notificationsEnabled == true) {
                        Spacer(modifier = Modifier.height(16.dp))
                        SettingsItem(
                            icon = Icons.Default.SettingsSuggest,
                            title = "Preferred Time",
                            content = {
                                val timeSlots = listOf("Morning", "Afternoon", "Evening", "Night")
                                val currentTime = userProfile?.preferredTimeSlot ?: "Morning"
                                
                                SingleChoiceSegmentedButtonRow(
                                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                                ) {
                                    timeSlots.forEachIndexed { index, label ->
                                        SegmentedButton(
                                            shape = SegmentedButtonDefaults.itemShape(index = index, count = timeSlots.size),
                                            onClick = {
                                                viewModel.updateNotificationSettings(true, label)
                                                listViewModel.applyReminderSettings(context, true, label)
                                            },
                                            selected = currentTime == label
                                        ) {
                                            Text(label, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }

            // Appearance Section
            item {
                ProfileSection(title = "Appearance") {
                    SettingsItem(
                        icon = Icons.Default.SettingsSuggest,
                        title = "Theme Mode",
                        content = {
                            val options = listOf("system", "light", "dark")
                            val currentTheme = userProfile?.themePreference ?: "system"
                            
                            SingleChoiceSegmentedButtonRow(
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                            ) {
                                options.forEachIndexed { index, label ->
                                    SegmentedButton(
                                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                                        onClick = { viewModel.updateTheme(label) },
                                        selected = currentTheme == label,
                                        icon = {
                                            SegmentedButtonDefaults.Icon(active = currentTheme == label) {
                                                Icon(
                                                    imageVector = when (label) {
                                                        "light" -> Icons.Default.LightMode
                                                        "dark" -> Icons.Default.DarkMode
                                                        else -> Icons.Default.SettingsSuggest
                                                    },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    ) {
                                        Text(label.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    )
                }
            }

            item {
                ProfileSection(title = "General Settings") {
                    SettingsItem(
                        icon = Icons.Default.Person,
                        title = "Display Name",
                        content = {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                shape = RoundedCornerShape(12.dp),
                                trailingIcon = {
                                    if (name != userProfile?.name) {
                                        IconButton(onClick = { viewModel.updateName(name) }) {
                                            Icon(Icons.Default.Check, contentDescription = "Save", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                )
                            )
                        }
                    )
                }
            }

            item {
                ProfileSection(title = "Security") {
                    SettingsItem(
                        icon = Icons.Default.Lock,
                        title = "Password",
                        content = {
                            Text(
                                "Change your account password",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                            )
                            OutlinedButton(
                                onClick = { showPasswordDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Reset Password")
                            }
                        }
                    )
                }
            }

            item {
                ProfileSection(title = "Shopping Preferences") {
                    SettingsItem(
                        icon = Icons.Default.Store,
                        title = "Favorite Stores",
                        content = {
                            Column(modifier = Modifier.padding(top = 8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextField(
                                        value = newStore,
                                        onValueChange = { newStore = it },
                                        placeholder = { Text("Enter store name...") },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = TextFieldDefaults.colors(
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent
                                        )
                                    )
                                    IconButton(
                                        onClick = {
                                            if (newStore.isNotBlank()) {
                                                viewModel.addFavoriteStore(newStore)
                                                newStore = ""
                                            }
                                        },
                                        colors = IconButtonDefaults.iconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Add")
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(12.dp))
                                
                                userProfile?.favoriteStores?.forEach { store ->
                                    FavoriteStoreChip(
                                        name = store,
                                        onDelete = { viewModel.removeFavoriteStore(store) }
                                    )
                                }
                            }
                        }
                    )
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Copyright 2026 Kade Yamu",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Text(
                        "v1.0 · Genius Build",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }

        if (showPasswordDialog) {
            ChangePasswordDialog(
                passwordChangeState = passwordChangeState,
                onDismiss = {
                    showPasswordDialog = false
                    viewModel.resetPasswordChangeState()
                },
                onSave = { newPassword -> viewModel.changePassword(newPassword) }
            )
        }
    }
}

@Composable
fun ChangePasswordDialog(
    passwordChangeState: PasswordChangeState,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Reset Password",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column {
                val errorMessage = validationError ?: (passwordChangeState as? PasswordChangeState.Error)?.message
                if (errorMessage != null) {
                    Text(
                        errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("New Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = passwordChangeState !is PasswordChangeState.Loading,
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Confirm Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = passwordChangeState !is PasswordChangeState.Loading,
                    singleLine = true
                )
            }
        },
        confirmButton = {
            if (passwordChangeState is PasswordChangeState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            } else {
                Button(
                    onClick = {
                        validationError = when {
                            newPassword.length < 6 -> "Password must be at least 6 characters"
                            newPassword != confirmPassword -> "Passwords do not match"
                            else -> null
                        }
                        if (validationError == null) {
                            onSave(newPassword)
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = passwordChangeState !is PasswordChangeState.Loading) {
                Text("Cancel")
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
fun SettingsItem(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(text = title, style = MaterialTheme.typography.labelLarge)
        }
        content()
    }
}

@Composable
fun FavoriteStoreChip(
    name: String,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.padding(vertical = 4.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.3f),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    Icons.Default.Store,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = name, 
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                )
            }
            
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(36.dp)
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f), CircleShape)
            ) {
                Icon(
                    Icons.Default.Delete, 
                    contentDescription = "Remove", 
                    modifier = Modifier.size(18.dp), 
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun ProfileSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.4f),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                content()
            }
        }
    }
}
