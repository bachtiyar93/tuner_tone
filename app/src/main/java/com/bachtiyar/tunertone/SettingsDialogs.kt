package com.bachtiyar.tunertone

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import java.io.ByteArrayOutputStream
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import java.util.Locale
import java.io.BufferedReader
import java.io.InputStreamReader
import android.Manifest
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import androidx.compose.ui.graphics.asImageBitmap

private data class FriendEntry(
    val name: String,
    val status: String,
    val listening: String,
    val photoLabel: String
)

@Composable
fun SettingsPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Scaffold(
        modifier = Modifier.fillMaxSize().background(tunerBackground()),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹", fontSize = 32.sp) }
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingsDestination(symbol: String, title: String, subtitle: String, onClick: () -> Unit) {
    val cardRadius = LocalThemeRuntimeTokens.current.cardCornerRadius
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().neumorphic(cardRadius),
        shape = RoundedCornerShape(cardRadius),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)) {
                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                    Text(symbol, color = MaterialTheme.colorScheme.primary, fontSize = 20.sp)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text("›", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ProfileDialog(
    currentTrack: AudioTrack?, isPlaying: Boolean,
    photoUri: String?, onPhotoChanged: (String) -> Unit,
    onAudio: () -> Unit = {},
    onMetadataAutoFix: () -> Unit = {},
    onTheme: () -> Unit = {},
    playerSwipeEnabled: Boolean = true,
    onPlayerSwipeEnabled: (Boolean) -> Unit = {},
    playerMode: PlayerMode = PlayerMode.TURNTABLE,
    onPlayerMode: (PlayerMode) -> Unit = {},
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeMode: (ThemeMode) -> Unit = {},
    themeCustomization: ThemeCustomization = ThemeCustomization(),
    onThemeCustomization: (ThemeCustomization) -> Unit = {},
    onExportTheme: () -> String = { "" },
    onImportTheme: (String) -> ThemeImportResult = { ThemeImportResult(ThemeCustomization(), false) },
    onCheckUpdate: () -> Unit = {}
) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("dummy_profile", Context.MODE_PRIVATE)
    }
    val hasSession = remember { SupabaseAuth.hasSession(context) }
    val initialProfile = remember { if (hasSession) SupabaseAuth.cachedProfile(context) else null }
    var accountProfile by remember { mutableStateOf(initialProfile) }
    var accountChecked by remember { mutableStateOf(!hasSession || initialProfile != null) }
    val authScope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (!hasSession) {
            accountChecked = true
            return@LaunchedEffect
        }
        if (initialProfile != null && initialProfile.photoUrl.isNotBlank() && initialProfile.photoUrl != photoUri) {
            onPhotoChanged(initialProfile.photoUrl)
        }
        val restored = SupabaseAuth.restoreSession(context)
        if (restored != null) {
            if (accountProfile != restored) accountProfile = restored
            if (restored.photoUrl.isNotBlank() && restored.photoUrl != photoUri) {
                onPhotoChanged(restored.photoUrl)
            }
        }
        accountChecked = true
    }
    var status by remember { mutableStateOf(preferences.getString("status", "").orEmpty()) }
    var isPrivate by remember { mutableStateOf(preferences.getBoolean("privacy_private_profile", false)) }
    var hideListening by remember { mutableStateOf(preferences.getBoolean("privacy_hide_listening", false)) }
    var photoError by remember { mutableStateOf(false) }
    var photoUploading by remember { mutableStateOf(false) }
    var showProfileEditor by remember { mutableStateOf(false) }
    var showPrivacySettings by remember { mutableStateOf(false) }
    var showAppearanceSettings by remember { mutableStateOf(false) }
    val writeThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                it.write(onExportTheme())
            } ?: error("Tidak dapat membuka file.")
        }.onSuccess {
            Toast.makeText(context, context.getString(R.string.theme_exported), Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(context, context.getString(R.string.theme_export_failed), Toast.LENGTH_LONG).show()
        }
    }
    val importThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream)).readText()
            } ?: error("Tidak dapat membaca file.")
        }.map { payload ->
            onImportTheme(payload)
        }.onSuccess { result ->
            val message = if (result.ignoredMarketplaceMetadata) {
                context.getString(R.string.theme_imported_ignored_marketplace)
            } else {
                context.getString(R.string.theme_imported)
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }.onFailure {
            Toast.makeText(context, context.getString(R.string.theme_import_failed), Toast.LENGTH_LONG).show()
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                onPhotoChanged(uri.toString())
                photoError = false
            } catch (_: SecurityException) {
                photoError = true
            }
            photoUploading = true
            authScope.launch {
                try {
                    val bytes = compressAvatar(context, uri)
                        ?: throw IllegalStateException("decode failed")
                    val url = SupabaseAuth.uploadAvatar(context, bytes)
                    onPhotoChanged(url)
                    accountProfile = accountProfile?.copy(photoUrl = url)
                    photoError = false
                } catch (_: Exception) {
                    photoError = true
                } finally {
                    photoUploading = false
                }
            }
        }
    }

    if (!accountChecked) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    val profile = accountProfile
    if (profile == null) {
        AuthPage(onAuthenticated = { signedIn ->
            accountProfile = signedIn
            if (signedIn.photoUrl.isNotBlank() && signedIn.photoUrl != photoUri) {
                onPhotoChanged(signedIn.photoUrl)
            }
        })
        return
    }

    if (showProfileEditor) {
        BackHandler { showProfileEditor = false }
        ProfileEditPage(
            photoUri = photoUri,
            name = profile.name.ifBlank { profile.email },
            status = status,
            photoError = photoError,
            photoUploading = photoUploading,
            onPickPhoto = { photoPicker.launch(arrayOf("image/*")) },
            onStatusChange = {
                status = it.take(140)
                preferences.edit().putString("status", status).apply()
            },
            onBack = { showProfileEditor = false }
        )
        return
    }

    if (showPrivacySettings) {
        BackHandler { showPrivacySettings = false }
        PrivacySettingsPage(
            isPrivate = isPrivate,
            onPrivateChange = {
                isPrivate = it
                preferences.edit().putBoolean("privacy_private_profile", it).apply()
            },
            hideListening = hideListening,
            onHideListeningChange = {
                hideListening = it
                preferences.edit().putBoolean("privacy_hide_listening", it).apply()
            },
            onBack = { showPrivacySettings = false }
        )
        return
    }

    if (showAppearanceSettings) {
        BackHandler { showAppearanceSettings = false }
        AppearanceSettingsPage(
            playerSwipeEnabled = playerSwipeEnabled,
            onPlayerSwipeEnabled = onPlayerSwipeEnabled,
            playerMode = playerMode,
            onPlayerMode = onPlayerMode,
            themeMode = themeMode,
            onThemeMode = onThemeMode,
            themeCustomization = themeCustomization,
            onThemeCustomization = onThemeCustomization,
            onOpenThemeCustomization = {
                showAppearanceSettings = false
                onTheme()
            },
            onExportTheme = { writeThemeLauncher.launch("tunertone-theme.json") },
            onImportTheme = { importThemeLauncher.launch(arrayOf("application/json", "text/plain")) },
            onBack = { showAppearanceSettings = false }
        )
        return
    }

    val cardRadius = LocalThemeRuntimeTokens.current.cardCornerRadius
    val cardShape = RoundedCornerShape(cardRadius)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.nav_profile),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Surface(
            onClick = { showProfileEditor = true },
            shape = cardShape,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().neumorphic(cardRadius)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileAvatar(photoUri, Modifier.size(60.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        profile.name.ifBlank { profile.email },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        status.ifBlank { stringResource(R.string.friend_not_listening) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        stringResource(R.string.profile_tap_to_edit),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text("›", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (photoError) Text(stringResource(R.string.profile_photo_error), color = MaterialTheme.colorScheme.error)
        Surface(
            modifier = Modifier.fillMaxWidth().neumorphic(cardRadius),
            shape = cardShape,
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)) {
                    Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                        Text("♫", color = MaterialTheme.colorScheme.primary, fontSize = 18.sp)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.your_listening),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (currentTrack != null && isPlaying && !hideListening) {
                            stringResource(R.string.friend_listening, currentTrack.title, currentTrack.artist)
                        } else if (hideListening) {
                            stringResource(R.string.profile_listening_hidden)
                        } else {
                            stringResource(R.string.friend_not_listening)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (currentTrack != null && isPlaying && !hideListening) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        SettingsDestination(
            symbol = "◉",
            title = stringResource(R.string.profile_privacy_settings),
            subtitle = stringResource(R.string.profile_privacy_settings_subtitle),
            onClick = { showPrivacySettings = true }
        )
        SettingsDestination(
            symbol = "≋",
            title = stringResource(R.string.profile_music_settings),
            subtitle = stringResource(R.string.profile_music_settings_subtitle),
            onClick = onAudio
        )
        SettingsDestination(
            symbol = "✎",
            title = stringResource(R.string.metadata_autofix_title),
            subtitle = stringResource(R.string.metadata_autofix_subtitle),
            onClick = onMetadataAutoFix
        )
        SettingsDestination(
            symbol = "▤",
            title = stringResource(R.string.profile_appearance_settings),
            subtitle = stringResource(R.string.profile_appearance_settings_subtitle),
            onClick = { showAppearanceSettings = true }
        )
        SettingsDestination(
            symbol = "✦",
            title = stringResource(R.string.profile_theme_settings),
            subtitle = stringResource(R.string.profile_theme_settings_subtitle),
            onClick = onTheme
        )
        SettingsDestination(
            symbol = "⟳",
            title = stringResource(R.string.update_check_title),
            subtitle = stringResource(R.string.update_check_subtitle),
            onClick = onCheckUpdate
        )
        Surface(
            modifier = Modifier.fillMaxWidth().neumorphic(cardRadius),
            shape = cardShape,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.profile_account_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                AccountRow(stringResource(R.string.auth_name), profile.name)
                AccountRow(stringResource(R.string.auth_email), profile.email)
                AccountRow(stringResource(R.string.auth_region), profile.region)
                AccountRow(stringResource(R.string.profile_birth_date), profile.birthDate)
                AccountRow(stringResource(R.string.auth_phone), profile.phone)
                OutlinedButton(
                    onClick = {
                        authScope.launch {
                            SupabaseAuth.signOut(context)
                            accountProfile = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.profile_logout))
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth().neumorphic(cardRadius),
            shape = cardShape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        ) {
            Text(
                stringResource(R.string.dummy_profile_notice),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

@Composable
private fun AccountRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.4f)
        )
        Text(
            value.ifBlank { "-" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.6f)
        )
    }
}

@Composable
private fun PrivacySettingsPage(
    isPrivate: Boolean,
    onPrivateChange: (Boolean) -> Unit,
    hideListening: Boolean,
    onHideListeningChange: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val cardRadius = LocalThemeRuntimeTokens.current.cardCornerRadius
    val cardShape = RoundedCornerShape(cardRadius)
    SettingsPage(title = stringResource(R.string.profile_privacy_settings), onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().neumorphic(cardRadius),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.profile_privacy_settings), fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.profile_private_mode), modifier = Modifier.weight(1f))
                        Switch(checked = isPrivate, onCheckedChange = onPrivateChange)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.profile_hide_listening), modifier = Modifier.weight(1f))
                        Switch(checked = hideListening, onCheckedChange = onHideListeningChange)
                    }
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth().neumorphic(cardRadius),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            ) {
                Text(
                    stringResource(R.string.dummy_profile_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}

@Composable
private fun AppearanceSettingsPage(
    playerSwipeEnabled: Boolean,
    onPlayerSwipeEnabled: (Boolean) -> Unit,
    playerMode: PlayerMode,
    onPlayerMode: (PlayerMode) -> Unit,
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    themeCustomization: ThemeCustomization,
    onThemeCustomization: (ThemeCustomization) -> Unit,
    onOpenThemeCustomization: () -> Unit,
    onExportTheme: () -> Unit,
    onImportTheme: () -> Unit,
    onBack: () -> Unit
) {
    val cardRadius = LocalThemeRuntimeTokens.current.cardCornerRadius
    val cardShape = RoundedCornerShape(cardRadius)
    SettingsPage(title = stringResource(R.string.profile_appearance_settings), onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().neumorphic(cardRadius),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.player_swipe_setting), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.player_swipe_enable), modifier = Modifier.weight(1f))
                        Switch(
                            checked = playerSwipeEnabled,
                            onCheckedChange = onPlayerSwipeEnabled
                        )
                    }
                    if (!playerSwipeEnabled) {
                        Text(stringResource(R.string.player_display), style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlayerMode.entries.forEach { mode ->
                                val label = when (mode) {
                                    PlayerMode.TURNTABLE -> R.string.player_mode_turntable
                                    PlayerMode.CARD -> R.string.player_mode_card
                                    PlayerMode.WAVE -> R.string.player_mode_wave
                                    PlayerMode.WAVE_STACK -> R.string.player_mode_wave_stack
                                    PlayerMode.WAVE_MIRROR -> R.string.player_mode_wave_mirror
                                    PlayerMode.WAVE_RIBBON -> R.string.player_mode_wave_ribbon
                                    PlayerMode.WAVE_LINE -> R.string.player_mode_wave_line
                                    PlayerMode.WAVE_DOTTED -> R.string.player_mode_wave_dotted
                                    PlayerMode.WAVE_PARTICLE -> R.string.player_mode_wave_particle
                                    PlayerMode.WAVE_FILL -> R.string.player_mode_wave_fill
                                    PlayerMode.VU -> R.string.player_mode_vu
                                    PlayerMode.BAR -> R.string.player_mode_bar
                                }
                                FilterChip(
                                    selected = mode == playerMode,
                                    onClick = { onPlayerMode(mode) },
                                    label = { Text(stringResource(label)) }
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth().neumorphic(cardRadius),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.theme), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val label = when (mode) {
                                ThemeMode.SYSTEM -> R.string.theme_system
                                ThemeMode.LIGHT -> R.string.theme_light
                                ThemeMode.DARK -> R.string.theme_dark
                            }
                            FilterChip(
                                selected = mode == themeMode,
                                onClick = { onThemeMode(mode) },
                                label = { Text(stringResource(label)) }
                            )
                        }
                    }
                    Text(stringResource(R.string.theme_preset_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            ThemePresets.Aurora to R.string.theme_preset_aurora,
                            ThemePresets.Sunset to R.string.theme_preset_sunset,
                            ThemePresets.Mint to R.string.theme_preset_mint,
                            ThemePresets.Royal to R.string.theme_preset_royal,
                            ThemePresets.Oled to R.string.theme_preset_oled,
                            ThemePresets.Amber to R.string.theme_preset_amber
                        ).forEach { (preset, labelRes) ->
                            FilterChip(
                                selected = themeCustomization.accentHex.equals(preset.accentHex, ignoreCase = true) &&
                                    themeCustomization.backgroundTopHex.equals(preset.backgroundTopHex, ignoreCase = true),
                                onClick = { onThemeCustomization(preset) },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenThemeCustomization,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(stringResource(R.string.profile_theme_settings))
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth().neumorphic(cardRadius),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.theme_backup_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onExportTheme,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.theme_export), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onImportTheme,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.theme_import), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Text(
                        stringResource(R.string.theme_share_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileEditPage(
    photoUri: String?,
    name: String,
    status: String,
    photoError: Boolean,
    photoUploading: Boolean,
    onPickPhoto: () -> Unit,
    onStatusChange: (String) -> Unit,
    onBack: () -> Unit
) {
    SettingsPage(title = stringResource(R.string.profile_edit_card), onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().neumorphic(24.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileAvatar(photoUri, Modifier.size(64.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            name.ifBlank { stringResource(R.string.profile_name) },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            status.ifBlank { stringResource(R.string.friend_not_listening) },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
            }

            if (photoUploading) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.profile_photo_uploading), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (photoError) {
                Text(stringResource(R.string.profile_photo_error), color = MaterialTheme.colorScheme.error)
            }

            Surface(
                modifier = Modifier.fillMaxWidth().neumorphic(24.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.profile_edit_card), modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = onPickPhoto) {
                            Text(stringResource(R.string.profile_choose_photo))
                        }
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.profile_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = status,
                        onValueChange = onStatusChange,
                        label = { Text(stringResource(R.string.profile_status)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun compressAvatar(context: Context, uri: Uri, maxSize: Int = 512): ByteArray? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) return null
        var sample = 1
        while (width / sample > maxSize || height / sample > maxSize) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: return null
        val longest = maxOf(decoded.width, decoded.height)
        val scaled = if (longest > maxSize) {
            val ratio = maxSize.toFloat() / longest
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            decoded
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        out.toByteArray()
    }.getOrNull()
}

enum class ThemeComponentSegment(val titleRes: Int, val icon: String) {
    CARD_PLAYER(R.string.segment_card_player, "🎴"),
    PLAY_BUTTON(R.string.segment_play_button, "▶"),
    NAVBAR(R.string.segment_navbar, "▤"),
    PROFILE(R.string.segment_profile, "👤"),
    FRIENDS(R.string.segment_friends, "👥"),
    BACKGROUND(R.string.segment_background, "🎨"),
    TYPOGRAPHY(R.string.segment_typography, "🔤")
}

@Composable
fun ThemeCustomizationPage(
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    customization: ThemeCustomization,
    onCustomizationChange: (ThemeCustomization) -> Unit,
    onExportTheme: () -> String,
    onImportTheme: (String) -> ThemeImportResult,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var activeSegment by remember { mutableStateOf(ThemeComponentSegment.CARD_PLAYER) }
    var previewIsPlaying by remember { mutableStateOf(false) }

    val writeThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                it.write(onExportTheme())
            } ?: error("Tidak dapat membuka file.")
        }.onSuccess {
            Toast.makeText(context, context.getString(R.string.theme_exported), Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(context, context.getString(R.string.theme_export_failed), Toast.LENGTH_LONG).show()
        }
    }
    val importThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream)).readText()
            } ?: error("Tidak dapat membaca file.")
        }.map { payload ->
            onImportTheme(payload)
        }.onSuccess { result ->
            val message = if (result.ignoredMarketplaceMetadata) {
                context.getString(R.string.theme_imported_ignored_marketplace)
            } else {
                context.getString(R.string.theme_imported)
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }.onFailure {
            Toast.makeText(context, context.getString(R.string.theme_import_failed), Toast.LENGTH_LONG).show()
        }
    }

    SettingsPage(title = stringResource(R.string.profile_theme_settings), onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Segment Selector Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeComponentSegment.entries.forEach { segment ->
                    FilterChip(
                        selected = activeSegment == segment,
                        onClick = { activeSegment = segment },
                        label = { Text("${segment.icon} " + stringResource(segment.titleRes)) }
                    )
                }
            }

            // 2. Segment-Specific Live Preview Box
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .neumorphic(24.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${activeSegment.icon} " + stringResource(activeSegment.titleRes),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            stringResource(R.string.theme_preview_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    when (activeSegment) {
                        ThemeComponentSegment.CARD_PLAYER -> {
                            ComponentCard(
                                style = customization.trackCard,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = customization.trackCard.accentColorHex.toComposeColorOr(MaterialTheme.colorScheme.primary).copy(alpha = 0.2f)
                                        ) {
                                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                                Text("♫", color = customization.trackCard.accentColorHex.toComposeColorOr(MaterialTheme.colorScheme.primary), fontSize = 22.sp)
                                            }
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "Betapa Aku Mencintaimu",
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                color = customization.trackCard.textColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurface)
                                            )
                                            Text(
                                                "Vagetoz",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = customization.trackCard.subtextColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurfaceVariant)
                                            )
                                        }
                                        Text("♥", color = customization.trackCard.accentColorHex.toComposeColorOr(MaterialTheme.colorScheme.primary), fontSize = 20.sp)
                                        Text("⋮", color = customization.trackCard.subtextColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurfaceVariant), fontSize = 20.sp)
                                    }
                                    Slider(value = 0.4f, onValueChange = {}, enabled = false)
                                }
                            }
                        }

                        ThemeComponentSegment.PLAY_BUTTON -> {
                            val playCol = customization.playButton.bgColorHex.toComposeColorOr(MaterialTheme.colorScheme.primary)
                            val nextCol = customization.nextButton.iconColorHex.toComposeColorOr(MaterialTheme.colorScheme.primary)
                            val prevCol = customization.prevButton.iconColorHex.toComposeColorOr(MaterialTheme.colorScheme.primary)
                            val shufCol = customization.shuffleButton.activeColorHex.toComposeColorOr(MaterialTheme.colorScheme.secondary)
                            val repCol = customization.repeatButton.activeColorHex.toComposeColorOr(MaterialTheme.colorScheme.secondary)

                            val playRad = customization.playButton.cornerRadiusDp.dp
                            val nextRad = customization.nextButton.cornerRadiusDp.dp
                            val prevRad = customization.prevButton.cornerRadiusDp.dp

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .neumorphic(LocalThemeRuntimeTokens.current.cardCornerRadius),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("⇄", fontSize = 18.sp, color = shufCol)

                                    // Previous / Back Button Preview
                                    Surface(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .neumorphic(prevRad),
                                        shape = RoundedCornerShape(prevRad),
                                        color = customization.prevButton.bgColorHex.toComposeColorOr(MaterialTheme.colorScheme.surface)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("⏮", fontSize = 20.sp, color = prevCol)
                                        }
                                    }

                                    // Main Play / Pause Button Preview
                                    Surface(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .neumorphic(playRad)
                                            .clickable { previewIsPlaying = !previewIsPlaying },
                                        shape = RoundedCornerShape(playRad),
                                        color = playCol
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(if (previewIsPlaying) "Ⅱ" else "▶", fontSize = 24.sp, color = customization.playButton.iconColorHex.toComposeColorOr(Color.White))
                                        }
                                    }

                                    // Next Button Preview
                                    Surface(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .neumorphic(nextRad),
                                        shape = RoundedCornerShape(nextRad),
                                        color = customization.nextButton.bgColorHex.toComposeColorOr(MaterialTheme.colorScheme.surface)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("⏭", fontSize = 20.sp, color = nextCol)
                                        }
                                    }

                                    Text("↻", fontSize = 18.sp, color = repCol)
                                }
                            }
                        }

                        ThemeComponentSegment.NAVBAR -> {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .neumorphic(LocalThemeRuntimeTokens.current.cardCornerRadius),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceAround,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf("Diputar" to "♫", "Pustaka" to "▤", "Cari" to "⌕", "Playlist" to "♥", "Teman" to "☻", "Profil" to "👤").forEachIndexed { index, (label, icon) ->
                                        val isSelected = index == 1
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                icon,
                                                fontSize = 18.sp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ThemeComponentSegment.PROFILE -> {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .neumorphic(LocalThemeRuntimeTokens.current.cardCornerRadius),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    ) {
                                        Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) {
                                            Text("👤", fontSize = 24.sp)
                                        }
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text("Alya (Profil Utama)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text("Menikmati musik akustik 🎧", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        ThemeComponentSegment.FRIENDS -> {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .neumorphic(LocalThemeRuntimeTokens.current.cardCornerRadius),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                                    ) {
                                        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                                            Text("☻", color = MaterialTheme.colorScheme.secondary, fontSize = 22.sp)
                                        }
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text("Bima", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("Mendengarkan: Munajat Cinta — Ahmad Dhani", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        ThemeComponentSegment.BACKGROUND -> {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .clip(MaterialTheme.shapes.large)
                                    .background(tunerBackground()),
                                color = Color.Transparent
                            ) {
                                Box(Modifier.fillMaxSize().padding(14.dp), contentAlignment = Alignment.Center) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth().neumorphic(14.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                    ) {
                                        Text(
                                            "Sampel Gradien Latar Belakang",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(12.dp),
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        ThemeComponentSegment.TYPOGRAPHY -> {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .neumorphic(LocalThemeRuntimeTokens.current.cardCornerRadius),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Tuner Tone Player", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text("Betapa Aku Mencintaimu", style = MaterialTheme.typography.titleMedium)
                                    Text("Vagetoz — Album Pop Indonesia", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Sample rate: 44.1 kHz • PCM 16-bit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Segment Specific Controls
            Surface(
                modifier = Modifier.fillMaxWidth().neumorphic(24.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(R.string.theme_colors_section) + " — " + stringResource(activeSegment.titleRes),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    when (activeSegment) {
                        ThemeComponentSegment.CARD_PLAYER -> {
                            Text("Gaya Latar Kartu Lagu", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    ThemeBackgroundStyle.SOLID to "Warna Solid",
                                    ThemeBackgroundStyle.GRADIENT to "Gradien",
                                    ThemeBackgroundStyle.TRANSPARENT to "Transparan (Glass)"
                                ).forEach { (bgStyle, labelStr) ->
                                    FilterChip(
                                        selected = customization.trackCard.bgStyle == bgStyle,
                                        onClick = { onCustomizationChange(customization.copy(trackCard = customization.trackCard.copy(bgStyle = bgStyle))) },
                                        label = { Text(labelStr) }
                                    )
                                }
                            }

                            ColorPickerField(
                                label = "Warna Kartu Utama",
                                currentHex = customization.trackCard.bgColorHex,
                                onColorSelected = { newHex ->
                                    onCustomizationChange(customization.copy(trackCard = customization.trackCard.copy(bgColorHex = newHex)))
                                }
                            )

                            if (customization.trackCard.bgStyle == ThemeBackgroundStyle.GRADIENT) {
                                ColorPickerField(
                                    label = "Warna Akhir Gradien",
                                    currentHex = customization.trackCard.bgGradientEndHex,
                                    onColorSelected = { newHex ->
                                        onCustomizationChange(customization.copy(trackCard = customization.trackCard.copy(bgGradientEndHex = newHex)))
                                    }
                                )
                            }

                            ColorPickerField(
                                label = "Warna Teks Judul Lagu",
                                currentHex = customization.trackCard.textColorHex,
                                onColorSelected = { newHex ->
                                    onCustomizationChange(customization.copy(trackCard = customization.trackCard.copy(textColorHex = newHex)))
                                }
                            )

                            ColorPickerField(
                                label = "Warna Subteks (Artis / Durasi)",
                                currentHex = customization.trackCard.subtextColorHex,
                                onColorSelected = { newHex ->
                                    onCustomizationChange(customization.copy(trackCard = customization.trackCard.copy(subtextColorHex = newHex)))
                                }
                            )

                            ColorPickerField(
                                label = "Warna Aksen (Tombol Suka)",
                                currentHex = customization.trackCard.accentColorHex,
                                onColorSelected = { newHex ->
                                    onCustomizationChange(customization.copy(trackCard = customization.trackCard.copy(accentColorHex = newHex)))
                                }
                            )

                            ColorPickerField(
                                label = "Warna Garis Border Kartu",
                                currentHex = customization.trackCard.borderColorHex,
                                onColorSelected = { newHex ->
                                    onCustomizationChange(customization.copy(trackCard = customization.trackCard.copy(borderColorHex = newHex)))
                                }
                            )

                            Text("Ketebalan Border Kartu: ${customization.trackCard.borderWidthDp.toInt()} dp", style = MaterialTheme.typography.bodySmall)
                            Slider(
                                value = customization.trackCard.borderWidthDp,
                                onValueChange = { newW ->
                                    onCustomizationChange(customization.copy(trackCard = customization.trackCard.copy(borderWidthDp = newW.coerceIn(0f, 6f))))
                                },
                                valueRange = 0f..6f
                            )

                            Text("Radius Sudut Kartu Lagu: ${customization.trackCard.cornerRadiusDp.toInt()} dp", style = MaterialTheme.typography.bodySmall)
                            Slider(
                                value = customization.trackCard.cornerRadiusDp,
                                onValueChange = { newR ->
                                    onCustomizationChange(customization.copy(trackCard = customization.trackCard.copy(cornerRadiusDp = newR.coerceIn(0f, 40f))))
                                },
                                valueRange = 0f..40f
                            )

                            Text("Intensitas Bayangan: ${String.format(Locale.getDefault(), "%.0f%%", customization.trackCard.shadowStrength * 100)}", style = MaterialTheme.typography.bodySmall)
                            Slider(
                                value = customization.trackCard.shadowStrength,
                                onValueChange = { newS ->
                                    onCustomizationChange(customization.copy(trackCard = customization.trackCard.copy(shadowStrength = newS.coerceIn(0f, 2f))))
                                },
                                valueRange = 0f..2f
                            )
                        }

                        ThemeComponentSegment.PLAY_BUTTON -> {
                            Text("▶ Tombol Play / Pause Utama", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            ColorPickerField(
                                label = "Warna Tombol Play",
                                currentHex = customization.playButton.bgColorHex,
                                onColorSelected = { newHex ->
                                    onCustomizationChange(customization.copy(playButton = customization.playButton.copy(bgColorHex = newHex)))
                                }
                            )
                            ColorPickerField(
                                label = "Warna Ikon Play",
                                currentHex = customization.playButton.iconColorHex,
                                onColorSelected = { newHex ->
                                    onCustomizationChange(customization.copy(playButton = customization.playButton.copy(iconColorHex = newHex)))
                                }
                            )
                            Text("Radius Sudut Tombol Play: ${customization.playButton.cornerRadiusDp.toInt()} dp", style = MaterialTheme.typography.bodySmall)
                            Slider(
                                value = customization.playButton.cornerRadiusDp,
                                onValueChange = { newRad ->
                                    onCustomizationChange(customization.copy(playButton = customization.playButton.copy(cornerRadiusDp = newRad.coerceIn(0f, 50f))))
                                },
                                valueRange = 0f..50f
                            )

                            Text("⏭ Tombol Berikutnya (Next)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            ColorPickerField(
                                label = "Warna Tombol Next",
                                currentHex = customization.nextButton.bgColorHex,
                                onColorSelected = { newHex ->
                                    onCustomizationChange(customization.copy(nextButton = customization.nextButton.copy(bgColorHex = newHex)))
                                }
                            )
                            ColorPickerField(
                                label = "Warna Ikon Next",
                                currentHex = customization.nextButton.iconColorHex,
                                onColorSelected = { newHex ->
                                    onCustomizationChange(customization.copy(nextButton = customization.nextButton.copy(iconColorHex = newHex)))
                                }
                            )
                            Text("Radius Sudut Tombol Next: ${customization.nextButton.cornerRadiusDp.toInt()} dp", style = MaterialTheme.typography.bodySmall)
                            Slider(
                                value = customization.nextButton.cornerRadiusDp,
                                onValueChange = { newRad ->
                                    onCustomizationChange(customization.copy(nextButton = customization.nextButton.copy(cornerRadiusDp = newRad.coerceIn(0f, 50f))))
                                },
                                valueRange = 0f..50f
                            )

                            Text("⏮ Tombol Sebelumnya (Back / Previous)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            ColorPickerField(
                                label = "Warna Tombol Back",
                                currentHex = customization.prevButton.bgColorHex,
                                onColorSelected = { newHex ->
                                    onCustomizationChange(customization.copy(prevButton = customization.prevButton.copy(bgColorHex = newHex)))
                                }
                            )
                            ColorPickerField(
                                label = "Warna Ikon Back",
                                currentHex = customization.prevButton.iconColorHex,
                                onColorSelected = { newHex ->
                                    onCustomizationChange(customization.copy(prevButton = customization.prevButton.copy(iconColorHex = newHex)))
                                }
                            )
                            Text("Radius Sudut Tombol Back: ${customization.prevButton.cornerRadiusDp.toInt()} dp", style = MaterialTheme.typography.bodySmall)
                            Slider(
                                value = customization.prevButton.cornerRadiusDp,
                                onValueChange = { newRad ->
                                    onCustomizationChange(customization.copy(prevButton = customization.prevButton.copy(cornerRadiusDp = newRad.coerceIn(0f, 50f))))
                                },
                                valueRange = 0f..50f
                            )

                            Text("🔀 Tombol Acak (Shuffle)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            ColorPickerField(
                                label = "Warna Shuffle Aktif",
                                currentHex = customization.shuffleButton.activeColorHex,
                                onColorSelected = { newHex ->
                                    onCustomizationChange(customization.copy(shuffleButton = customization.shuffleButton.copy(activeColorHex = newHex)))
                                }
                            )

                            Text("🔁 Tombol Ulangi (Repeat)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            ColorPickerField(
                                label = "Warna Repeat Aktif",
                                currentHex = customization.repeatButton.activeColorHex,
                                onColorSelected = { newHex ->
                                    onCustomizationChange(customization.copy(repeatButton = customization.repeatButton.copy(activeColorHex = newHex)))
                                }
                            )
                        }

                        ThemeComponentSegment.NAVBAR -> {
                            ColorPickerField(
                                label = stringResource(R.string.theme_color_surface),
                                currentHex = customization.surfaceHex,
                                onColorSelected = { onCustomizationChange(customization.copy(surfaceHex = it)) }
                            )

                            ColorPickerField(
                                label = stringResource(R.string.theme_color_accent),
                                currentHex = customization.accentHex,
                                onColorSelected = { onCustomizationChange(customization.copy(accentHex = it)) }
                            )

                            Text(stringResource(R.string.theme_card_corner_radius) + ": ${customization.cardCornerRadiusDp.toInt()} dp", style = MaterialTheme.typography.titleSmall)
                            Slider(
                                value = customization.cardCornerRadiusDp,
                                onValueChange = { onCustomizationChange(customization.copy(cardCornerRadiusDp = it.coerceIn(4f, 36f))) },
                                valueRange = 4f..36f
                            )
                        }

                        ThemeComponentSegment.PROFILE -> {
                            ColorPickerField(
                                label = stringResource(R.string.theme_color_surface),
                                currentHex = customization.surfaceHex,
                                onColorSelected = { onCustomizationChange(customization.copy(surfaceHex = it)) }
                            )

                            ColorPickerField(
                                label = stringResource(R.string.theme_color_accent),
                                currentHex = customization.accentHex,
                                onColorSelected = { onCustomizationChange(customization.copy(accentHex = it)) }
                            )

                            ColorPickerField(
                                label = stringResource(R.string.theme_color_on_surface),
                                currentHex = customization.onSurfaceHex,
                                onColorSelected = { onCustomizationChange(customization.copy(onSurfaceHex = it)) }
                            )
                        }

                        ThemeComponentSegment.FRIENDS -> {
                            ColorPickerField(
                                label = stringResource(R.string.theme_color_surface),
                                currentHex = customization.surfaceHex,
                                onColorSelected = { onCustomizationChange(customization.copy(surfaceHex = it)) }
                            )

                            ColorPickerField(
                                label = stringResource(R.string.theme_color_secondary),
                                currentHex = customization.secondaryHex,
                                onColorSelected = { onCustomizationChange(customization.copy(secondaryHex = it)) }
                            )

                            ColorPickerField(
                                label = stringResource(R.string.theme_color_on_surface),
                                currentHex = customization.onSurfaceHex,
                                onColorSelected = { onCustomizationChange(customization.copy(onSurfaceHex = it)) }
                            )
                        }

                        ThemeComponentSegment.BACKGROUND -> {
                            Text(stringResource(R.string.theme), style = MaterialTheme.typography.titleSmall)
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    val label = when (mode) {
                                        ThemeMode.SYSTEM -> R.string.theme_system
                                        ThemeMode.LIGHT -> R.string.theme_light
                                        ThemeMode.DARK -> R.string.theme_dark
                                    }
                                    FilterChip(
                                        selected = mode == themeMode,
                                        onClick = { onThemeMode(mode) },
                                        label = { Text(stringResource(label)) }
                                    )
                                }
                            }

                            Text(stringResource(R.string.theme_background_gradient), style = MaterialTheme.typography.titleSmall)
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeColorPalettes.GRADIENTS.forEachIndexed { _, (top, mid, bot) ->
                                    val isSelected = customization.backgroundTopHex.equals(top, ignoreCase = true) &&
                                            customization.backgroundMiddleHex.equals(mid, ignoreCase = true) &&
                                            customization.backgroundBottomHex.equals(bot, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .size(width = 54.dp, height = 36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Brush.verticalGradient(listOf(top.toComposeColorOr(Color.Black), mid.toComposeColorOr(Color.Black), bot.toComposeColorOr(Color.Black))))
                                            .border(width = if (isSelected) 3.dp else 1.dp, color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, shape = RoundedCornerShape(8.dp))
                                            .clickable { onCustomizationChange(customization.copy(backgroundTopHex = top, backgroundMiddleHex = mid, backgroundBottomHex = bot)) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            ColorPickerField(
                                label = stringResource(R.string.theme_background_top),
                                currentHex = customization.backgroundTopHex,
                                onColorSelected = { onCustomizationChange(customization.copy(backgroundTopHex = it)) }
                            )
                            ColorPickerField(
                                label = stringResource(R.string.theme_background_mid),
                                currentHex = customization.backgroundMiddleHex,
                                onColorSelected = { onCustomizationChange(customization.copy(backgroundMiddleHex = it)) }
                            )
                            ColorPickerField(
                                label = stringResource(R.string.theme_background_bottom),
                                currentHex = customization.backgroundBottomHex,
                                onColorSelected = { onCustomizationChange(customization.copy(backgroundBottomHex = it)) }
                            )
                        }

                        ThemeComponentSegment.TYPOGRAPHY -> {
                            Text(stringResource(R.string.theme_font_family), style = MaterialTheme.typography.titleSmall)
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeFontFamily.entries.forEach { family ->
                                    val label = when (family) {
                                        ThemeFontFamily.DEFAULT -> R.string.theme_font_default
                                        ThemeFontFamily.SERIF -> R.string.theme_font_serif
                                        ThemeFontFamily.MONOSPACE -> R.string.theme_font_monospace
                                        ThemeFontFamily.CURSIVE -> R.string.theme_font_cursive
                                    }
                                    FilterChip(
                                        selected = customization.fontFamily == family,
                                        onClick = { onCustomizationChange(customization.copy(fontFamily = family)) },
                                        label = { Text(stringResource(label)) }
                                    )
                                }
                            }

                            Text(stringResource(R.string.theme_font_weight), style = MaterialTheme.typography.titleSmall)
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeFontWeight.entries.forEach { weight ->
                                    val label = when (weight) {
                                        ThemeFontWeight.NORMAL -> R.string.theme_weight_normal
                                        ThemeFontWeight.MEDIUM -> R.string.theme_weight_medium
                                        ThemeFontWeight.BOLD -> R.string.theme_weight_bold
                                    }
                                    FilterChip(
                                        selected = customization.fontWeight == weight,
                                        onClick = { onCustomizationChange(customization.copy(fontWeight = weight)) },
                                        label = { Text(stringResource(label)) }
                                    )
                                }
                            }

                            Text(stringResource(R.string.theme_typography_scale) + ": " + String.format(Locale.getDefault(), "%.0f%%", customization.typographyScale * 100), style = MaterialTheme.typography.titleSmall)
                            Slider(
                                value = customization.typographyScale,
                                onValueChange = { onCustomizationChange(customization.copy(typographyScale = it.coerceIn(0.85f, 1.25f))) },
                                valueRange = 0.85f..1.25f
                            )
                        }
                    }
                }
            }

            // 4. Global Presets Bar
            Surface(
                modifier = Modifier.fillMaxWidth().neumorphic(24.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.theme_preset_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            ThemePresets.Aurora to R.string.theme_preset_aurora,
                            ThemePresets.Sunset to R.string.theme_preset_sunset,
                            ThemePresets.Mint to R.string.theme_preset_mint,
                            ThemePresets.Royal to R.string.theme_preset_royal,
                            ThemePresets.Oled to R.string.theme_preset_oled,
                            ThemePresets.Amber to R.string.theme_preset_amber
                        ).forEach { (preset, labelRes) ->
                            FilterChip(
                                selected = customization.accentHex.equals(preset.accentHex, ignoreCase = true) &&
                                        customization.backgroundTopHex.equals(preset.backgroundTopHex, ignoreCase = true),
                                onClick = { onCustomizationChange(preset) },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                }
            }

            // 5. Actions Bar
            Surface(
                modifier = Modifier.fillMaxWidth().neumorphic(24.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onCustomizationChange(ThemePresets.Aurora) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.theme_reset_default))
                    }
                    Button(
                        onClick = { writeThemeLauncher.launch("tunertone-theme.json") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.theme_export))
                    }
                    Button(
                        onClick = { importThemeLauncher.launch(arrayOf("application/json", "text/plain")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.theme_import))
                    }
                    Text(
                        stringResource(R.string.theme_share_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun ColorPickerField(
    label: String,
    currentHex: String,
    onColorSelected: (String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    Surface(
        onClick = { showDialog = true },
        modifier = Modifier
            .fillMaxWidth()
            .neumorphic(14.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    currentHex.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(currentHex.toComposeColorOr(Color.Transparent))
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            shape = CircleShape
                        )
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                ) {
                    Text(
                        stringResource(R.string.theme_pick_color),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showDialog) {
        ColorWheelDialog(
            title = label,
            currentHex = currentHex,
            onColorSelected = onColorSelected,
            onDismiss = { showDialog = false }
        )
    }
}

@Composable
fun ColorWheelDialog(
    title: String,
    currentHex: String,
    onColorSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var workingHex by remember(currentHex) { mutableStateOf(currentHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ColorWheelPicker(
                    currentHex = workingHex,
                    onColorSelected = { newHex ->
                        workingHex = newHex
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onColorSelected(workingHex)
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun ColorWheelPicker(
    currentHex: String,
    onColorSelected: (String) -> Unit
) {
    val initialColor = currentHex.toComposeColorOr(Color.Cyan)
    val hsvArray = remember(currentHex) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(initialColor.toArgb(), hsv)
        hsv
    }
    var hue by remember(currentHex) { mutableFloatStateOf(hsvArray[0]) }
    var saturation by remember(currentHex) { mutableFloatStateOf(hsvArray[1]) }
    var brightness by remember(currentHex) { mutableFloatStateOf(hsvArray[2]) }
    var savedSwatches by remember {
        mutableStateOf(listOf("#43D9FF", "#FF8A65", "#78FFD6", "#C084FC", "#F59E0B", "#FFFFFF"))
    }

    fun updateColor(h: Float, s: Float, v: Float) {
        hue = h.coerceIn(0f, 360f)
        saturation = s.coerceIn(0f, 1f)
        brightness = v.coerceIn(0f, 1f)
        val colorInt = android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, brightness))
        val hex = "#%06X".format(Locale.US, 0xFFFFFF and colorInt)
        onColorSelected(hex)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .neumorphic(18.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Color Wheel Canvas
                Box(
                    modifier = Modifier
                        .size(170.dp)
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(160.dp)
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val centerX = size.width / 2f
                                    val centerY = size.height / 2f
                                    val dx = offset.x - centerX
                                    val dy = offset.y - centerY
                                    val radius = size.width / 2f
                                    val dist = kotlin.math.hypot(dx, dy)
                                    val newSat = (dist / radius).coerceIn(0f, 1f)
                                    val rad = kotlin.math.atan2(dy, dx)
                                    val deg = (Math.toDegrees(rad.toDouble()).toFloat() + 360f) % 360f
                                    updateColor(deg, newSat, brightness)
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    val offset = change.position
                                    val centerX = size.width / 2f
                                    val centerY = size.height / 2f
                                    val dx = offset.x - centerX
                                    val dy = offset.y - centerY
                                    val radius = size.width / 2f
                                    val dist = kotlin.math.hypot(dx, dy)
                                    val newSat = (dist / radius).coerceIn(0f, 1f)
                                    val rad = kotlin.math.atan2(dy, dx)
                                    val deg = (Math.toDegrees(rad.toDouble()).toFloat() + 360f) % 360f
                                    updateColor(deg, newSat, brightness)
                                }
                            }
                    ) {
                        val radius = size.width / 2f
                        val centerOffset = Offset(radius, radius)
                        val sweepColors = listOf(
                            Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                        )
                        drawCircle(
                            brush = Brush.sweepGradient(sweepColors, center = centerOffset),
                            radius = radius
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color.White, Color.Transparent),
                                center = centerOffset,
                                radius = radius
                            ),
                            radius = radius
                        )
                        if (brightness < 1.0f) {
                            drawCircle(
                                color = Color.Black.copy(alpha = 1.0f - brightness),
                                radius = radius
                            )
                        }

                        val selectorAngleRad = Math.toRadians(hue.toDouble()).toFloat()
                        val selectorDist = saturation * radius
                        val thumbX = radius + selectorDist * kotlin.math.cos(selectorAngleRad)
                        val thumbY = radius + selectorDist * kotlin.math.sin(selectorAngleRad)

                        drawCircle(
                            color = Color.Black.copy(alpha = 0.4f),
                            radius = 12.dp.toPx(),
                            center = Offset(thumbX, thumbY)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 10.dp.toPx(),
                            center = Offset(thumbX, thumbY),
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawCircle(
                            color = Color.hsv(hue, saturation, brightness),
                            radius = 7.dp.toPx(),
                            center = Offset(thumbX, thumbY)
                        )
                    }
                }

                // Vertical Brightness Bar
                Column(
                    modifier = Modifier
                        .height(160.dp)
                        .width(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(18.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.hsv(hue, saturation, 1.0f),
                                        Color.Black
                                    )
                                )
                            )
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val newV = (1.0f - (offset.y / size.height)).coerceIn(0f, 1f)
                                    updateColor(hue, saturation, newV)
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    val newV = (1.0f - (change.position.y / size.height)).coerceIn(0f, 1f)
                                    updateColor(hue, saturation, newV)
                                }
                            },
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val pointerYRatio = (1.0f - brightness).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .offset(y = (150.dp * pointerYRatio))
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color.White)
                                .border(1.dp, Color.Black.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
                        )
                    }
                }
            }

            // Hex Display Badge
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF1E2638),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        currentHex.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(currentHex.toComposeColorOr(Color.Transparent))
                            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                    )
                }
            }

            // Quick Swatches Bar (+ Add Swatch Button)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        val currentUpper = currentHex.uppercase()
                        if (currentUpper !in savedSwatches) {
                            savedSwatches = listOf(currentUpper) + savedSwatches.take(7)
                        }
                    },
                    modifier = Modifier.size(36.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("＋", fontSize = 18.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }

                savedSwatches.forEach { hex ->
                    val color = hex.toComposeColorOr(Color.Gray)
                    val isSelected = currentHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(color)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                onColorSelected(hex)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Text(
                                "✓",
                                color = if (color.luminance() > 0.5f) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorPickerSection(
    colors: List<String> = ThemeColorPalettes.SPECTRUM_BASE_COLORS,
    currentHex: String,
    onColorSelected: (String) -> Unit
) {
    ColorWheelPicker(currentHex = currentHex, onColorSelected = onColorSelected)
}

@Composable
fun FriendsPage(
    state: MusicUiState,
    viewModel: MusicViewModel,
    photoUri: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("dummy_profile", Context.MODE_PRIVATE)
    }
    val myName = SupabaseAuth.cachedName(context).ifBlank { stringResource(R.string.profile_name) }
    val myStatus = preferences.getString("status", "").orEmpty().ifBlank { stringResource(R.string.friend_not_listening) }
    val listeningNow = if (state.currentTrackId != null && state.isPlaying) {
        val currentTrack = state.tracks.firstOrNull { it.id == state.currentTrackId }
        if (currentTrack != null) stringResource(R.string.friend_listening, currentTrack.title, currentTrack.artist)
        else stringResource(R.string.friend_not_listening)
    } else {
        stringResource(R.string.friend_not_listening)
    }
    val friends = remember(myName, myStatus, listeningNow) {
        listOf(
            FriendEntry(myName, myStatus, listeningNow, ""),
            FriendEntry("Alya", "Menikmati musik", "Lagu contoh — Artis contoh", "A"),
            FriendEntry("Bima", "Sedang santai", "Tidak sedang memutar lagu", "B")
        )
    }
    var selected by remember { mutableStateOf<FriendEntry?>(null) }
    var joinPayload by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> showScanner = granted }
    val openShareRoom: () -> Unit = {
        if (state.sharedSession.role != SharedSessionRole.HOST) {
            if (state.sharedSession.role == SharedSessionRole.GUEST) viewModel.stopSharedSession()
            viewModel.startSharedSession()
        }
        showQr = true
    }

    selected?.let { friend ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(friend.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(friend.status, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        friend.listening,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    selected = null
                    openShareRoom()
                }) { Text(stringResource(R.string.invite_to_listen)) }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text(stringResource(R.string.close)) } }
        )
    }

    if (showQr && state.sharedSession.qrPayload.isNotBlank()) {
        val bitmap = remember(state.sharedSession.qrPayload) {
            createQrBitmap(state.sharedSession.qrPayload, 720)
        }
        AlertDialog(
            onDismissRequest = { showQr = false },
            title = { Text(stringResource(R.string.share_room)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(bitmap = bitmap.asImageBitmap(), contentDescription = stringResource(R.string.share_room), modifier = Modifier.size(260.dp))
                    Text(stringResource(R.string.room_code, state.sharedSession.roomCode), style = MaterialTheme.typography.titleMedium)
                    Text(state.sharedSession.hostAddress, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showQr = false }) { Text(stringResource(R.string.close)) } }
        )
    }

    if (showScanner) {
        AlertDialog(
            onDismissRequest = { showScanner = false },
            title = { Text(stringResource(R.string.scan_room_qr)) },
            text = {
                QrScanner(modifier = Modifier.fillMaxWidth().height(360.dp)) { payload ->
                    showScanner = false
                    viewModel.joinSharedSession(payload)
                }
            },
            confirmButton = { TextButton(onClick = { showScanner = false }) { Text(stringResource(R.string.close)) } }
        )
    }

    if (showJoinDialog) {
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text(stringResource(R.string.join_room)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (granted) showScanner = true else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.scan_room_qr))
                    }
                    OutlinedTextField(
                        value = joinPayload,
                        onValueChange = { joinPayload = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.room_payload)) }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.joinSharedSession(joinPayload)
                    showJoinDialog = false
                }, enabled = joinPayload.isNotBlank()) { Text(stringResource(R.string.join_room)) }
            },
            dismissButton = { TextButton(onClick = { showJoinDialog = false }) { Text(stringResource(R.string.close)) } }
        )
    }

    val notListeningText = stringResource(R.string.friend_not_listening)
    val joinRoomDesc = stringResource(R.string.join_room)
    val shareRoomDesc = stringResource(R.string.share_room)
    val cardRadius = LocalThemeRuntimeTokens.current.cardCornerRadius
    val cardShape = RoundedCornerShape(cardRadius)

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                stringResource(R.string.friends_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = { showJoinDialog = true },
                modifier = Modifier
                    .size(40.dp)
                    .neumorphic(14.dp)
                    .semantics { contentDescription = joinRoomDesc },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Radar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Surface(
                onClick = openShareRoom,
                modifier = Modifier
                    .size(40.dp)
                    .neumorphic(14.dp)
                    .semantics { contentDescription = shareRoomDesc },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (state.sharedSession.role != SharedSessionRole.NONE) {
            Surface(
                modifier = Modifier.fillMaxWidth().neumorphic(cardRadius),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val roleText = if (state.sharedSession.role == SharedSessionRole.HOST) {
                        stringResource(R.string.host_room)
                    } else {
                        stringResource(R.string.guest_room)
                    }
                    Text(roleText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.room_code, state.sharedSession.roomCode), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.connected_peers, state.sharedSession.connectedPeers), style = MaterialTheme.typography.bodySmall)
                    if (state.sharedSession.role == SharedSessionRole.HOST) {
                        OutlinedButton(onClick = { showQr = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.show_room_qr))
                        }
                    }
                    OutlinedButton(onClick = viewModel::stopSharedSession, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.leave_room))
                    }
                }
            }
        }

        friends.forEachIndexed { index, friend ->
            val isActivelyListening = friend.listening != notListeningText
            Surface(
                modifier = Modifier.fillMaxWidth().neumorphic(cardRadius),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surface,
                onClick = { selected = friend }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (index == 0) {
                        ProfileAvatar(photoUri, Modifier.size(48.dp))
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ) {
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    friend.photoLabel,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            friend.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            friend.status,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = if (isActivelyListening) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                },
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                friend.listening,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isActivelyListening) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

private fun createQrBitmap(payload: String, size: Int): android.graphics.Bitmap {
    val matrix = MultiFormatWriter().encode(payload, BarcodeFormat.QR_CODE, size, size)
    val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
    for (y in 0 until size) {
        for (x in 0 until size) bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    }
    return bitmap
}

@Composable
private fun QrScanner(modifier: Modifier, onPayload: (String) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    AndroidView(modifier = modifier, factory = { context ->
        val previewView = PreviewView(context)
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
            val scanner = BarcodeScanning.getClient()
            var handled = false
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(ContextCompat.getMainExecutor(context)) { imageProxy ->
                val mediaImage = imageProxy.image
                if (!handled && mediaImage != null) {
                    val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                    scanner.process(image).addOnSuccessListener { barcodes ->
                        barcodes.firstOrNull()?.rawValue?.takeIf { it.startsWith("tttone://listen") }?.let { payload ->
                            handled = true
                            onPayload(payload)
                        }
                    }.addOnCompleteListener { imageProxy.close() }
                } else {
                    imageProxy.close()
                }
            }
            runCatching {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }
        }, ContextCompat.getMainExecutor(context))
        previewView
    })
}

