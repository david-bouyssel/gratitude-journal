package io.github.davidbouyssel.gratitude.ui.settings

import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.davidbouyssel.gratitude.AppServices
import io.github.davidbouyssel.gratitude.R
import io.github.davidbouyssel.gratitude.domain.LabelKind
import io.github.davidbouyssel.gratitude.settings.AppLanguage
import io.github.davidbouyssel.gratitude.settings.Settings
import io.github.davidbouyssel.gratitude.settings.ThemeChoice
import kotlinx.coroutines.launch

@Composable
fun SettingsRoute(
    services: AppServices,
    onOpenLabels: (LabelKind) -> Unit,
    onOpenExport: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenReset: () -> Unit,
) {
    val settings by services.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current
    settings?.let { current ->
        SettingsScreen(
            settings = current,
            language = AppLanguage.current(),
            onLanguageChange = AppLanguage::choose,
            canLock = services.authenticator.isAvailable(),
            onLockChange = { enabled ->
                // Turning the lock off also takes proof, or it would protect nothing.
                if (activity != null) {
                    services.authenticator.authenticate(activity) {
                        services.lock.unlock()
                        scope.launch { services.settings.update { it.copy(lockEnabled = enabled) } }
                    }
                }
            },
            onChange = { transform ->
                scope.launch {
                    services.settings.update(transform)
                    services.reminders.reschedule()
                }
            },
            onOpenLabels = onOpenLabels,
            onOpenExport = onOpenExport,
            onOpenImport = onOpenImport,
            onOpenReset = onOpenReset,
        )
    }
}

@get:StringRes
private val ThemeChoice.label: Int
    get() = when (this) {
        ThemeChoice.SYSTEM -> R.string.theme_system
        ThemeChoice.LIGHT -> R.string.theme_light
        ThemeChoice.DARK -> R.string.theme_dark
    }

@Composable
fun SettingsScreen(
    settings: Settings,
    language: AppLanguage? = null,
    onLanguageChange: (AppLanguage?) -> Unit = {},
    canLock: Boolean = true,
    onLockChange: (Boolean) -> Unit = {},
    onChange: ((Settings) -> Settings) -> Unit = {},
    onOpenLabels: (LabelKind) -> Unit = {},
    onOpenExport: () -> Unit = {},
    onOpenImport: () -> Unit = {},
    onOpenReset: () -> Unit = {},
) {
    var choosingTheme by rememberSaveable { mutableStateOf(false) }
    var choosingLanguage by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                stringResource(R.string.tab_settings),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            ReminderSection(settings, onChange)
            SettingsSection(stringResource(R.string.settings_lists)) {
                SettingsRow(
                    stringResource(R.string.settings_recipients),
                    stringResource(R.string.settings_recipients_summary),
                ) { onOpenLabels(LabelKind.RECIPIENT) }
                SettingsRow(
                    stringResource(R.string.settings_categories),
                    stringResource(R.string.settings_categories_summary),
                ) { onOpenLabels(LabelKind.CATEGORY) }
            }
            SettingsSection(stringResource(R.string.settings_appearance)) {
                SettingsRow(stringResource(R.string.settings_theme), stringResource(settings.theme.label)) {
                    choosingTheme = true
                }
                SettingsRow(
                    stringResource(R.string.settings_language),
                    stringResource(language?.ownName ?: R.string.theme_system),
                ) { choosingLanguage = true }
            }
            SettingsSection(stringResource(R.string.settings_privacy)) {
                SettingsSwitch(
                    title = stringResource(R.string.settings_lock),
                    summary = stringResource(
                        if (canLock) R.string.settings_lock_summary else R.string.settings_lock_unavailable,
                    ),
                    checked = settings.lockEnabled,
                    enabled = canLock,
                    onChange = onLockChange,
                )
            }
            SettingsSection(stringResource(R.string.settings_data)) {
                SettingsRow(
                    stringResource(R.string.settings_export),
                    stringResource(R.string.settings_export_summary),
                    onClick = onOpenExport,
                )
                SettingsRow(
                    stringResource(R.string.settings_import),
                    stringResource(R.string.settings_import_summary),
                    onClick = onOpenImport,
                )
                SettingsRow(
                    stringResource(R.string.settings_reset),
                    stringResource(R.string.settings_reset_summary),
                    onClick = onOpenReset,
                )
            }
        }
    }

    if (choosingTheme) {
        ChoiceDialog(
            title = stringResource(R.string.settings_theme),
            choices = ThemeChoice.entries.map { it to stringResource(it.label) },
            selected = settings.theme,
            onSelect = { theme -> onChange { it.copy(theme = theme) } },
            onDismiss = { choosingTheme = false },
        )
    }
    if (choosingLanguage) {
        ChoiceDialog(
            title = stringResource(R.string.settings_language),
            choices = listOf(null to stringResource(R.string.theme_system)) +
                AppLanguage.entries.map { it to stringResource(it.ownName) },
            selected = language,
            onSelect = onLanguageChange,
            onDismiss = { choosingLanguage = false },
        )
    }
}
