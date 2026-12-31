package com.bachtiyar.tunertone

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider

class MainActivity : ComponentActivity() {
    private lateinit var musicViewModel: MusicViewModel
    private var lastKnownPermission: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        setTheme(R.style.Theme_TunerTone)
        super.onCreate(savedInstanceState)
        musicViewModel = ViewModelProvider(this)[MusicViewModel::class.java]
        handlePlayIntent(intent)
        setContent {
            val permission = audioPermission()
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                lastKnownPermission = granted
                if (granted) musicViewModel.loadLibrary()
                else musicViewModel.onLibraryPermissionDenied()
            }
            val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    musicViewModel.refreshAudioRoute()
                    musicViewModel.saveBluetoothEqualizerProfile()
                } else {
                    musicViewModel.onBluetoothPermissionDenied()
                }
            }

            MusicScreen(
                viewModel = musicViewModel,
                onRequestLibraryPermission = {
                    permissionLauncher.launch(permission)
                },
                initiallyHasPermission = permissionGranted(permission),
                onSaveBluetoothPreset = {
                    val bluetoothPermission = Manifest.permission.BLUETOOTH_CONNECT
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        !permissionGranted(bluetoothPermission)
                    ) {
                        bluetoothPermissionLauncher.launch(bluetoothPermission)
                    } else {
                        musicViewModel.refreshAudioRoute()
                        musicViewModel.saveBluetoothEqualizerProfile()
                    }
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handlePlayIntent(intent)
    }

    private fun handlePlayIntent(intent: Intent?) {
        if (intent == null) return
        val uri = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM) as? android.net.Uri
            }
            else -> null
        } ?: return
        musicViewModel.playExternalAudio(uri)
    }

    override fun onResume() {
        super.onResume()
        if (!::musicViewModel.isInitialized) return
        val granted = permissionGranted(audioPermission())
        if (lastKnownPermission != granted) {
            lastKnownPermission = granted
            if (granted) musicViewModel.loadLibrary()
            else musicViewModel.onLibraryPermissionDenied()
        }
    }

    private fun audioPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private fun permissionGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
}