@Composable
fun MetadataAutoFixDialog(
    state: MusicUiState,
    onStartScan: (MetadataScanOptions) -> Unit,
    onToggleProposal: (Int) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onApplyFixes: () -> Unit,
    onDismiss: () -> Unit
) {
    var includeOnline by remember { mutableStateOf(true) }
    var fixTitle by remember { mutableStateOf(true) }
    var fixArtist by remember { mutableStateOf(true) }
    var fixAlbum by remember { mutableStateOf(true) }
    var fixYear by remember { mutableStateOf(true) }
    var fixGenre by remember { mutableStateOf(true) }
    var fixArtwork by remember { mutableStateOf(false) }
    var renameFilesOnApply by remember { mutableStateOf(false) }
    val selectedOptions = MetadataScanOptions(
        includeOnline = includeOnline,
        fixTitle = fixTitle,
        fixArtist = fixArtist,
        fixAlbum = includeOnline && fixAlbum,
        fixYear = includeOnline && fixYear,
        fixGenre = includeOnline && fixGenre,
        fixArtwork = includeOnline && fixArtwork,
        renameFilesOnApply = renameFilesOnApply
    )
    val hasAnyFixEnabled = selectedOptions.hasAnyFixEnabled()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize(),
            color = Color.Transparent
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tunerBackground())
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("‹", fontSize = 32.sp) }
                    Text(
                        stringResource(R.string.metadata_autofix_dialog_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(12.dp))

                when {
                    state.isScanningMetadata -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .neumorphic(24.dp),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    stringResource(
                                        R.string.metadata_autofix_scanning,
                                        state.metadataScanProgress,
                                        state.metadataScanTotal
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    stringResource(
                                        R.string.metadata_autofix_scanning_current,
                                        state.metadataScanCurrentTrack
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    state.isApplyingMetadataFixes -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .neumorphic(24.dp),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    stringResource(
                                        R.string.metadata_autofix_applying,
                                        state.metadataApplyProgress,
                                        state.metadataApplyTotal
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    state.metadataProposals.isEmpty() -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .neumorphic(24.dp),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    stringResource(R.string.metadata_autofix_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    stringResource(R.string.metadata_autofix_source_section),
                                    modifier = Modifier.fillMaxWidth(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Surface(
                                    modifier = Modifier.fillMaxWidth().neumorphic(18.dp),
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            stringResource(R.string.metadata_autofix_include_online),
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Switch(
                                            checked = includeOnline,
                                            onCheckedChange = { includeOnline = it }
                                        )
                                    }
                                }
                                Text(
                                    stringResource(R.string.metadata_autofix_options_section),
                                    modifier = Modifier.fillMaxWidth(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Surface(
                                    modifier = Modifier.fillMaxWidth().neumorphic(18.dp),
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                    ) {
                                        MetadataOptionSwitchRow(
                                            label = stringResource(R.string.metadata_autofix_fix_title),
                                            checked = fixTitle,
                                            onCheckedChange = { fixTitle = it }
                                        )
                                        MetadataOptionSwitchRow(
                                            label = stringResource(R.string.metadata_autofix_fix_artist),
                                            checked = fixArtist,
                                            onCheckedChange = { fixArtist = it }
                                        )
                                        MetadataOptionSwitchRow(
                                            label = stringResource(R.string.metadata_autofix_fix_album),
                                            checked = fixAlbum,
                                            enabled = includeOnline,
                                            onCheckedChange = { fixAlbum = it }
                                        )
                                        MetadataOptionSwitchRow(
                                            label = stringResource(R.string.metadata_autofix_fix_year),
                                            checked = fixYear,
                                            enabled = includeOnline,
                                            onCheckedChange = { fixYear = it }
                                        )
                                        MetadataOptionSwitchRow(
                                            label = stringResource(R.string.metadata_autofix_fix_genre),
                                            checked = fixGenre,
                                            enabled = includeOnline,
                                            onCheckedChange = { fixGenre = it }
                                        )
                                        MetadataOptionSwitchRow(
                                            label = stringResource(R.string.metadata_autofix_fix_artwork),
                                            checked = fixArtwork,
                                            enabled = includeOnline,
                                            onCheckedChange = { fixArtwork = it }
                                        )
                                        MetadataOptionSwitchRow(
                                            label = stringResource(R.string.metadata_autofix_rename_files),
                                            checked = renameFilesOnApply,
                                            onCheckedChange = { renameFilesOnApply = it }
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        onStartScan(selectedOptions)
                                    },
                                    enabled = hasAnyFixEnabled,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Text(stringResource(R.string.metadata_autofix_start_scan))
                                }
                            }
                        }
                    }

                    else -> {
                        val proposalsWithChanges = state.metadataProposals.withIndex()
                            .filter { it.value.hasChanges }
                        val selectedCount = proposalsWithChanges.count { it.value.isSelected }
                        val allSelected = selectedCount == proposalsWithChanges.size

                        if (proposalsWithChanges.isEmpty()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .neumorphic(24.dp),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        stringResource(R.string.metadata_autofix_no_changes),
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Button(
                                        onClick = {
                                            onStartScan(selectedOptions)
                                        },
                                        enabled = hasAnyFixEnabled,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp),
                                        shape = MaterialTheme.shapes.medium
                                    ) {
                                        Text(stringResource(R.string.metadata_autofix_start_scan))
                                    }
                                }
                            }
                        } else {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .neumorphic(24.dp),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${proposalsWithChanges.size} metadata siap diperbarui",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        TextButton(onClick = { onSelectAll(!allSelected) }) {
                                            Text(
                                                if (allSelected) {
                                                    stringResource(R.string.metadata_autofix_deselect_all)
                                                } else {
                                                    stringResource(R.string.metadata_autofix_select_all)
                                                }
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))

                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 360.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        itemsIndexed(proposalsWithChanges) { _, indexedProposal ->
                                            ProposalItemCard(
                                                proposal = indexedProposal.value,
                                                onToggle = { onToggleProposal(indexedProposal.index) }
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(12.dp))
                                    Button(
                                        onClick = onApplyFixes,
                                        enabled = selectedCount > 0,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp),
                                        shape = MaterialTheme.shapes.medium
                                    ) {
                                        Text(
                                            stringResource(
                                                R.string.metadata_autofix_apply_button,
                                                selectedCount
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataOptionSwitchRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun ProposalItemCard(
    proposal: MetadataFixProposal,
    onToggle: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().neumorphic(18.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        onClick = onToggle
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Checkbox(
                checked = proposal.isSelected,
                onCheckedChange = { onToggle() }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    proposal.track.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                if (proposal.proposedTitle != proposal.track.title) {
                    Text(
                        "Judul: ${proposal.track.title} ➔ ${proposal.proposedTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (proposal.proposedArtist != proposal.track.artist) {
                    Text(
                        "Artis: ${proposal.track.artist} ➔ ${proposal.proposedArtist}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (proposal.proposedAlbum != proposal.track.album) {
                    Text(
                        "Album: ${proposal.track.album} ➔ ${proposal.proposedAlbum}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (proposal.proposedYear > 0 && proposal.proposedYear != proposal.track.year) {
                    Text(
                        "Tahun: ${if (proposal.track.year > 0) proposal.track.year else "-"} ➔ ${proposal.proposedYear}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (proposal.proposedArtworkUri != null && proposal.track.artworkUri == null) {
                    Text(
                        if (!proposal.proposedArtworkLabel.isNullOrBlank()) {
                            "★ Sampul disesuaikan: ${proposal.proposedArtworkLabel}"
                        } else {
                            "★ Sampul album baru ditemukan"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    }
}

@Composable
fun UpdateDialog(
    state: MusicUiState,
    onDismiss: () -> Unit,
    onCheckAgain: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onInstallApk: (java.io.File) -> Unit,
    onOpenSettings: () -> Unit
) {
    if (!state.showUpdateDialog) return

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when (state.updateStatus) {
                    is UpdateStatus.UpdateAvailable -> stringResource(R.string.update_available_title)
                    is UpdateStatus.Downloading -> stringResource(R.string.update_check_title)
                    is UpdateStatus.ReadyToInstall -> stringResource(R.string.update_install_now)
                    is UpdateStatus.PermissionRequired -> stringResource(R.string.update_permission_required)
                    is UpdateStatus.Error -> stringResource(R.string.update_check_title)
                    is UpdateStatus.NoUpdateAvailable -> stringResource(R.string.update_check_title)
                    is UpdateStatus.Checking -> stringResource(R.string.update_checking)
                    UpdateStatus.Idle -> stringResource(R.string.update_check_title)
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (val status = state.updateStatus) {
                    UpdateStatus.Idle, UpdateStatus.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 16.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Text(stringResource(R.string.update_checking))
                        }
                    }

                    is UpdateStatus.NoUpdateAvailable -> {
                        Text(stringResource(R.string.update_no_updates, status.currentVersion))
                    }

                    is UpdateStatus.UpdateAvailable -> {
                        val release = status.releaseInfo
                        Text(
                            stringResource(R.string.update_current_version, status.currentVersion),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            stringResource(R.string.update_new_version, release.versionName),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (release.fileSize > 0) {
                            val sizeMb = String.format(java.util.Locale.getDefault(), "%.1f MB", release.fileSize / (1024.0 * 1024.0))
                            Text(
                                stringResource(R.string.update_file_size, sizeMb),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is UpdateStatus.Downloading -> {
                        Text(stringResource(R.string.update_downloading, status.progressPercent))
                        LinearProgressIndicator(
                            progress = { status.progressPercent / 100f },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                        )
                        if (status.totalBytes > 0) {
                            val downloadedMb = String.format(java.util.Locale.getDefault(), "%.1f", status.downloadedBytes / (1024.0 * 1024.0))
                            val totalMb = String.format(java.util.Locale.getDefault(), "%.1f MB", status.totalBytes / (1024.0 * 1024.0))
                            Text(
                                "$downloadedMb / $totalMb",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is UpdateStatus.ReadyToInstall -> {
                        Text(stringResource(R.string.update_ready_to_install, status.releaseInfo.versionName))
                    }

                    is UpdateStatus.PermissionRequired -> {
                        Text(
                            stringResource(R.string.update_permission_msg),
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    is UpdateStatus.Error -> {
                        Text(
                            status.message,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (val status = state.updateStatus) {
                is UpdateStatus.UpdateAvailable -> {
                    Button(onClick = onDownloadAndInstall) {
                        Text(stringResource(R.string.update_download_install))
                    }
                }
                is UpdateStatus.ReadyToInstall -> {
                    Button(onClick = { onInstallApk(status.apkFile) }) {
                        Text(stringResource(R.string.update_install_now))
                    }
                }
                is UpdateStatus.PermissionRequired -> {
                    Button(onClick = onOpenSettings) {
                        Text(stringResource(R.string.update_open_settings))
                    }
                }
                is UpdateStatus.Error -> {
                    Button(onClick = onCheckAgain) {
                        Text(stringResource(R.string.retry))
                    }
                }
                else -> {}
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
