package com.ivy.base.legacy

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject

@Deprecated("Use IvyWalletDataStore instead.")
class SharedPrefs @Inject constructor(
    @ApplicationContext
    appContext: Context
) {
    companion object {
        private const val PREFS_FILENAME = "ivy_wallet_prefs"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "ivy_wallet_prefs_secret_key"
        private const val SECRET_PREFIX = "enc_v1:"
        private const val GCM_IV_SIZE = 12
        private const val GCM_TAG_BITS = 128

        const val ONBOARDING_COMPLETED = "onboarding_completed"

        // -------------------------------------- UX ------------------------------------------------
        const val LAST_SELECTED_ACCOUNT_ID = "last_selected_account_id"
        // -------------------------------------- UX ------------------------------------------------

        // ----------------------------- App Settings -----------------------------------------------
        const val APP_LOCK_ENABLED = "lock_app"
        const val APP_LOCK_ONLY_ON_SCREEN_OFF = "lock_app_only_on_screen_off"
        const val START_DATE_OF_MONTH = "start_date_of_month"
        const val SHOW_NOTIFICATIONS = "show_notifications"
        const val REMINDER_HOUR = "reminder_hour"
        const val REMINDER_MINUTE = "reminder_minute"
        const val HIDE_CURRENT_BALANCE = "hide_current_balance"
        const val HIDE_INCOME = "hide_income"
        const val TRANSFERS_AS_INCOME_EXPENSE = "transfers_as_inc_exp"
        const val SHOW_QUICK_LOG = "show_quick_log"
        const val THEME_ACCENT_COLOR = "theme_accent_color"
        // ----------------------------- App Settings -----------------------------------------------

        // -------------------------------- Customer Journey ----------------------------------------
        const val _CARD_DISMISSED = "_cj_dismissed"
        // -------------------------------- Customer Journey ----------------------------------------

        // ----------------------------- Others -----------------------------------------------
        const val CATEGORY_SORT_ORDER = "categorySortOrder"
        const val DATA_BACKUP_COMPLETED = "data_backup_completed"
        const val QUICK_TRANSACTION_TEMPLATES = "quick_transaction_templates_v1"
        const val AUTO_BACKUP_ENABLED = "auto_backup_enabled"
        const val AUTO_BACKUP_FREQUENCY = "auto_backup_frequency"
        const val AUTO_BACKUP_CUSTOM_DAYS = "auto_backup_custom_days"
        const val AUTO_BACKUP_KEEP_COUNT = "auto_backup_keep_count"
        const val AUTO_BACKUP_DIRECTORY_URI = "auto_backup_directory_uri"
        const val AUTO_BACKUP_LAST_TIME = "auto_backup_last_time"
        const val AUTO_ENCRYPT_BACKUP_ENABLED = "auto_encrypt_backup_enabled"
        const val AUTO_ENCRYPT_BACKUP_FREQUENCY = "auto_encrypt_backup_frequency"
        const val AUTO_ENCRYPT_BACKUP_CUSTOM_DAYS = "auto_encrypt_backup_custom_days"
        const val AUTO_ENCRYPT_BACKUP_KEEP_COUNT = "auto_encrypt_backup_keep_count"
        const val AUTO_ENCRYPT_BACKUP_DIRECTORY_URI = "auto_encrypt_backup_directory_uri"
        const val AUTO_ENCRYPT_BACKUP_PASSWORD = "auto_encrypt_backup_password"
        const val AUTO_ENCRYPT_BACKUP_LAST_TIME = "auto_encrypt_backup_last_time"
    }

    private val preferences = appContext.getSharedPreferences(PREFS_FILENAME, Context.MODE_PRIVATE)

    fun has(key: String): Boolean {
        return preferences.contains(key)
    }

    val all: Map<String, *>
        get() = preferences.all

    fun putInt(key: String, value: Int) {
        val editor = preferences.edit()
        editor.putInt(key, value)
        editor.apply()
    }

    fun putFloat(key: String, value: Float) {
        val editor = preferences.edit()
        editor.putFloat(key, value)
        editor.apply()
    }

    fun putDouble(key: String, value: Double) {
        val editor = preferences.edit()
        editor.putFloat(key, value.toFloat())
        editor.apply()
    }

    fun putLong(key: String, value: Long) {
        val editor = preferences.edit()
        editor.putLong(key, value)
        editor.apply()
    }

    fun putString(key: String, value: String?) {
        val editor = preferences.edit()
        editor.putString(key, value)
        editor.apply()
    }

    fun putBoolean(key: String, value: Boolean) {
        val editor = preferences.edit()
        editor.putBoolean(key, value)
        editor.apply()
    }

    fun getLong(key: String, defValue: Long): Long {
        return preferences.getLong(key, defValue)
    }

    fun getInt(key: String, defValue: Int): Int {
        return preferences.getInt(key, defValue)
    }

    fun getFloat(key: String, defValue: Float): Float {
        return preferences.getFloat(key, defValue)
    }

    fun getBoolean(key: String, defValue: Boolean): Boolean {
        return preferences.getBoolean(key, defValue)
    }

    fun getString(key: String): String {
        return preferences.getString(key, null)
            ?: throw IllegalStateException("SharePrefs key '$key' cannot be null")
    }

    fun getString(key: String, defValue: String?): String? {
        return preferences.getString(key, defValue)
    }

    /**
     * Encrypts and stores a sensitive string using an Android Keystore AES-256-GCM key.
     */
    fun putSecretString(key: String, value: String?) {
        if (value.isNullOrEmpty()) {
            preferences.edit().remove(key).apply()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        val encoded = SECRET_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        preferences.edit().putString(key, encoded).apply()
    }

    /**
     * Reads and decrypts a string stored via [putSecretString].
     * Transparently migrates legacy plaintext values if found.
     */
    fun getSecretString(key: String, defValue: String? = null): String? {
        val raw = preferences.getString(key, null) ?: return defValue
        if (!raw.startsWith(SECRET_PREFIX)) {
            // Migrate legacy plaintext value to Keystore-encrypted form
            runCatching { putSecretString(key, raw) }
            return raw
        }
        return runCatching {
            val combined = Base64.decode(raw.removePrefix(SECRET_PREFIX), Base64.NO_WRAP)
            if (combined.size <= GCM_IV_SIZE) return defValue
            val iv = combined.copyOfRange(0, GCM_IV_SIZE)
            val ciphertext = combined.copyOfRange(GCM_IV_SIZE, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateSecretKey(),
                GCMParameterSpec(GCM_TAG_BITS, iv)
            )
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrElse { defValue }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE_PROVIDER
        )
        keyGenerator.init(
            KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return keyGenerator.generateKey()
    }

    fun remove(key: String) {
        preferences.edit().remove(key).apply()
    }

    fun removeAll() {
        preferences.edit().clear().apply()
    }
}
