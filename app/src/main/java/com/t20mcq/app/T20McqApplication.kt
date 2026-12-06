package com.t20mcq.app

import android.app.Application
import com.t20mcq.app.data.local.SessionStore
import com.t20mcq.app.data.local.T20Database
import com.t20mcq.app.data.remote.ApiClient
import com.t20mcq.app.data.repository.T20Repository
import com.t20mcq.app.util.NetworkMonitor

class T20McqApplication : Application() {
    lateinit var sessionStore: SessionStore
        private set
    lateinit var database: T20Database
        private set
    lateinit var networkMonitor: NetworkMonitor
        private set
    lateinit var repository: T20Repository
        private set

    override fun onCreate() {
        super.onCreate()
        sessionStore = SessionStore(this)
        database = T20Database.getInstance(this)
        networkMonitor = NetworkMonitor(this)
        val apiService = ApiClient.create(sessionStore)
        repository = T20Repository(apiService, database.dao(), sessionStore)
    }
}
