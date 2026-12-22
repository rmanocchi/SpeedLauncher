package com.exemplo.speedlauncher

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val pedirBasicas = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { pedirBackground() }

    private val pedirBg = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { pedirOverlay() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        pedirBasicas.launch(perms.toTypedArray())
    }

    private fun pedirBackground() {
        if (Build.VERSION.SDK_INT >= 29) {
            pedirBg.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else {
            pedirOverlay()
        }
    }

    private fun pedirOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }
        ContextCompat.startForegroundService(this, Intent(this, SpeedService::class.java))
    }
}
