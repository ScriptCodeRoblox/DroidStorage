package com.droidstorage.app.storage

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import com.droidstorage.app.domain.model.StorageOverview
import com.droidstorage.app.domain.model.VolumeInfo
import com.droidstorage.app.scanner.DeviceStatsReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads physical storage volume capacities via standard public Android APIs ([StatFs] and
 * [StorageManager]). Requires zero runtime permissions and uses no hidden APIs.
 */
class DeviceStorageStatsProvider(
    private val context: Context
) : DeviceStatsReader {

    override suspend fun readOverview(): StorageOverview = withContext(Dispatchers.IO) {
        val dataDir = Environment.getDataDirectory()
        val statFs = StatFs(dataDir.path)
        val totalBytes = statFs.totalBytes.coerceAtLeast(0L)
        val availableBytes = statFs.availableBytes.coerceAtLeast(0L)
        val usedBytes = (totalBytes - availableBytes).coerceAtLeast(0L)

        val volumes = readVolumes(primaryTotal = totalBytes, primaryAvailable = availableBytes)

        StorageOverview(
            totalBytes = totalBytes,
            usedBytes = usedBytes,
            availableBytes = availableBytes,
            indexedBytes = 0L,
            indexedFileCount = 0,
            volumes = volumes
        )
    }

    private fun readVolumes(primaryTotal: Long, primaryAvailable: Long): List<VolumeInfo> {
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            ?: return listOf(
                VolumeInfo(
                    id = "primary",
                    label = "Internal Shared Storage",
                    isPrimary = true,
                    isRemovable = false,
                    isEmulated = true,
                    state = Environment.MEDIA_MOUNTED,
                    totalBytes = primaryTotal,
                    availableBytes = primaryAvailable
                )
            )

        return storageManager.storageVolumes.mapIndexed { index, volume ->
            val label = runCatching { volume.getDescription(context) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: if (volume.isPrimary) "Internal Shared Storage" else "External Volume ${index + 1}"

            val id = volume.uuid ?: if (volume.isPrimary) "primary" else "volume_$index"

            var volTotal: Long? = null
            var volAvailable: Long? = null

            if (volume.isPrimary) {
                volTotal = primaryTotal
                volAvailable = primaryAvailable
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                volume.state == Environment.MEDIA_MOUNTED
            ) {
                val dir = runCatching { volume.directory }.getOrNull()
                if (dir != null && dir.exists()) {
                    runCatching {
                        val fs = StatFs(dir.path)
                        volTotal = fs.totalBytes.coerceAtLeast(0L)
                        volAvailable = fs.availableBytes.coerceAtLeast(0L)
                    }
                }
            }

            VolumeInfo(
                id = id,
                label = label,
                isPrimary = volume.isPrimary,
                isRemovable = volume.isRemovable,
                isEmulated = volume.isEmulated,
                state = volume.state,
                totalBytes = volTotal,
                availableBytes = volAvailable
            )
        }
    }
}
