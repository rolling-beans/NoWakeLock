package com.js.nowakelock.ui.screens.modulecheck

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.js.nowakelock.R
import com.js.nowakelock.data.db.Type
import com.js.nowakelock.data.model.CheckStatus
import com.js.nowakelock.data.model.ModuleCheckResult
import com.js.nowakelock.data.model.HookInstallation
import com.js.nowakelock.ui.theme.NoWakeLockTheme
import org.koin.androidx.compose.koinViewModel

/**
 * Main screen for module check functionality
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModuleCheckScreen(
    onBackClick: () -> Unit,
    viewModel: ModuleCheckViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
        ) {
            when {
                uiState.isLoading -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(text = stringResource(R.string.loading))
                    }
                }
                
                uiState.error != null -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Error,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = uiState.error ?: stringResource(R.string.error_checking_module),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        RamCaptureCard(uiState.ram, viewModel::startRam, viewModel::stopRam, viewModel::refreshRam)
                    }
                }
                
                uiState.result != null -> {
                    ModuleCheckContent(
                        result = uiState.result!!,
                        reloading = uiState.reloading,
                        reloadReport = uiState.reloadReport,
                        onReload = viewModel::reloadCode,
                        ram = uiState.ram,
                        onStartRam = viewModel::startRam,
                        onStopRam = viewModel::stopRam,
                        onRefreshRam = viewModel::refreshRam,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Content for module check screen displaying the check results
 */
@Composable
fun ModuleCheckContent(
    result: ModuleCheckResult,
    modifier: Modifier = Modifier,
    reloading: Boolean = false,
    reloadReport: com.js.nowakelock.data.config.CodeReloadReport? = null,
    onReload: () -> Unit = {},
    ram: RamCaptureUiState = RamCaptureUiState(),
    onStartRam: () -> Unit = {},
    onStopRam: () -> Unit = {},
    onRefreshRam: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
    ) {
        RamCaptureCard(ram, onStartRam, onStopRam, onRefreshRam)
        Spacer(Modifier.height(16.dp))
        // Overall status card
        OverallStatusCard(
            status = result.overallStatus,
            modifier = Modifier.fillMaxWidth()
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Module status card
        ModuleStatusCard(
            isActive = result.moduleActive,
            version = result.moduleVersion,
            modifier = Modifier.fillMaxWidth()
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        HookStatusCard(
            hookStatus = result.hookStatus,
            installation = result.installation,
            modifier = Modifier.fillMaxWidth()
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Config path card
        ConfigPathCard(
            status = result.configBackendStatus,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.ram_restart_required), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/**
 * Card displaying overall module status
 */
@Composable
fun OverallStatusCard(
    status: CheckStatus,
    modifier: Modifier = Modifier
) {
    val (color, icon, title) = when (status) {
        CheckStatus.NORMAL -> Triple(
            MaterialTheme.colorScheme.primary,
            Icons.Default.CheckCircle,
            stringResource(R.string.normal_status)
        )
        CheckStatus.WARNING -> Triple(
            MaterialTheme.colorScheme.tertiary,
            Icons.Default.Warning,
            stringResource(R.string.warning_status)
        )
        CheckStatus.ERROR -> Triple(
            MaterialTheme.colorScheme.error,
            Icons.Default.Error,
            stringResource(R.string.error_status)
        )
    }
    
    Card(
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.overall_status),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = title,
                color = color,
                style = MaterialTheme.typography.titleLarge
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            val description = when (status) {
                CheckStatus.NORMAL -> stringResource(R.string.ram_health_normal)
                CheckStatus.WARNING -> stringResource(R.string.ram_health_warning)
                CheckStatus.ERROR -> stringResource(R.string.ram_health_error)
            }
            
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

/**
 * Card displaying module activation status
 */
@Composable
fun ModuleStatusCard(
    isActive: Boolean,
    version: String?,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.module_status),
                style = MaterialTheme.typography.titleMedium
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            val (icon, text, color) = if (isActive) {
                Triple(
                    Icons.Default.CheckCircle,
                    stringResource(R.string.module_active),
                    MaterialTheme.colorScheme.primary
                )
            } else {
                Triple(
                    Icons.Default.Cancel,
                    stringResource(R.string.module_inactive),
                    MaterialTheme.colorScheme.error
                )
            }
            
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = text,
                    color = color,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            
            if (version != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.module_version, version),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            
            if (!isActive) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.fix_module_inactive),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}

/**
 * Card displaying hook status for each type
 */
@Composable
fun HookStatusCard(
    hookStatus: Map<Type, Boolean?>,
    modifier: Modifier = Modifier,
    installation: Map<Type, HookInstallation> = emptyMap()
) {
    Card(modifier = modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.hook_status), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ram_hook_data_note), style = MaterialTheme.typography.bodySmall)
            listOf(Type.Wakelock, Type.Alarm, Type.Service).forEachIndexed { index, type ->
                if (index > 0) HorizontalDivider()
                HookStatusItem(type, installation[type] ?: HookInstallation.UNKNOWN, hookStatus[type])
            }
        }
    }
}

