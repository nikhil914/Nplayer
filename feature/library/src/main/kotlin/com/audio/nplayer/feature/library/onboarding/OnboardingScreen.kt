package com.audio.nplayer.feature.library.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.component.PillButton
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.feature.library.R
import com.audio.nplayer.core.designsystem.R as DesignR

@Composable
internal fun OnboardingRoute(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val storageDenied by viewModel.storageDenied.collectAsStateWithLifecycle()
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { viewModel.onFolderPicked(it.toString(), onFinished) }
    }
    val requestStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.onStoragePermissionResult(granted, onFinished)
    }
    OnboardingScreen(
        storageDenied = storageDenied,
        onAddFolder = { pickFolder.launch(null) },
        onScanDevice = { requestStorage.launch(viewModel.deviceStoragePermission) },
    )
}

@Composable
internal fun OnboardingScreen(storageDenied: Boolean, onAddFolder: () -> Unit, onScanDevice: () -> Unit) {
    val colors = ChapterTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(56.dp))
        ChapterIconImage(ChapterIcons.AutoStories, contentDescription = null, tint = colors.accentText, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(20.dp))
        Text(
            stringResource(R.string.onboarding_title, stringResource(DesignR.string.app_name)),
            style = ChapterTheme.typography.largeTitle,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.onboarding_body),
            style = ChapterTheme.typography.body,
            color = colors.onSurfaceMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
        Spacer(Modifier.height(24.dp))
        CardGroup {
            row {
                ListRow(
                    title = stringResource(R.string.onboarding_rule_folder_title),
                    summary = stringResource(R.string.onboarding_rule_folder_body),
                    leadingIcon = ChapterIcons.FolderOpen,
                )
            }
            row {
                ListRow(
                    title = stringResource(R.string.onboarding_rule_single_title),
                    summary = stringResource(R.string.onboarding_rule_single_body),
                    leadingIcon = ChapterIcons.AudioFile,
                )
            }
        }
        NotificationPermissionGroup()
        Spacer(Modifier.height(24.dp))
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillButton(stringResource(R.string.onboarding_add_folder), onAddFolder, Modifier.fillMaxWidth())
            TextButton(onClick = onScanDevice) {
                Text(stringResource(R.string.onboarding_scan_device), style = ChapterTheme.typography.label, color = colors.accentText)
            }
            if (storageDenied) {
                Text(
                    stringResource(R.string.onboarding_storage_denied),
                    style = ChapterTheme.typography.caption,
                    color = colors.onSurfaceMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Android 13+: POST_NOTIFICATIONS is needed for the media notification to be visible. */
@Composable
private fun NotificationPermissionGroup() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    Spacer(Modifier.height(4.dp))
    CardGroup {
        row {
            ListRow(
                title = stringResource(R.string.onboarding_notifications_title),
                summary = stringResource(R.string.onboarding_notifications_body),
                leadingIcon = ChapterIcons.Headphones,
                onClick = if (granted) null else ({ launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }),
            ) {
                Text(
                    text = stringResource(if (granted) R.string.onboarding_notifications_granted else R.string.onboarding_notifications_allow),
                    style = ChapterTheme.typography.label,
                    color = if (granted) ChapterTheme.colors.onSurfaceMuted else ChapterTheme.colors.accentText,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun OnboardingPreview() {
    ChapterTheme { OnboardingScreen(storageDenied = false, onAddFolder = {}, onScanDevice = {}) }
}
