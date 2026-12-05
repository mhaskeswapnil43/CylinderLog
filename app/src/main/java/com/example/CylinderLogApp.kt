package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.preferences.ScannerPreferences
import com.example.data.repository.CylinderRepository

class AppContainer(application: Application) {
    private val database: AppDatabase by lazy {
        AppDatabase.getInstance(application)
    }

    val repository: CylinderRepository by lazy {
        CylinderRepository(database.cylinderDao(), database)
    }

    val preferences: ScannerPreferences by lazy {
        ScannerPreferences(application)
    }
}

class CylinderLogApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