@Composable
fun HookStatusItem(type: Type, installation: HookInstallation, observed: Boolean?) {
    val typeName = when (type) {
        Type.Wakelock -> stringResource(R.string.wakelock_hook)
        Type.Alarm -> stringResource(R.string.alarm_hook)
        Type.Service -> stringResource(R.string.service_hook)
        else -> type.value
    }
    val installLabel = when (installation) {
        HookInstallation.INSTALLED -> R.string.hook_install_confirmed
        HookInstallation.PARTIAL -> R.string.hook_install_partial
        HookInstallation.MISSING -> R.string.hook_install_missing
        HookInstallation.UNKNOWN -> R.string.hook_install_unknown
    }
    val installColor = when (installation) {
        HookInstallation.INSTALLED -> MaterialTheme.colorScheme.primary
        HookInstallation.PARTIAL -> MaterialTheme.colorScheme.tertiary
        HookInstallation.MISSING -> MaterialTheme.colorScheme.error
        HookInstallation.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(typeName, style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(installLabel), color = installColor, style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(when (observed) {
            true -> R.string.hook_events_observed
            false -> R.string.hook_events_not_observed
            null -> R.string.hook_events_unavailable
        }), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Card displaying configuration path status
 */
@Composable
fun ConfigPathCard(
    status: com.js.nowakelock.data.config.ConfigBackendStatus,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.config_path),
                style = MaterialTheme.typography.titleMedium
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            val (icon, text, color) = if (status.backendAvailable) {
                Triple(
                    Icons.Default.CheckCircle,
                    stringResource(R.string.config_path_valid),
                    MaterialTheme.colorScheme.primary
                )
            } else {
                Triple(
                    Icons.Default.Cancel,
                    stringResource(R.string.config_path_invalid),
                    MaterialTheme.colorScheme.error
                )
            }
            
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = text,
                    color = color,
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.config_backend_active, status.activeBackend),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(stringResource(R.string.config_revision_status,
                status.publishedRevision.toString(), status.observedRevision.toString()))
            if (status.remoteReadable && !status.synchronizationConfirmed) {
                Text(stringResource(R.string.config_pending))
            }
            status.lastError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            status.diagnostics?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.config_diagnostics), style = MaterialTheme.typography.titleSmall)
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            
            if (!status.backendAvailable) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.fix_config_path),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}

/**
 * Preview for ModuleCheckContent with various states
 */
@Composable
@Preview(showBackground = true)
fun ModuleCheckContentPreview() {
    // Create a sample result with error status (similar to the screenshot)
    val hookStatus = mapOf(
        Type.Wakelock to true,
        Type.Alarm to true,
        Type.Service to true
    )
    
    val sampleResult = ModuleCheckResult(
        moduleActive = true,
        moduleVersion = "3.0.1",
        hookStatus = hookStatus,
        configPathValid = false,
        configBackendStatus = com.js.nowakelock.data.config.ConfigBackendStatus(),
        overallStatus = CheckStatus.ERROR
    )
    
    NoWakeLockTheme {
        Box(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            ModuleCheckContent(
                result = sampleResult,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            )
        }
    }
}

// You could add more previews for different states if needed
@Composable
@Preview(showBackground = true)
fun ModuleCheckContentNormalPreview() {
    // Create a sample result with normal status
    val hookStatus = mapOf(
        Type.Wakelock to true,
        Type.Alarm to true,
        Type.Service to true
    )
    
    val sampleResult = ModuleCheckResult(
        moduleActive = true,
        moduleVersion = "3.0.1",
        hookStatus = hookStatus,
        configPathValid = true,
        configBackendStatus = com.js.nowakelock.data.config.ConfigBackendStatus(
            legacyReadable = true,
            activeBackend = com.js.nowakelock.data.config.ConfigBackendStatus.BACKEND_LEGACY
        ),
        overallStatus = CheckStatus.NORMAL
    )
    
    NoWakeLockTheme {
        Box(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            ModuleCheckContent(
                result = sampleResult,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            )
        }
    }
}@Composable
private fun RamCaptureCard(
    state: RamCaptureUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRefresh: () -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.ram_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ram_description))
            Text(stringResource(when {
                state.running -> R.string.ram_running
                !state.available -> R.string.ram_unavailable
                state.reason != "off" -> R.string.ram_snapshot_stopped
                else -> R.string.ram_off
            }))
            if (state.available) Text(stringResource(R.string.ram_api_verified), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.ram_progress, state.admitted, state.pending, state.reason))
            if (state.incomplete) Text(stringResource(R.string.ram_incomplete), color = MaterialTheme.colorScheme.tertiary)
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onStart, enabled = state.available && !state.running && !state.busy) {
                    Text(stringResource(R.string.ram_start))
                }
                OutlinedButton(onClick = onStop, enabled = state.available && state.running && !state.busy) {
                    Text(stringResource(R.string.ram_stop))
                }
            }
            TextButton(onClick = onRefresh, enabled = !state.busy) { Text(stringResource(R.string.ram_refresh_checks)) }
        }
    }
}
