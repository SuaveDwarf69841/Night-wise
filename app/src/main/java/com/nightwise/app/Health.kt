package com.nightwise.app

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Reads sleep from Health Connect (Samsung Health, Fitbit, Pixel Watch...) and writes tracked nights back. */
object Health {
    val READ = HealthPermission.getReadPermission(SleepSessionRecord::class)
    val WRITE = HealthPermission.getWritePermission(SleepSessionRecord::class)

    fun available(ctx: Context): Boolean =
        HealthConnectClient.getSdkStatus(ctx) == HealthConnectClient.SDK_AVAILABLE

    fun client(ctx: Context): HealthConnectClient = HealthConnectClient.getOrCreate(ctx)

    fun historySupported(client: HealthConnectClient): Boolean =
        try {
            client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY) ==
                HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        } catch (_: Exception) { false }

    fun wanted(client: HealthConnectClient): Set<String> {
        val s = mutableSetOf(READ, WRITE)
        if (historySupported(client)) s.add(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
        return s
    }

    /** All sleep sessions from the last 10 years (as far back as Health Connect allows). */
    suspend fun readAll(client: HealthConnectClient, granted: Set<String>): String {
        val out = JSONArray()
        val since = Instant.now().minus(Duration.ofDays(3650))
        var token: String? = null
        do {
            val resp = client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.after(since),
                    pageSize = 1000,
                    pageToken = token
                )
            )
            for (r in resp.records) {
                val o = JSONObject()
                o.put("start", r.startTime.toEpochMilli())
                o.put("end", r.endTime.toEpochMilli())
                o.put("origin", r.metadata.dataOrigin.packageName)
                // UTC offset (minutes) where the night was slept, so travel nights keep their own clock times.
                r.endZoneOffset?.let { o.put("tzo", it.totalSeconds / 60) }
                val st = JSONArray()
                for (s in r.stages) {
                    st.put(JSONArray().put(s.startTime.toEpochMilli()).put(s.endTime.toEpochMilli()).put(s.stage))
                }
                o.put("stages", st)
                out.put(o)
            }
            token = resp.pageToken
        } while (!token.isNullOrEmpty() && out.length() < 20000)
        return JSONObject()
            .put("ok", true)
            .put("history", granted.contains(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY))
            .put("sessions", out)
            .toString()
    }

    suspend fun write(client: HealthConnectClient, start: Long, end: Long, id: String) {
        val s = Instant.ofEpochMilli(start)
        val e = Instant.ofEpochMilli(end)
        val rules = ZoneId.systemDefault().rules
        val rec = SleepSessionRecord(
            startTime = s,
            startZoneOffset = rules.getOffset(s),
            endTime = e,
            endZoneOffset = rules.getOffset(e),
            metadata = Metadata.manualEntry(clientRecordId = "nightwise-$id"),
            title = "Nightwise"
        )
        client.insertRecords(listOf(rec))
    }

    fun error(msg: String): String = JSONObject().put("ok", false).put("error", msg).toString()
}
