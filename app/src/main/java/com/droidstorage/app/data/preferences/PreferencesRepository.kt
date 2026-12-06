package com.droidstorage.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.droidstorage.app.domain.model.AppSettings
import com.droidstorage.app.domain.model.HashVerificationMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.droidStorageDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "droidstorage_settings"
)

/**
 * Local-only DataStore persistence for user preferences and last scan timestamp.
 * Stores no personal data or file paths outside Android's own persistable URI grants.
 */
class PreferencesRepository(private val context: Context) {

    private object Keys {
        val LARGE_FILE_THRESHOLD = longPreferencesKey("large_file_threshold_bytes")
        val MIN_DUPLICATE_SIZE = longPreferencesKey("min_duplicate_size_bytes")
        val SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
        val USE_BINARY_UNITS = booleanPreferencesKey("use_binary_units")
        val HASH_MODE = stringPreferencesKey("hash_verification_mode")
        val LAST_SCAN_TIMESTAMP = longPreferencesKey("last_scan_timestamp_millis")
    }

    val settings: Flow<AppSettings> = context.droidStorageDataStore.data.map { prefs ->
        val rawMode = prefs[Keys.HASH_MODE]
        val hashMode = HashVerificationMode.entries
            .firstOrNull { it.name == rawMode }
            ?: HashVerificationMode.FAST_TWO_STAGE

        AppSettings(
            largeFileThresholdBytes = prefs[Keys.LARGE_FILE_THRESHOLD]
                ?: AppSettings.DEFAULT_LARGE_FILE_THRESHOLD_BYTES,
            minDuplicateSizeBytes = prefs[Keys.MIN_DUPLICATE_SIZE]
                ?: AppSettings.DEFAULT_MIN_DUPLICATE_SIZE_BYTES,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN_FILES] ?: false,
            useBinaryUnits = prefs[Keys.USE_BINARY_UNITS] ?: false,
            hashVerificationMode = hashMode,
            lastScanTimestampMillis = prefs[Keys.LAST_SCAN_TIMESTAMP] ?: 0L
        )
    }

    suspend fun setLargeFileThreshold(bytes: Long) {
        context.droidStorageDataStore.edit { prefs ->
            prefs[Keys.LARGE_FILE_THRESHOLD] = bytes.coerceAtLeast(1_000_000L)
        }
    }

    suspend fun setMinDuplicateSize(bytes: Long) {
        context.droidStorageDataStore.edit { prefs ->
            prefs[Keys.MIN_DUPLICATE_SIZE] = bytes.coerceAtLeast(1L)
        }
    }

    suspend fun setShowHiddenFiles(show: Boolean) {
        context.droidStorageDataStore.edit { prefs ->
            prefs[Keys.SHOW_HIDDEN_FILES] = show
        }
    }

    suspend fun setUseBinaryUnits(binary: Boolean) {
        context.droidStorageDataStore.edit { prefs ->
            prefs[Keys.USE_BINARY_UNITS] = binary
        }
    }

    suspend fun setHashVerificationMode(mode: HashVerificationMode) {
        context.droidStorageDataStore.edit { prefs ->
            prefs[Keys.HASH_MODE] = mode.name
        }
    }

    suspend fun setLastScanTimestamp(epochMillis: Long) {
        context.droidStorageDataStore.edit { prefs ->
            prefs[Keys.LAST_SCAN_TIMESTAMP] = epochMillis
        }
    }
}
