package com.obdreader.app.obd

/**
 * The text of a crash report: what the app was doing when it closed unexpectedly, the error
 * itself and the last lines of the adapter log, so a problem nobody can reproduce at their desk
 * (one adapter on one car) can still be found.
 *
 * It never holds the VIN: the log is scrubbed as Hide VIN's strictest setting does (the replies to
 * VIN requests are replaced and anything shaped like a VIN is hidden), whatever the user chose, and
 * so is the error text. Nothing is sent anywhere: the report stays on the phone until the user
 * chooses to share it.
 */
object CrashReport {

    /** The most adapter log lines kept: the connection's last moments are what matter. */
    const val MAX_LOG_LINES = 300

    /** The most characters of the error's details kept. */
    const val MAX_TRACE_CHARS = 12_000

    data class Facts(
        val appVersion: String,
        val android: String,
        val phone: String,
        /** "Connecting to OBDLink LX…" or similar: the connection's state when it happened. */
        val state: String?,
        val adapter: String?,
        /** The car chosen in the app ("2017 Mercedes-Benz E-Class"), if any. */
        val car: String?,
        val time: String,
    )

    fun build(facts: Facts, trace: String, log: List<String>, knownVins: Collection<String>): String {
        val hidden = VinPrivacy.Mode.HIDDEN
        val cleanTrace = VinPrivacy.scrub(trace.take(MAX_TRACE_CHARS), hidden, knownVins)
        val cleanLog = VinPrivacy.scrubLog(log.takeLast(MAX_LOG_LINES), hidden, knownVins)
        return buildString {
            appendLine("OBD2 Reader crash report")
            appendLine("The app closed unexpectedly. This report has no VIN in it.")
            appendLine()
            appendLine("When: ${facts.time}")
            appendLine("App version: ${facts.appVersion}")
            appendLine("Android: ${facts.android}")
            appendLine("Phone: ${facts.phone}")
            facts.state?.takeIf { it.isNotBlank() }?.let { appendLine("Connection: $it") }
            facts.adapter?.takeIf { it.isNotBlank() }?.let { appendLine("Adapter: ${VinPrivacy.scrub(it, hidden, knownVins)}") }
            facts.car?.takeIf { it.isNotBlank() }?.let { appendLine("Car chosen in the app: $it") }
            appendLine()
            appendLine("Error:")
            appendLine(cleanTrace.trimEnd())
            appendLine()
            if (cleanLog.isEmpty()) {
                appendLine("Adapter log: empty (the app hadn't talked to an adapter yet)")
            } else {
                appendLine("Adapter log (last ${cleanLog.size} lines):")
                cleanLog.forEach { appendLine(it) }
            }
        }
    }
}
