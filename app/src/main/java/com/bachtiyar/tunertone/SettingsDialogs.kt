package com.bachtiyar.tunertone

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.BufferedReader
import java.io.InputStreamReader

private data class FriendEntry(
    val name: String,
    val status: String,
    val listening: String,
    val photoLabel: String
)

@Composable
fun SettingsPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Scaffold(
        modifier = Modifier.background(tunerBackground()),
        containerColor = Color.Transparent
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹", fontSize = 32.sp) }
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun SettingsDestination(symbol: String, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().neumorphic(24.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)) {
                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                    Text(symbol, color = MaterialTheme.colorScheme.primary, fontSize = 23.sp)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
fun ProfileDialog(
    currentTrack: AudioTrack?, isPlaying: Boolean,
    photoUri: String?, onPhotoChanged: (String) -> Unit,
    onAudio: () -> Unit,
    playerSwipeEnabled: Boolean,
    onPlayerSwipeEnabled: (Boolean) -> Unit,
    playerMode: PlayerMode,
    onPlayerMode: (PlayerMode) -> Unit,
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    themeCustomization: ThemeCustomization,
    onThemeCustomization: (ThemeCustomization) -> Unit,
    onExportTheme: () -> String,
    onImportTheme: (String) -> ThemeImportResult
) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("dummy_profile", Context.MODE_PRIVATE)
    }
    var name by remember { mutableStateOf(preferences.getString("name", "").orEmpty()) }
    var status by remember { mutableStateOf(preferences.getString("status", "").orEmpty()) }
    var isPrivate by remember { mutableStateOf(preferences.getBoolean("privacy_private_profile", false)) }
    var hideListening by remember { mutableStateOf(preferences.getBoolean("privacy_hide_listening", false)) }
    var photoError by remember { mutableStateOf(false) }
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
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.nav_profile),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().neumorphic(24.dp)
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
        if (photoError) Text(stringResource(R.string.profile_photo_error), color = MaterialTheme.colorScheme.error)
        Surface(
            modifier = Modifier.fillMaxWidth().neumorphic(24.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.your_listening), fontWeight = FontWeight.SemiBold)
                Text(
                    if (currentTrack != null && isPlaying && !hideListening) {
                        stringResource(R.string.friend_listening, currentTrack.title, currentTrack.artist)
                    } else if (hideListening) {
                        stringResource(R.string.profile_listening_hidden)
                    } else {
                        stringResource(R.string.friend_not_listening)
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth().neumorphic(24.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.profile_edit_card), modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { photoPicker.launch(arrayOf("image/*")) }) {
                        Text(stringResource(R.string.profile_choose_photo))
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(40)
                        preferences.edit().putString("name", name).apply()
                    },
                    label = { Text(stringResource(R.string.profile_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = status,
                    onValueChange = {
                        status = it.take(140)
                        preferences.edit().putString("status", status).apply()
                    },
                    label = { Text(stringResource(R.string.profile_status)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth().neumorphic(24.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.profile_privacy_settings), fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.profile_private_mode), modifier = Modifier.weight(1f))
                    Switch(checked = isPrivate, onCheckedChange = {
                        isPrivate = it
                        preferences.edit().putBoolean("privacy_private_profile", it).apply()
                    })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.profile_hide_listening), modifier = Modifier.weight(1f))
                    Switch(checked = hideListening, onCheckedChange = {
                        hideListening = it
                        preferences.edit().putBoolean("privacy_hide_listening", it).apply()
                    })
                }
            }
        }
        SettingsDestination(
            symbol = "≋",
            title = stringResource(R.string.profile_music_settings),
            subtitle = stringResource(R.string.profile_music_settings_subtitle),
            onClick = onAudio
        )
        Surface(
            modifier = Modifier.fillMaxWidth().neumorphic(24.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.profile_appearance_settings), fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.player_swipe_setting), style = MaterialTheme.typography.titleSmall)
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
                        listOf(PlayerMode.TURNTABLE, PlayerMode.SWIPE, PlayerMode.SPECTRUM).forEach { mode ->
                            val label = when (mode) {
                                PlayerMode.TURNTABLE -> R.string.player_mode_turntable
                                PlayerMode.SWIPE -> R.string.player_mode_swipe
                                PlayerMode.SPECTRUM -> R.string.player_mode_spectrum
                            }
                            FilterChip(
                                selected = mode == playerMode,
                                onClick = { onPlayerMode(mode) },
                                label = { Text(stringResource(label)) }
                            )
                        }
                    }
                }
                Text(stringResource(R.string.theme), style = MaterialTheme.typography.titleSmall)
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
                Text(stringResource(R.string.theme_typography_scale), style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = themeCustomization.typographyScale,
                    onValueChange = {
                        onThemeCustomization(themeCustomization.copy(typographyScale = it.coerceIn(0.85f, 1.25f)))
                    },
                    valueRange = 0.85f..1.25f
                )
                Text(
                    stringResource(R.string.theme_shape_scale),
                    style = MaterialTheme.typography.titleSmall
                )
                Slider(
                    value = themeCustomization.shapeScale,
                    onValueChange = {
                        onThemeCustomization(themeCustomization.copy(shapeScale = it.coerceIn(0.8f, 1.35f)))
                    },
                    valueRange = 0.8f..1.35f
                )
                Text(
                    stringResource(R.string.theme_shadow_strength),
                    style = MaterialTheme.typography.titleSmall
                )
                Slider(
                    value = themeCustomization.shadowStrength,
                    onValueChange = {
                        onThemeCustomization(themeCustomization.copy(shadowStrength = it.coerceIn(0.2f, 1.4f)))
                    },
                    valueRange = 0.2f..1.4f
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = themeCustomization.accentHex.equals("#43D9FF", ignoreCase = true),
                        onClick = {
                            onThemeCustomization(
                                themeCustomization.copy(
                                    accentHex = "#43D9FF",
                                    backgroundTopHex = "#102849",
                                    backgroundMiddleHex = "#141B3A",
                                    backgroundBottomHex = "#29183F"
                                )
                            )
                        },
                        label = { Text(stringResource(R.string.theme_preset_aurora)) }
                    )
                    FilterChip(
                        selected = themeCustomization.accentHex.equals("#FF8A65", ignoreCase = true),
                        onClick = {
                            onThemeCustomization(
                                themeCustomization.copy(
                                    accentHex = "#FF8A65",
                                    backgroundTopHex = "#3A1C17",
                                    backgroundMiddleHex = "#2A1216",
                                    backgroundBottomHex = "#1A1025"
                                )
                            )
                        },
                        label = { Text(stringResource(R.string.theme_preset_sunset)) }
                    )
                    FilterChip(
                        selected = themeCustomization.accentHex.equals("#78FFD6", ignoreCase = true),
                        onClick = {
                            onThemeCustomization(
                                themeCustomization.copy(
                                    accentHex = "#78FFD6",
                                    backgroundTopHex = "#122A2B",
                                    backgroundMiddleHex = "#0F1F2B",
                                    backgroundBottomHex = "#1A1433"
                                )
                            )
                        },
                        label = { Text(stringResource(R.string.theme_preset_mint)) }
                    )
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
        Text(
            stringResource(R.string.dummy_profile_notice),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
fun FriendsPage(currentTrack: AudioTrack?, isPlaying: Boolean, photoUri: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("dummy_profile", Context.MODE_PRIVATE)
    }
    val myName = preferences.getString("name", "").orEmpty().ifBlank { stringResource(R.string.profile_name) }
    val myStatus = preferences.getString("status", "").orEmpty().ifBlank { stringResource(R.string.friend_not_listening) }
    val listeningNow = if (currentTrack != null && isPlaying) {
        stringResource(R.string.friend_listening, currentTrack.title, currentTrack.artist)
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
    selected?.let { friend ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(friend.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(friend.status, style = MaterialTheme.typography.bodyMedium)
                    Text(friend.listening, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text(stringResource(R.string.close)) } }
        )
    }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.friends_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        friends.forEachIndexed { index, friend ->
            Surface(
                modifier = Modifier.fillMaxWidth().neumorphic(24.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                onClick = { selected = friend }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (index == 0) {
                        ProfileAvatar(photoUri, Modifier.size(48.dp))
                    } else {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)) {
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                Text(friend.photoLabel, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(friend.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(friend.status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(friend.listening, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
