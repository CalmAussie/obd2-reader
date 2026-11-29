package com.obdreader.app.session

import android.content.Context
import android.os.Build
import com.obdreader.app.obd.CrashReport
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps a report when the app closes unexpectedly (an error nothing caught), so the next time the
 * app opens it can offer to save or share it (see [CrashReport] for what's in it: no VIN). Android
 * still closes the app as before; this only writes the report first.
 *
 * The report stays in the app's own storage, which no other app can read, and is deleted once the
 * user has shared it or said no. Only the latest one is kept.
 */
object CrashCatcher {

    private const val DIR = "crash"
    private const val FILE = "last-crash.txt"

    @Volatile private var installed = false

    /** Starts catching. Safe to call more than once and from anywhere that runs first (screen, car, service). */
    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try { save(app, error) } catch (ignored: Throwable) { }
            if (previous != null) previous.uncaughtException(thread, error)
            else { android.os.Process.killProcess(android.os.Process.myPid()); System.exit(10) }
        }
    }

    private fun file(context: Context) = File(File(context.filesDir, DIR), FILE)

    private fun save(context: Context, error: Throwable) {
        val prefs = AppPrefs.of(context)
        val s = ObdSession.state.value
        val version = try { context.packageManager.getPackageInfo(context.packageName, 0).let { "${it.versionName} (build ${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(it)})" } } catch (e: Exception) { "unknown" }
        val connecting = s.phase != ObdSession.Phase.IDLE
        val facts = CrashReport.Facts(
            appVersion = version,
            android = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            phone = "${Build.MANUFACTURER} ${Build.MODEL}",
            state = if (connecting) listOf(s.title, s.detail).filter { it.isNotBlank() }.joinToString(". ") else "Not connected",
            adapter = if (connecting) s.adapterName else null,
            car = AppPrefs.savedCar(prefs)?.label,
            time = SimpleDateFormat("d MMM yyyy, HH:mm:ss Z", Locale.US).format(Date()),
        )
        val text = CrashReport.build(facts, error.stackTraceToString(), ObdSession.fullLog(), Exports.knownVins(context, s.vin))
        val f = file(context)
        f.parentFile?.mkdirs()
        f.writeText(text)
    }

    /** Debug builds only (the test tour): a sample report, as if the app had just closed. */
    fun saveSample(context: Context) = save(context, IllegalStateException("Sample error for the test tour"))

    /** The report from the last unexpected close, if there is one. */
    fun pending(context: Context): File? = file(context).takeIf { it.isFile && it.length() > 0 }

    /** Deletes the report (shared, or the user said no). */
    fun clear(context: Context) {
        file(context).delete()
    }
}
