package com.obdreader.app.car

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

/** Entry point Android Auto binds to. */
class ObdCarAppService : CarAppService() {

    // The Car App Library's published list of Android Auto hosts, as its documentation recommends.
    @SuppressLint("PrivateResource")
    override fun createHostValidator(): HostValidator =
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            // Android Auto and Android Automotive OS hosts, as published by the Car App Library.
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }

    override fun onCreateSession(): Session = object : Session() {
        init {
            // While the car screen is open, closing the phone app doesn't stop the connection.
            lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
                override fun onCreate(owner: androidx.lifecycle.LifecycleOwner) { com.obdreader.app.session.AppClose.carScreenOpen = true }
                override fun onDestroy(owner: androidx.lifecycle.LifecycleOwner) { com.obdreader.app.session.AppClose.carScreenOpen = false }
            })
        }

        override fun onCreateScreen(intent: Intent): Screen {
            com.obdreader.app.session.CrashCatcher.install(applicationContext)
            // Plugging the phone into the car usually means the ignition is on: connect straight away.
            com.obdreader.app.session.DriveScorer.start(carContext)
            com.obdreader.app.session.Alerts.start(applicationContext)
            com.obdreader.app.session.AppPrefs.applyUnits(com.obdreader.app.session.AppPrefs.of(applicationContext))
            com.obdreader.app.session.ObdSession.autoConnect(carContext)
            return DashboardScreen(carContext)
        }
    }
}
