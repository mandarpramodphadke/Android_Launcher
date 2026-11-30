package com.ailauncher.domain.lab

import com.ailauncher.domain.ai.AppAspect
import com.ailauncher.domain.system.HealthReading
import com.ailauncher.domain.system.SystemFormat
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * AI_CORE (1.12): get_app_details's answer about one app, from the package manager's public view
 * (the App Inspector's reader). Pure and compact; app sizes and last use need usage access.
 */
object AppToolReport {
    /** Permissions people care about first: the ones that reach personal data or cost money. */
    private val SENSITIVE = setOf(
        "CAMERA", "RECORD_AUDIO", "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "ACCESS_BACKGROUND_LOCATION",
        "READ_CONTACTS", "WRITE_CONTACTS", "READ_CALENDAR", "WRITE_CALENDAR", "READ_PHONE_STATE", "CALL_PHONE",
        "READ_CALL_LOG", "SEND_SMS", "READ_SMS", "RECEIVE_SMS", "READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO", "READ_MEDIA_AUDIO",
        "READ_EXTERNAL_STORAGE", "MANAGE_EXTERNAL_STORAGE", "BODY_SENSORS", "ACTIVITY_RECOGNITION", "SYSTEM_ALERT_WINDOW",
        "REQUEST_INSTALL_PACKAGES", "QUERY_ALL_PACKAGES", "PACKAGE_USAGE_STATS", "NEARBY_WIFI_DEVICES", "BLUETOOTH_SCAN",
    )

    fun build(d: AppDetails, aspect: AppAspect, lastUsedMillis: Long?, zone: ZoneId = ZoneId.systemDefault()): HealthReading {
        val date = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH).withZone(zone)
        fun day(millis: Long) = date.format(Instant.ofEpochMilli(millis))
        val granted = d.permissions.filter { it.kind == PermissionKind.RUNTIME && it.granted == true }
        val sensitiveGranted = granted.filter { it.name.substringAfterLast('.') in SENSITIVE }
        val data = buildJsonObject {
            put("app", d.label)
            when (aspect) {
                AppAspect.DETAILS -> {
                    put("version", d.versionName ?: d.versionCode.toString())
                    d.updatedAtMillis?.let { put("updated", day(it)) }
                    d.installedAtMillis?.let { put("installed", day(it)) }
                    put("from", AppNames.installer(d.installerPackage, d.systemApp))
                    put("system_app", d.systemApp)
                    if (!d.enabled) put("disabled", true)
                    AppNames.category(d.categoryCode)?.let { put("category", it) }
                    put("targets", AndroidVersions.describe(d.targetSdk))
                    put(
                        "size",
                        d.sizes?.let { "${SystemFormat.bytes(it.appBytes + it.dataBytes + it.cacheBytes)} (app ${SystemFormat.bytes(it.appBytes)}, data ${SystemFormat.bytes(it.dataBytes)}, cache ${SystemFormat.bytes(it.cacheBytes)})" }
                            ?: "needs usage access to read",
                    )
                    put("last_used", lastUsedMillis?.let { day(it) } ?: "unknown")
                    put(
                        "battery_optimization",
                        when (d.batteryOptimized) {
                            true -> "on (Android limits it in the background)"
                            false -> "off (it may run in the background freely)"
                            null -> "unknown"
                        },
                    )
                    put("permissions_granted", granted.size)
                    if (sensitiveGranted.isNotEmpty()) put("sensitive_access", sensitiveGranted.take(6).joinToString(", ") { PermissionNames.label(it.name) })
                }
                AppAspect.PERMISSIONS -> {
                    putJsonArray("granted") { granted.take(12).forEach { add(PermissionNames.label(it.name)) } }
                    val denied = d.permissions.filter { it.kind == PermissionKind.RUNTIME && it.granted == false }
                    if (denied.isNotEmpty()) putJsonArray("asked_but_not_granted") { denied.take(8).forEach { add(PermissionNames.label(it.name)) } }
                    val special = d.permissions.filter { it.kind == PermissionKind.SPECIAL }
                    if (special.isNotEmpty()) putJsonArray("special_access_requested") { special.take(6).forEach { add(PermissionNames.label(it.name)) } }
                    put("install_time_permissions", d.permissions.count { it.kind == PermissionKind.NORMAL })
                    put("change_them", "Settings ▸ Apps ▸ ${d.label} ▸ Permissions")
                }
            }
        }
        val message = when (aspect) {
            AppAspect.DETAILS -> listOfNotNull(d.label, d.versionName, d.sizes?.let { SystemFormat.bytes(it.appBytes + it.dataBytes + it.cacheBytes) }).joinToString(" · ")
            AppAspect.PERMISSIONS -> "${d.label}: ${granted.size} permission${if (granted.size == 1) "" else "s"} granted"
        }
        return HealthReading(message, data)
    }
}
