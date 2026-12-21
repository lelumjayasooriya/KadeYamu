package com.geniusbuild.kadeyamu.ui.profile

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geniusbuild.kadeyamu.BuildConfig
import com.geniusbuild.kadeyamu.R
import com.geniusbuild.kadeyamu.notifications.NotificationScheduler
import com.geniusbuild.kadeyamu.ui.components.BrandedHeaderImage
import com.geniusbuild.kadeyamu.ui.components.scaffoldContentWindowInsets
import com.geniusbuild.kadeyamu.ui.list.ListViewModel
import com.geniusbuild.kadeyamu.utils.ThemePreferences
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// POST_NOTIFICATIONS is only ever requested/checked behind a TIRAMISU SDK_INT gate further
// down, but that guard lives in a sibling lambda scope lint's flow analysis doesn't follow,
// so the "requires API 33" warning on those references is a false positive here.
@SuppressLint("NewApi")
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
    val deleteAccountState by viewModel.deleteAccountState.collectAsState()
    val hasPasswordProvider by viewModel.hasPasswordProvider.collectAsState()
    var name by remember(userProfile) { mutableStateOf(userProfile?.name ?: "") }
    var newStore by remember { mutableStateOf("") }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Resolved here (composable context) so they can be used inside the plain
    // (non-@Composable) lambdas below — LaunchedEffect bodies and activity-result
    // callbacks can't call stringResource() directly.
    val okLabel = stringResource(R.string.action_ok)
    val settingsLabel = stringResource(R.string.action_settings)
    val passwordUpdatedSuccess = stringResource(R.string.password_updated_success)
    val remindersOffPermissionRevoked = stringResource(R.string.reminders_off_permission_revoked)
    val notificationPermissionNeeded = stringResource(R.string.notification_permission_needed)
    val notificationsBlocked = stringResource(R.string.notifications_blocked)
    val deleteAccountErrorFallback = stringResource(R.string.delete_account_error_fallback)
    val webClientId = stringResource(R.string.default_web_client_id)
    val reminderSettingsUpdateFailed = stringResource(R.string.error_reminder_settings_update_failed)

    LaunchedEffect(passwordChangeState) {
        if (passwordChangeState is PasswordChangeState.Success) {
            showPasswordDialog = false
            onShowSnackbar(passwordUpdatedSuccess, okLabel) {}
            viewModel.resetPasswordChangeState()
        }
    }

    LaunchedEffect(deleteAccountState) {
        if (deleteAccountState is DeleteAccountState.Success) {
            // The auth listener emits null and the nav layer routes back to Get Started;
            // all that's left locally is dropping the now-orphaned reminder queue.
            NotificationScheduler.cancelAll(context)
            showDeleteAccountDialog = false
            viewModel.resetDeleteAccountState()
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
            viewModel.updateNotificationsEnabled(false)
            listViewModel.applyReminderSettings(context, false)
            onShowSnackbar(remindersOffPermissionRevoked, settingsLabel) {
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
                viewModel.updateNotificationsEnabled(true)
                listViewModel.applyReminderSettings(context, true)
            } else {
                val activity = context as? Activity
                val canAskAgain = activity != null &&
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
                if (canAskAgain) {
                    onShowSnackbar(notificationPermissionNeeded, okLabel) {}
                } else {
                    onShowSnackbar(notificationsBlocked, settingsLabel) {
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
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = scaffoldContentWindowInsets
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentPadding = PaddingValues(top = 24.dp, bottom = 120.dp)
        ) {
            // Header
            item {
                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                    BrandedHeaderImage()
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.settings_title),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 28.sp
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                stringResource(R.string.settings_subtitle),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }

                        IconButton(
                            onClick = onLogout,
                            modifier = Modifier
                                .size(40.dp)
                                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.1f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.action_logout),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // User Header
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        modifier = Modifier.size(80.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(40.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black)
                    )
                    Text(
                        text = userProfile?.email ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }

            // Notifications Section
            item {
                ProfileSection(title = stringResource(R.string.section_reminders)) {
                    SettingsItem(
                        icon = Icons.Default.Notifications,
                        title = stringResource(R.string.settings_allow_reminders_title),
                        content = {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    stringResource(R.string.settings_allow_reminders_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Switch(
                                    checked = userProfile?.notificationsEnabled ?: false,
                                    onCheckedChange = { enabled ->
                                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            viewModel.updateNotificationsEnabled(enabled) { result ->
                                                if (result.isSuccess) {
                                                    listViewModel.applyReminderSettings(context, enabled)
                                                } else {
                                                    onShowSnackbar(reminderSettingsUpdateFailed, okLabel) {}
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    )
                    
                    if (userProfile?.notificationsEnabled == true) {
                        Spacer(modifier = Modifier.height(16.dp))
                        SettingsItem(
                            icon = Icons.Default.Schedule,
                            title = stringResource(R.string.settings_reminder_times_title),
                            content = {
                                // Stored/compared key stays the fixed English value (also used by
                                // NotificationScheduler and each list's reminderTimeSlot); only the
                                // on-screen label is localized.
                                var editingSlot by remember { mutableStateOf<String?>(null) }
                                val slotTimes = listOf(
                                    "Morning" to (userProfile?.morningReminderTime ?: "08:00"),
                                    "Afternoon" to (userProfile?.afternoonReminderTime ?: "13:00"),
                                    "Evening" to (userProfile?.eveningReminderTime ?: "16:00"),
                                    "Night" to (userProfile?.nightReminderTime ?: "18:00")
                                )

                                Column(modifier = Modifier.padding(top = 8.dp)) {
                                    slotTimes.forEachIndexed { index, (slot, time) ->
                                        if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                                        ReminderTimeRow(
                                            label = when (slot) {
                                                "Afternoon" -> stringResource(R.string.time_slot_afternoon)
                                                "Evening" -> stringResource(R.string.time_slot_evening)
                                                "Night" -> stringResource(R.string.time_slot_night)
                                                else -> stringResource(R.string.time_slot_morning)
                                            },
                                            time = time,
                                            onClick = { editingSlot = slot }
                                        )
                                    }
                                }

                                val slotBeingEdited = editingSlot
                                if (slotBeingEdited != null) {
                                    val currentTime = slotTimes.first { it.first == slotBeingEdited }.second
                                    ReminderTimePickerDialog(
                                        initialTime = currentTime,
                                        onDismiss = { editingSlot = null },
                                        onConfirm = { newTime ->
                                            viewModel.updateReminderTime(slotBeingEdited, newTime) { result ->
                                                if (result.isSuccess) {
                                                    listViewModel.applyReminderSettings(context, true)
                                                } else {
                                                    onShowSnackbar(reminderSettingsUpdateFailed, okLabel) {}
                                                }
                                            }
                                            editingSlot = null
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
            }

            // Order follows the requested settings layout: reminders, favorite stores,
            // display name, change password, language — with appearance kept at the end.

            item {
                ProfileSection(title = stringResource(R.string.section_shopping_preferences)) {
                    SettingsItem(
                        icon = Icons.Default.Store,
                        title = stringResource(R.string.settings_favorite_stores_title),
                        content = {
                            Column(modifier = Modifier.padding(top = 8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextField(
                                        value = newStore,
                                        onValueChange = { newStore = it },
                                        placeholder = { Text(stringResource(R.string.placeholder_store_name)) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = TextFieldDefaults.colors(
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent
                                        ),
                                        singleLine = true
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
                                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_add))
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                userProfile?.favoriteStores?.forEach { store ->
                                    // Keyed by store name (unique — addFavoriteStore rejects
                                    // duplicates) so each chip's swipe-to-dismiss state stays
                                    // tied to its own store instead of being reused by
                                    // position when a store is removed from the middle.
                                    key(store) {
                                        FavoriteStoreChip(
                                            name = store,
                                            onDelete = { viewModel.removeFavoriteStore(store) }
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }

            item {
                ProfileSection(title = stringResource(R.string.section_general)) {
                    SettingsItem(
                        icon = Icons.Default.Person,
                        title = stringResource(R.string.settings_display_name_title),
                        content = {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true,
                                trailingIcon = {
                                    if (name != userProfile?.name) {
                                        IconButton(onClick = { viewModel.updateName(name) }) {
                                            Icon(Icons.Default.Check, contentDescription = stringResource(R.string.action_save), tint = MaterialTheme.colorScheme.primary)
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

            if (hasPasswordProvider) {
                item {
                    ProfileSection(title = stringResource(R.string.section_security)) {
                        SettingsItem(
                            icon = Icons.Default.Lock,
                            title = stringResource(R.string.settings_password_title),
                            content = {
                                Text(
                                    stringResource(R.string.settings_password_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                                )
                                OutlinedButton(
                                    onClick = { showPasswordDialog = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(stringResource(R.string.action_reset_password))
                                }
                            }
                        )
                    }
                }
            }

            // Appearance Section
            item {
                ProfileSection(title = stringResource(R.string.section_appearance)) {
                    SettingsItem(
                        icon = Icons.Default.SettingsSuggest,
                        title = stringResource(R.string.settings_theme_title),
                        content = {
                            val options = listOf(
                                "system" to stringResource(R.string.theme_system),
                                "light" to stringResource(R.string.theme_light),
                                "dark" to stringResource(R.string.theme_dark)
                            )
                            val currentTheme by ThemePreferences.themeMode.collectAsState()

                            SingleChoiceSegmentedButtonRow(
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                            ) {
                                options.forEachIndexed { index, (key, label) ->
                                    SegmentedButton(
                                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                                        onClick = { ThemePreferences.setThemeMode(key) },
                                        selected = currentTheme == key,
                                        icon = {
                                            SegmentedButtonDefaults.Icon(active = currentTheme == key) {
                                                Icon(
                                                    imageVector = when (key) {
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
                                        Text(label, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    )
                }
            }

            // Language Section
            item {
                ProfileSection(title = stringResource(R.string.section_language)) {
                    SettingsItem(
                        icon = Icons.Default.Language,
                        title = stringResource(R.string.section_language),
                        content = {
                            val languages = listOf(
                                "en" to stringResource(R.string.language_english),
                                "si" to stringResource(R.string.language_sinhala)
                            )
                            val currentTag = AppCompatDelegate.getApplicationLocales().get(0)?.language ?: "en"

                            SingleChoiceSegmentedButtonRow(
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                            ) {
                                languages.forEachIndexed { index, (tag, label) ->
                                    SegmentedButton(
                                        shape = SegmentedButtonDefaults.itemShape(index = index, count = languages.size),
                                        onClick = {
                                            AppCompatDelegate.setApplicationLocales(
                                                LocaleListCompat.forLanguageTags(tag)
                                            )
                                        },
                                        selected = currentTag == tag
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    )
                }
            }

            // Danger Zone
            item {
                ProfileSection(title = stringResource(R.string.section_danger_zone)) {
                    SettingsItem(
                        icon = Icons.Default.Warning,
                        title = stringResource(R.string.settings_delete_account_title),
                        content = {
                            Text(
                                stringResource(R.string.settings_delete_account_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                            )
                            OutlinedButton(
                                onClick = { showDeleteAccountDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                                    brush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.error)
                                )
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.action_delete_account))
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
                        stringResource(
                            R.string.footer_copyright,
                            Calendar.getInstance().get(Calendar.YEAR)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Text(
                        stringResource(R.string.footer_version, BuildConfig.VERSION_NAME),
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

        if (showDeleteAccountDialog) {
            DeleteAccountDialog(
                hasPasswordProvider = hasPasswordProvider,
                deleteAccountState = deleteAccountState,
                onDismiss = {
                    showDeleteAccountDialog = false
                    viewModel.resetDeleteAccountState()
                },
                onConfirmWithPassword = { password -> viewModel.deleteAccount(password, null) },
                onConfirmWithGoogle = {
                    // Google accounts re-authenticate with a fresh Credential Manager token
                    // (there's no password to prompt for).
                    scope.launch {
                        try {
                            val credentialManager = CredentialManager.create(context)
                            val googleIdOption = GetGoogleIdOption.Builder()
                                .setFilterByAuthorizedAccounts(true)
                                .setServerClientId(webClientId)
                                .build()
                            val request = GetCredentialRequest.Builder()
                                .addCredentialOption(googleIdOption)
                                .build()
                            val response = credentialManager.getCredential(context, request)
                            val credential = response.credential
                            if (credential is CustomCredential &&
                                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                            ) {
                                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                                viewModel.deleteAccount(null, idToken)
                            } else {
                                onShowSnackbar(deleteAccountErrorFallback, okLabel) {}
                            }
                        } catch (e: GetCredentialCancellationException) {
                            // User backed out of the Google prompt — keep the dialog open, no error.
                        } catch (e: NoCredentialException) {
                            // Must precede GetCredentialException, which it extends.
                            onShowSnackbar(deleteAccountErrorFallback, okLabel) {}
                        } catch (e: GetCredentialException) {
                            onShowSnackbar(deleteAccountErrorFallback, okLabel) {}
                        } catch (e: GoogleIdTokenParsingException) {
                            onShowSnackbar(deleteAccountErrorFallback, okLabel) {}
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun DeleteAccountDialog(
    hasPasswordProvider: Boolean,
    deleteAccountState: DeleteAccountState,
    onDismiss: () -> Unit,
    onConfirmWithPassword: (String) -> Unit,
    onConfirmWithGoogle: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    val isLoading = deleteAccountState is DeleteAccountState.Loading

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        icon = {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                stringResource(R.string.delete_account_confirm_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column {
                Text(
                    stringResource(R.string.delete_account_confirm_desc),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(16.dp))
                if (hasPasswordProvider) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(stringResource(R.string.delete_account_password_prompt)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                } else {
                    Text(
                        stringResource(R.string.delete_account_google_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (deleteAccountState is DeleteAccountState.Error) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        deleteAccountState.message
                            ?: stringResource(R.string.delete_account_error_fallback),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (hasPasswordProvider) onConfirmWithPassword(password)
                    else onConfirmWithGoogle()
                },
                enabled = !isLoading && (!hasPasswordProvider || password.isNotBlank()),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError
                    )
                } else {
                    Text(stringResource(R.string.action_delete_account))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) {
                Text(stringResource(R.string.action_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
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

    val passwordTooShort = stringResource(R.string.error_password_too_short)
    val passwordsMismatch = stringResource(R.string.error_passwords_mismatch)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.action_reset_password),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column {
                val errorMessage = validationError
                    ?: (passwordChangeState as? PasswordChangeState.Error)?.message
                    ?: if (passwordChangeState is PasswordChangeState.Error) stringResource(R.string.error_password_update_failed) else null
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
                    label = { Text(stringResource(R.string.label_new_password)) },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = passwordChangeState !is PasswordChangeState.Loading,
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text(stringResource(R.string.label_confirm_password)) },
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
                            newPassword.length < 6 -> passwordTooShort
                            newPassword != confirmPassword -> passwordsMismatch
                            else -> null
                        }
                        if (validationError == null) {
                            onSave(newPassword)
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = passwordChangeState !is PasswordChangeState.Loading) {
                Text(stringResource(R.string.action_cancel))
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
@OptIn(ExperimentalMaterial3Api::class)
fun FavoriteStoreChip(
    name: String,
    onDelete: () -> Unit
) {
    // enableDismissFromStartToEnd = false below already restricts the reachable anchors to
    // Settled/EndToStart, so no confirmValueChange veto is needed (that overload is deprecated).
    val dismissState = rememberSwipeToDismissBoxState(
        // A deliberately high threshold (60% of width) so an incidental horizontal
        // wobble during a vertical scroll can't accidentally cross it and trigger a deletion.
        positionalThreshold = { it * 0.6f }
    )

    // Defer the actual delete until the dismiss animation has settled, instead of
    // firing it mid-swipe from confirmValueChange, which stutters the settle animation.
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onDelete()
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = Modifier.padding(vertical = 4.dp),
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            val isDismissing = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
            val isSwiping = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            val backgroundColor by animateColorAsState(
                when {
                    isDismissing -> MaterialTheme.colorScheme.error
                    isSwiping -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                    else -> Color.Transparent
                },
                label = "delete_bg"
            )
            val iconScale by animateFloatAsState(
                if (isDismissing) 1.2f else 1f,
                label = "delete_icon"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(backgroundColor),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (isSwiping) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = if (isDismissing) Color.White else MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .graphicsLayer(scaleX = iconScale, scaleY = iconScale)
                    )
                }
            }
        }
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.3f),
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
        }
    }
}

@Composable
private fun ReminderTimeRow(label: String, time: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.3f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
            Text(
                formatTime12h(time),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

// Shared with the first-run onboarding flow (ui.onboarding), hence not private.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderTimePickerDialog(
    initialTime: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val parts = initialTime.split(":")
    val initHour = parts.getOrNull(0)?.toIntOrNull() ?: 8
    val initMinute = parts.getOrNull(1)?.toIntOrNull() ?: 0
    val state = rememberTimePickerState(initialHour = initHour, initialMinute = initMinute, is24Hour = false)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        title = {
            Text(
                stringResource(R.string.settings_reminder_times_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(state = state)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm("%02d:%02d".format(state.hour, state.minute)) },
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

private fun formatTime12h(time: String): String {
    val parts = time.split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull() ?: 8
    val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
    val calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
    }
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(calendar.time)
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
