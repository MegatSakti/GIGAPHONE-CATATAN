package com.megatsakti.gigaphonebridge

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private lateinit var tokenInput: EditText
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BridgeNotifications.createChannels(this)
        requestNotificationPermissionIfNeeded()

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 36, 32, 24)
        }
        content.addView(TextView(this).apply {
            text = "GigaPhone Bridge"
            textSize = 24f
        })
        content.addView(TextView(this).apply {
            text = "Bridge hanya memproses notifikasi SeaBank. Masukkan token dari Pengaturan GigaPhone. PIN, password, OTP, dan isi notifikasi mentah tidak disimpan."
            textSize = 15f
            setPadding(0, 20, 0, 16)
        })

        tokenInput = EditText(this).apply {
            hint = "Token perangkat GigaPhone"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }
        content.addView(tokenInput, matchWidth())

        val saveTokenButton = Button(this).apply {
            text = "Simpan Token Aman"
            setOnClickListener { saveToken() }
        }
        content.addView(saveTokenButton, matchWidth())

        val permissionButton = Button(this).apply {
            text = "Aktifkan Akses Notifikasi SeaBank"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
        content.addView(permissionButton, matchWidth())

        statusText = TextView(this).apply {
            textSize = 14f
            setPadding(0, 12, 0, 0)
        }
        content.addView(statusText, matchWidth())
        setContentView(content)

        try {
            statusText.text = if (!DeviceTokenStore(this).getToken().isNullOrBlank()) {
                "Token perangkat tersimpan dengan enkripsi Android Keystore."
            } else {
                "Pasangkan perangkat menggunakan token dari GigaPhone."
            }
        } catch (error: Exception) {
            statusText.text = "Penyimpanan aman tidak tersedia: ${error.message ?: "kesalahan Android Keystore"}"
        }
    }

    private fun saveToken() {
        val token = tokenInput.text.toString().trim()
        if (!Regex("^gp_[0-9a-fA-F]{64}$").matches(token)) {
            statusText.text = "Token tidak valid. Salin token perangkat dari GigaPhone."
            return
        }
        try {
            DeviceTokenStore(this).saveToken(token)
            tokenInput.text.clear()
            statusText.text = "Token tersimpan aman di Android Keystore."
            BridgeUploadWorker.schedulePeriodic(this)
            BridgeUploadWorker.enqueuePending(this)
        } catch (error: Exception) {
            statusText.text = "Gagal menyimpan token dengan aman: ${error.message ?: "kesalahan penyimpanan"}"
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS &&
            (grantResults.isEmpty() || grantResults[0] != PackageManager.PERMISSION_GRANTED)
        ) {
            statusText.text = "Izinkan notifikasi agar action Input ke GigaPhone dapat ditampilkan."
        }
    }

    private fun matchWidth() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    companion object {
        private const val REQUEST_NOTIFICATIONS = 47
    }
}
