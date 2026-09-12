package com.geniusbuild.kadeyamu.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.SwipeLeft
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.geniusbuild.kadeyamu.R
import com.geniusbuild.kadeyamu.ui.components.AppLogo
import com.geniusbuild.kadeyamu.ui.profile.ProfileViewModel
import com.geniusbuild.kadeyamu.ui.profile.ReminderTimePickerDialog
import com.geniusbuild.kadeyamu.utils.ThemePreferences

private const val STEP_COUNT = 3

@Composable
fun OnboardingScreen(
    profileViewModel: ProfileViewModel,
    onFinished: () -> Unit
) {
    // rememberSaveable so the current step survives activity recreation (rotation etc.).
    var step by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            // safeDrawing rather than the two bar paddings: it also clears a landscape
            // display cutout, which the edge-to-edge window draws into.
            .safeDrawingPadding()
            .padding(horizontal = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(32.dp))
            AppLogo(imageModifier = Modifier.size(72.dp), showText = false)
            Spacer(modifier = Modifier.height(24.dp))

            AnimatedContent(targetState = step, label = "onboardingStep") { currentStep ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    when (currentStep) {
                        0 -> FeaturesStep()
                        1 -> AppearanceStep()
                        else -> NotificationsStep(profileViewModel)
                    }
                }
            }
        }

        StepIndicator(step = step)
        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (step > 0) {
                OutlinedButton(
                    onClick = { step-- },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(stringResource(R.string.onboarding_back))
                }
            }
            Button(
                onClick = {
                    if (step < STEP_COUNT - 1) {
                        step++
                    } else {
                        profileViewModel.completeOnboarding()
                        onFinished()
                    }
                },
                modifier = Modifier
                    .weight(2f)
                    .height(56.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text(
                    stringResource(
                        if (step < STEP_COUNT - 1) R.string.onboarding_next else R.string.onboarding_finish
                    ),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun StepIndicator(step: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(STEP_COUNT) { index ->
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(width = if (index == step) 24.dp else 8.dp, height = 8.dp)
                    .background(
                        color = if (index == step) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun StepHeader(title: String, subtitle: String) {
    Text(
        title,
        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(24.dp))
}

@Composable
private fun SelectableCard(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
private fun FeaturesStep() {
    StepHeader(
        title = stringResource(R.string.onboarding_features_title),
        subtitle = stringResource(R.string.onboarding_features_subtitle)
    )
    val features = listOf(
        Icons.AutoMirrored.Filled.PlaylistAddCheck to stringResource(R.string.onboarding_feature_create),
        Icons.Default.TouchApp to stringResource(R.string.onboarding_feature_check),
        Icons.Default.Edit to stringResource(R.string.onboarding_feature_edit),
        Icons.Default.SwipeLeft to stringResource(R.string.onboarding_feature_delete),
        Icons.Default.Favorite to stringResource(R.string.onboarding_feature_favourites)
    )
    features.forEach { (icon, text) -> FeatureRow(icon = icon, text = text) }
}

@Composable
private fun FeatureRow(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.size(44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun AppearanceStep() {
    StepHeader(
        title = stringResource(R.string.onboarding_appearance_title),
        subtitle = stringResource(R.string.onboarding_appearance_subtitle)
    )
    val options = listOf(
        Triple("system", stringResource(R.string.theme_system), Icons.Default.SettingsSuggest),
        Triple("light", stringResource(R.string.theme_light), Icons.Default.LightMode),
        Triple("dark", stringResource(R.string.theme_dark), Icons.Default.DarkMode)
    )
    val currentTheme by ThemePreferences.themeMode.collectAsState()
    options.forEach { (key, label, icon) ->
        SelectableCard(
            selected = currentTheme == key,
            onClick = { ThemePreferences.setThemeMode(key) }
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (currentTheme == key) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (currentTheme == key) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun NotificationsStep(profileViewModel: ProfileViewModel) {
    StepHeader(
        title = stringResource(R.string.onboarding_notifications_title),
        subtitle = stringResource(R.string.onboarding_notifications_subtitle)
    )
    val userProfile by profileViewModel.userProfile.collectAsState()
    val notificationsEnabled = userProfile?.notificationsEnabled ?: false

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            if (isGranted) profileViewModel.updateNotificationsEnabled(true)
        }
    )

    SelectableCard(
        selected = notificationsEnabled,
        onClick = {
            if (!notificationsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                profileViewModel.updateNotificationsEnabled(!notificationsEnabled)
            }
        }
    ) {
        Icon(
            Icons.Default.Notifications,
            contentDescription = null,
            tint = if (notificationsEnabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            stringResource(R.string.settings_allow_reminders_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = notificationsEnabled,
            onCheckedChange = null
        )
    }

    if (notificationsEnabled) {
        Spacer(modifier = Modifier.height(16.dp))
        // Stored/compared keys stay the fixed English values (same convention as Settings
        // and NotificationScheduler); only the on-screen labels are localized.
        var editingSlot by rememberSaveable { mutableStateOf<String?>(null) }
        val slotTimes = listOf(
            "Morning" to (userProfile?.morningReminderTime ?: "08:00"),
            "Afternoon" to (userProfile?.afternoonReminderTime ?: "13:00"),
            "Evening" to (userProfile?.eveningReminderTime ?: "16:00"),
            "Night" to (userProfile?.nightReminderTime ?: "18:00")
        )
        slotTimes.forEach { (slot, time) ->
            Surface(
                onClick = { editingSlot = slot },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        when (slot) {
                            "Afternoon" -> stringResource(R.string.time_slot_afternoon)
                            "Evening" -> stringResource(R.string.time_slot_evening)
                            "Night" -> stringResource(R.string.time_slot_night)
                            else -> stringResource(R.string.time_slot_morning)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        time,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        val slotBeingEdited = editingSlot
        if (slotBeingEdited != null) {
            val currentTime = slotTimes.first { it.first == slotBeingEdited }.second
            ReminderTimePickerDialog(
                initialTime = currentTime,
                onDismiss = { editingSlot = null },
                onConfirm = { newTime ->
                    profileViewModel.updateReminderTime(slotBeingEdited, newTime)
                    editingSlot = null
                }
            )
        }
    }
}
