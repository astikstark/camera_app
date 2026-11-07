package com.androidclub.camcraft

import android.app.Application
import com.androidclub.camcraft.data.repository.LocationRepository
import com.androidclub.camcraft.data.repository.PhotoRepository
import com.androidclub.camcraft.data.repository.SettingsRepository

/**
 * Application class providing singleton repositories across the app.
 */
class CamCraftApplication : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var photoRepository: PhotoRepository
        private set

    lateinit var locationRepository: LocationRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(applicationContext)
        photoRepository = PhotoRepository(applicationContext)
        locationRepository = LocationRepository(applicationContext)
    }
}
