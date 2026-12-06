package com.droidstorage.app

import android.app.Application
import android.net.Uri
import com.droidstorage.app.data.preferences.PreferencesRepository
import com.droidstorage.app.data.repository.StorageRepositoryImpl
import com.droidstorage.app.domain.repository.StorageRepository
import com.droidstorage.app.domain.usecase.AnalyzeLargeFilesUseCase
import com.droidstorage.app.domain.usecase.BuildCleanupRecommendationsUseCase
import com.droidstorage.app.domain.usecase.FindDuplicatesUseCase
import com.droidstorage.app.scanner.ContentHasher
import com.droidstorage.app.scanner.StorageScanCoordinator
import com.droidstorage.app.scanner.StreamContentHasher
import com.droidstorage.app.storage.DeviceStorageStatsProvider
import com.droidstorage.app.storage.FileOperationsManager
import com.droidstorage.app.storage.MediaStoreDataSource
import com.droidstorage.app.storage.SafStorageDataSource

/**
 * Lightweight manual dependency container. Keeps startup fast, APK footprint minimal,
 * and every component straightforward to test without reflection or code generation.
 */
class AppContainer(application: Application) {

    val preferencesRepository: PreferencesRepository by lazy {
        PreferencesRepository(application)
    }

    val deviceStorageStatsProvider: DeviceStorageStatsProvider by lazy {
        DeviceStorageStatsProvider(application)
    }

    val mediaStoreDataSource: MediaStoreDataSource by lazy {
        MediaStoreDataSource(application)
    }

    val safStorageDataSource: SafStorageDataSource by lazy {
        SafStorageDataSource(application)
    }

    val fileOperationsManager: FileOperationsManager by lazy {
        FileOperationsManager(application)
    }

    val contentHasher: ContentHasher by lazy {
        StreamContentHasher { uriString ->
            application.contentResolver.openInputStream(Uri.parse(uriString))
        }
    }

    val analyzeLargeFilesUseCase: AnalyzeLargeFilesUseCase by lazy {
        AnalyzeLargeFilesUseCase()
    }

    val findDuplicatesUseCase: FindDuplicatesUseCase by lazy {
        FindDuplicatesUseCase(contentHasher)
    }

    val buildCleanupRecommendationsUseCase: BuildCleanupRecommendationsUseCase by lazy {
        BuildCleanupRecommendationsUseCase()
    }

    val storageScanCoordinator: StorageScanCoordinator by lazy {
        StorageScanCoordinator(
            statsReader = deviceStorageStatsProvider,
            mediaStoreScanner = mediaStoreDataSource,
            safTreeScanner = safStorageDataSource,
            findDuplicatesUseCase = findDuplicatesUseCase,
            buildRecommendationsUseCase = buildCleanupRecommendationsUseCase
        )
    }

    val storageRepository: StorageRepository by lazy {
        StorageRepositoryImpl(
            statsProvider = deviceStorageStatsProvider,
            safDataSource = safStorageDataSource,
            fileOperationsManager = fileOperationsManager,
            contentHasher = contentHasher,
            scanCoordinator = storageScanCoordinator,
            buildRecommendationsUseCase = buildCleanupRecommendationsUseCase,
            preferencesRepository = preferencesRepository
        )
    }
}

class DroidStorageApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
