package com.example.autoreply

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.autoreply.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnOverlay.setOnClickListener {
            requestOverlayPermission()
        }

        binding.btnAccessibility.setOnClickListener {
            openAccessibilitySettings()
        }

        updateStatus()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAccessibility = isAccessibilityServiceEnabled()

        when {
            hasOverlay && hasAccessibility -> {
                binding.statusText.text = getString(R.string.status_ready)
                binding.btnOverlay.isEnabled = false
                binding.btnOverlay.text = "Overlay ✓ Granted"
                binding.btnAccessibility.isEnabled = false
                binding.btnAccessibility.text = "Accessibility ✓ Enabled"
            }
            else -> {
                binding.statusText.text = getString(R.string.status_need_permissions)
                binding.btnOverlay.isEnabled = !hasOverlay
                binding.btnOverlay.text = if (hasOverlay) "Overlay ✓ Granted" else getString(R.string.enable_overlay)
                binding.btnAccessibility.isEnabled = !hasAccessibility
                binding.btnAccessibility.text = if (hasAccessibility) "Accessibility ✓ Enabled" else getString(R.string.enable_accessibility)
            }
        }
    }

    private fun requestOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            Toast.makeText(this, "Please allow display over other apps", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "Overlay already granted", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openAccessibilitySettings() {
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
            Toast.makeText(
                this,
                "Find \"AI Auto Reply Service\" and turn it ON",
                Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Could not open Accessibility settings", Toast.LENGTH_SHORT).show()
        }
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        for (service in enabledServices) {
            if (service.resolveInfo.serviceInfo.packageName == packageName) {
                return true
            }
        }
        return false
    }
}
