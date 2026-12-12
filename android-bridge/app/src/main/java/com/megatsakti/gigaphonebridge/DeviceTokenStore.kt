package com.megatsakti.gigaphonebridge

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class DeviceTokenStore(context: Context) {
    private val preferences = EncryptedSharedPreferences.create(
        context,
        "bridge-device-secrets",
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun getToken(): String? = preferences.getString(TOKEN_KEY, null)

    fun saveToken(token: String) {
        check(preferences.edit().putString(TOKEN_KEY, token).commit()) {
            "Token perangkat tidak dapat disimpan dengan aman."
        }
    }

    companion object {
        private const val TOKEN_KEY = "device_token"
    }
}
