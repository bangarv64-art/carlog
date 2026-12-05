package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.data.FleetLogRepository

class FleetLogApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val repository: FleetLogRepository by lazy { FleetLogRepository(database) }
}
