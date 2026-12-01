package com.obdreader.app.session

import android.content.SharedPreferences
import com.obdreader.app.obd.CarProfiles

/**
 * Your cars on the phone: reads and saves [CarProfiles] in the app's settings, and swaps the
 * chosen car's settings in and out. Only the phone's own settings change; nothing is sent anywhere.
 */
object CarGarage {

    /** The cars, brought up to date with the settings as they are now (and saved that way). */
    fun load(prefs: SharedPreferences): CarProfiles.Garage {
        val garage = CarProfiles.load(prefs.all)
        save(prefs, garage)
        return garage
    }

    private fun save(prefs: SharedPreferences, garage: CarProfiles.Garage, changes: Map<String, Any?> = emptyMap()) {
        val edit = prefs.edit()
        if (garage.cars.isEmpty()) edit.remove(CarProfiles.PREF) else edit.putString(CarProfiles.PREF, CarProfiles.encode(garage.cars))
        if (garage.active == null) edit.remove(CarProfiles.ACTIVE) else edit.putString(CarProfiles.ACTIVE, garage.active)
        for ((k, v) in changes) when (v) {
            null -> edit.remove(k)
            is String -> edit.putString(k, v)
            is Int -> edit.putInt(k, v)
        }
        // One write, straight away: the screen is rebuilt from these settings right after.
        edit.commit()
    }

    /** Makes car [id] the chosen one. */
    fun switchTo(prefs: SharedPreferences, id: String) {
        val (garage, changes) = CarProfiles.switchTo(load(prefs), id)
        save(prefs, garage, changes)
    }

    /** Starts a new, empty car and makes it the chosen one, ready for the car sheet. False when the list is already full. */
    fun addCar(prefs: SharedPreferences): Boolean {
        val (garage, changes) = CarProfiles.addCar(load(prefs)) ?: return false
        save(prefs, garage, changes)
        return true
    }

    fun remove(prefs: SharedPreferences, id: String) {
        val (garage, changes) = CarProfiles.remove(load(prefs), id)
        save(prefs, garage, changes)
    }

    fun rename(prefs: SharedPreferences, id: String, nickname: String?) {
        save(prefs, CarProfiles.rename(load(prefs), id, nickname))
    }

    /**
     * After a restore: brings the list up to date with the restored settings. When the backup had
     * a list of cars, the chosen car's Bluetooth adapter (which a backup doesn't carry) comes from
     * this phone's entry for it, so Connect goes to that car's own adapter.
     */
    fun afterRestore(prefs: SharedPreferences, backupHadCars: Boolean) {
        val restored = CarProfiles.decode(prefs.getString(CarProfiles.PREF, null))
        val active = prefs.getString(CarProfiles.ACTIVE, null)
        if (backupHadCars) {
            val local = CarProfiles.localSettings(CarProfiles.Garage(restored, active))
            if (local.isNotEmpty()) save(prefs, CarProfiles.Garage(restored, active), local)
        }
        load(prefs)
    }
}
