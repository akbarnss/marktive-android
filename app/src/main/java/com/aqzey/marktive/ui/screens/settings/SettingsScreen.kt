package com.aqzey.marktive.ui.screens.settings

import android.app.Application
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aqzey.marktive.BuildConfig
import com.aqzey.marktive.MarktiveApp
import com.aqzey.marktive.R
import com.aqzey.marktive.data.model.AppLanguage
import com.aqzey.marktive.data.model.AppSettings
import com.aqzey.marktive.data.model.CoordinateFormat
import com.aqzey.marktive.data.model.DateFormatPattern
import com.aqzey.marktive.data.model.PhotoQuality
import com.aqzey.marktive.data.model.StorageFormat
import com.aqzey.marktive.data.model.ThemeMode
import com.aqzey.marktive.data.model.TimeFormatMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MarktiveApp
    private val store = app.settingsDataStore

    val settings: StateFlow<AppSettings> = store.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _statusMsg = MutableStateFlow<String?>(null)
    val statusMsg: StateFlow<String?> = _statusMsg.asStateFlow()

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { store.update(transform) }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            store.update { it.copy(language = lang) }
            val locales = if (lang.tag.isBlank()) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(lang.tag)
            }
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    fun backupSettings(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = store.exportJson()
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                        ?: throw IllegalStateException("Cannot write backup file")
                }
            }.onSuccess {
                _statusMsg.value = "Settings backup saved"
            }.onFailure {
                _statusMsg.value = it.message ?: "Backup failed"
            }
        }
    }

    fun restoreSettings(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val raw = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalStateException("Cannot read backup file")
                }
                store.importJson(raw).getOrThrow()
            }.onSuccess {
                _statusMsg.value = "Settings restored"
            }.onFailure {
                _statusMsg.value = it.message ?: "Restore failed"
            }
        }
    }

    fun clearStatus() {
        _statusMsg.value = null
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val settings by viewModel.settings.collectAsState()
    val statusMsg by viewModel.statusMsg.collectAsState()
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) viewModel.backupSettings(uri) }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.restoreSettings(uri) }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_settings)) }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            statusMsg?.let { msg ->
                Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            }

            SectionHeader(stringResource(R.string.settings_appearance))
            Text(stringResource(R.string.language), style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = settings.language == lang,
                        onClick = { viewModel.setLanguage(lang) },
                        label = {
                            Text(
                                when (lang) {
                                    AppLanguage.SYSTEM -> stringResource(R.string.system_default)
                                    AppLanguage.INDONESIAN -> "Indonesia"
                                    AppLanguage.ENGLISH -> "English"
                                }
                            )
                        }
                    )
                }
            }

            Text(stringResource(R.string.theme_mode), style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { viewModel.update { it.copy(themeMode = mode) } },
                        label = { Text(mode.name) }
                    )
                }
            }

            HorizontalDivider()
            SectionHeader(stringResource(R.string.settings_datetime))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeFormatMode.entries.forEach { tf ->
                    FilterChip(
                        selected = settings.timeFormat == tf,
                        onClick = { viewModel.update { it.copy(timeFormat = tf) } },
                        label = { Text(if (tf == TimeFormatMode.H24) "24-Hour" else "12-Hour") }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateFormatPattern.entries.forEach { df ->
                    FilterChip(
                        selected = settings.dateFormat == df,
                        onClick = { viewModel.update { it.copy(dateFormat = df) } },
                        label = { Text(df.label) }
                    )
                }
            }

            HorizontalDivider()
            SectionHeader(stringResource(R.string.settings_camera_storage))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PhotoQuality.entries.forEach { q ->
                    FilterChip(
                        selected = settings.photoQuality == q,
                        onClick = { viewModel.update { it.copy(photoQuality = q) } },
                        label = { Text(q.name) }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StorageFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = settings.storageFormat == fmt,
                        onClick = { viewModel.update { it.copy(storageFormat = fmt) } },
                        label = { Text(fmt.name) }
                    )
                }
            }

            HorizontalDivider()
            SectionHeader(stringResource(R.string.settings_location_privacy))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CoordinateFormat.entries.forEach { cf ->
                    FilterChip(
                        selected = settings.coordinateFormat == cf,
                        onClick = { viewModel.update { it.copy(coordinateFormat = cf) } },
                        label = { Text(cf.name) }
                    )
                }
            }

            SettingSwitchRow(
                title = stringResource(R.string.enable_gps),
                subtitle = stringResource(R.string.enable_gps_desc),
                checked = settings.gpsEnabled,
                onCheckedChange = { enabled -> viewModel.update { it.copy(gpsEnabled = enabled) } }
            )
            SettingSwitchRow(
                title = stringResource(R.string.enable_geocoding),
                subtitle = stringResource(R.string.enable_geocoding_desc),
                checked = settings.geocodingEnabled,
                onCheckedChange = { enabled -> viewModel.update { it.copy(geocodingEnabled = enabled) } }
            )
            SettingSwitchRow(
                title = stringResource(R.string.enable_network_time),
                subtitle = stringResource(R.string.enable_network_time_desc),
                checked = settings.networkTimeEnabled,
                onCheckedChange = { enabled -> viewModel.update { it.copy(networkTimeEnabled = enabled) } }
            )

            HorizontalDivider()
            SectionHeader(stringResource(R.string.settings_backup))
            Text(
                text = stringResource(R.string.backup_notice),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { backupLauncher.launch("marktive-settings-backup.json") }) {
                    Text(stringResource(R.string.backup_settings))
                }
                OutlinedButton(onClick = { restoreLauncher.launch(arrayOf("application/json")) }) {
                    Text(stringResource(R.string.restore_settings))
                }
            }

            HorizontalDivider()
            SectionHeader(stringResource(R.string.about_marktive))
            Text("Marktive v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})", fontWeight = FontWeight.SemiBold)
            Text("Aqzey Labs - Capture. Mark. Remember.", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { showPrivacyDialog = true }) {
                Text(stringResource(R.string.privacy_and_limitations))
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(stringResource(R.string.privacy_and_limitations)) },
            text = { Text(stringResource(R.string.privacy_dialog_body)) },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
