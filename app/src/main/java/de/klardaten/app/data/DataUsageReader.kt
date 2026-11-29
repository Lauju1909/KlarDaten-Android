package de.klardaten.app.data

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import de.klardaten.app.domain.BYTES_PER_GB
import de.klardaten.app.domain.BYTES_PER_MB
import de.klardaten.app.domain.BillingPeriod
import de.klardaten.app.model.AppUsageEntry
import de.klardaten.app.model.UsageSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DataUsageReader(private val context: Context) {

    @Suppress("DEPRECATION")
    fun hasUsageAccessPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    @Suppress("DEPRECATION")
    suspend fun readUsage(
        currentPeriod: BillingPeriod,
        previousPeriod: BillingPeriod,
        demoMode: Boolean
    ): UsageSnapshot = withContext(Dispatchers.IO) {
        val hasPermission = hasUsageAccessPermission()
        if (demoMode) {
            return@withContext DemoDataProvider.createSnapshot(hasPermission)
        }
        if (!hasPermission) {
            return@withContext UsageSnapshot(
                hasUsagePermission = false,
                isDemoData = false,
                lastUpdatedMillis = System.currentTimeMillis()
            )
        }

        val statsManager =
            context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
                ?: return@withContext UsageSnapshot(
                    hasUsagePermission = true,
                    isDemoData = false,
                    lastUpdatedMillis = System.currentTimeMillis()
                )

        val now = System.currentTimeMillis()
        val queryEnd = maxOf(currentPeriod.startMillis, minOf(currentPeriod.endMillis, now))

        val mobileDomesticMap = mutableMapOf<Int, Long>()
        val roamingMap = mutableMapOf<Int, Long>()
        val wifiMap = mutableMapOf<Int, Long>()

        var totalMobileDomestic = 0L
        var totalRoaming = 0L
        var totalWifi = 0L

        // 1. Mobile Daten (Inland + Roaming pro App)
        runCatching {
            statsManager.querySummary(
                ConnectivityManager.TYPE_MOBILE,
                null,
                currentPeriod.startMillis,
                queryEnd
            ).use { mobileStats ->
                val bucket = NetworkStats.Bucket()
                while (mobileStats.hasNextBucket()) {
                    mobileStats.getNextBucket(bucket)
                    // Getaggte Sub-Buckets und UID_ALL-Summen-Buckets überspringen,
                    // damit auf Android 12+ kein Traffic doppelt gezählt wird.
                    if (bucket.tag != NetworkStats.Bucket.TAG_NONE) continue
                    if (bucket.uid == NetworkStats.Bucket.UID_ALL) continue
                    val bytes = bucket.rxBytes.coerceAtLeast(0L) + bucket.txBytes.coerceAtLeast(0L)
                    if (bytes == 0L) continue
                    val uid = bucket.uid
                    if (bucket.roaming == NetworkStats.Bucket.ROAMING_YES) {
                        roamingMap[uid] = (roamingMap[uid] ?: 0L) + bytes
                        totalRoaming += bytes
                    } else {
                        mobileDomesticMap[uid] = (mobileDomesticMap[uid] ?: 0L) + bytes
                        totalMobileDomestic += bytes
                    }
                }
            }
        }

        // Fallback: Falls querySummary auf einzelnen Geräten keine UID-Buckets liefert,
        // Geräte-Gesamtsumme für den aktuellen Zeitraum abfragen.
        if (totalMobileDomestic == 0L && totalRoaming == 0L) {
            runCatching {
                val deviceBucket = statsManager.querySummaryForDevice(
                    ConnectivityManager.TYPE_MOBILE,
                    null,
                    currentPeriod.startMillis,
                    queryEnd
                )
                val deviceBytes =
                    deviceBucket.rxBytes.coerceAtLeast(0L) + deviceBucket.txBytes.coerceAtLeast(0L)
                if (deviceBytes > 0L) {
                    totalMobileDomestic = deviceBytes
                }
            }
        }

        // 2. WLAN-Daten pro App
        runCatching {
            statsManager.querySummary(
                ConnectivityManager.TYPE_WIFI,
                null,
                currentPeriod.startMillis,
                queryEnd
            ).use { wifiStats ->
                val bucket = NetworkStats.Bucket()
                while (wifiStats.hasNextBucket()) {
                    wifiStats.getNextBucket(bucket)
                    if (bucket.tag != NetworkStats.Bucket.TAG_NONE) continue
                    if (bucket.uid == NetworkStats.Bucket.UID_ALL) continue
                    val bytes = bucket.rxBytes.coerceAtLeast(0L) + bucket.txBytes.coerceAtLeast(0L)
                    if (bytes == 0L) continue
                    val uid = bucket.uid
                    wifiMap[uid] = (wifiMap[uid] ?: 0L) + bytes
                    totalWifi += bytes
                }
            }
        }

        // 3. Vormonat (für automatische Daten-Mitnahme / GigaDepot)
        var previousCycleMobile = 0L
        runCatching {
            val prevBucket = statsManager.querySummaryForDevice(
                ConnectivityManager.TYPE_MOBILE,
                null,
                previousPeriod.startMillis,
                previousPeriod.endMillis
            )
            previousCycleMobile =
                prevBucket.rxBytes.coerceAtLeast(0L) + prevBucket.txBytes.coerceAtLeast(0L)
        }

        val allUids = (mobileDomesticMap.keys + roamingMap.keys + wifiMap.keys).toSet()
        val appEntries = allUids.map { uid ->
            val resolved = resolveUidInfo(uid)
            AppUsageEntry(
                uid = uid,
                packageName = resolved.packageName,
                appName = resolved.label,
                mobileDomesticBytes = mobileDomesticMap[uid] ?: 0L,
                roamingBytes = roamingMap[uid] ?: 0L,
                wifiBytes = wifiMap[uid] ?: 0L,
                isSystem = resolved.isSystem
            )
        }.sortedByDescending { it.totalMobileBytes }

        UsageSnapshot(
            mobileDomesticBytes = totalMobileDomestic,
            roamingBytes = totalRoaming,
            wifiBytes = totalWifi,
            previousCycleMobileBytes = previousCycleMobile,
            apps = appEntries,
            isDemoData = false,
            hasUsagePermission = true,
            lastUpdatedMillis = System.currentTimeMillis()
        )
    }

    private data class ResolvedUid(
        val packageName: String,
        val label: String,
        val isSystem: Boolean
    )

    private fun resolveUidInfo(uid: Int): ResolvedUid {
        return when (uid) {
            NetworkStats.Bucket.UID_REMOVED -> ResolvedUid(
                packageName = "system.removed",
                label = "Deinstallierte Apps",
                isSystem = true
            )
            NetworkStats.Bucket.UID_TETHERING -> ResolvedUid(
                packageName = "system.tethering",
                label = "Hotspot & Tethering",
                isSystem = true
            )
            Process.SYSTEM_UID, 0 -> ResolvedUid(
                packageName = "android.system",
                label = "Android-Systemdienste",
                isSystem = true
            )
            else -> {
                val pm = context.packageManager
                val packages = pm.getPackagesForUid(uid)
                val firstPkg = packages?.firstOrNull()
                if (firstPkg != null) {
                    val label = runCatching {
                        val info = pm.getApplicationInfo(firstPkg, 0)
                        pm.getApplicationLabel(info).toString()
                    }.getOrDefault(firstPkg)
                    ResolvedUid(packageName = firstPkg, label = label, isSystem = false)
                } else {
                    ResolvedUid(
                        packageName = "uid.$uid",
                        label = "Systemdienst (ID $uid)",
                        isSystem = true
                    )
                }
            }
        }
    }
}

object DemoDataProvider {
    fun createSnapshot(hasUsagePermission: Boolean): UsageSnapshot {
        val apps = listOf(
            AppUsageEntry(
                uid = 1001,
                packageName = "com.google.android.youtube",
                appName = "YouTube",
                mobileDomesticBytes = (6.4 * BYTES_PER_GB).toLong(),
                roamingBytes = 120 * BYTES_PER_MB,
                wifiBytes = (18.2 * BYTES_PER_GB).toLong()
            ),
            AppUsageEntry(
                uid = 1002,
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                mobileDomesticBytes = (3.1 * BYTES_PER_GB).toLong(),
                roamingBytes = 185 * BYTES_PER_MB,
                wifiBytes = (4.8 * BYTES_PER_GB).toLong()
            ),
            AppUsageEntry(
                uid = 1003,
                packageName = "com.spotify.music",
                appName = "Spotify",
                mobileDomesticBytes = (2.8 * BYTES_PER_GB).toLong(),
                roamingBytes = 64 * BYTES_PER_MB,
                wifiBytes = (3.5 * BYTES_PER_GB).toLong()
            ),
            AppUsageEntry(
                uid = 1004,
                packageName = "com.android.chrome",
                appName = "Chrome Browser",
                mobileDomesticBytes = (1.9 * BYTES_PER_GB).toLong(),
                roamingBytes = 92 * BYTES_PER_MB,
                wifiBytes = (6.1 * BYTES_PER_GB).toLong()
            ),
            AppUsageEntry(
                uid = 1005,
                packageName = "com.google.android.apps.maps",
                appName = "Google Maps",
                mobileDomesticBytes = 840 * BYTES_PER_MB,
                roamingBytes = 140 * BYTES_PER_MB,
                wifiBytes = 320 * BYTES_PER_MB
            ),
            AppUsageEntry(
                uid = 1006,
                packageName = "de.hafas.android.db",
                appName = "DB Navigator",
                mobileDomesticBytes = 420 * BYTES_PER_MB,
                roamingBytes = 38 * BYTES_PER_MB,
                wifiBytes = 190 * BYTES_PER_MB
            ),
            AppUsageEntry(
                uid = 1007,
                packageName = "de.ndr.tagesschau",
                appName = "Tagesschau",
                mobileDomesticBytes = 610 * BYTES_PER_MB,
                roamingBytes = 0L,
                wifiBytes = (2.4 * BYTES_PER_GB).toLong()
            ),
            AppUsageEntry(
                uid = 1008,
                packageName = "android.system",
                appName = "Android-Systemdienste",
                mobileDomesticBytes = 290 * BYTES_PER_MB,
                roamingBytes = 15 * BYTES_PER_MB,
                wifiBytes = (1.2 * BYTES_PER_GB).toLong(),
                isSystem = true
            )
        )

        return UsageSnapshot(
            mobileDomesticBytes = apps.sumOf { it.mobileDomesticBytes },
            roamingBytes = apps.sumOf { it.roamingBytes },
            wifiBytes = apps.sumOf { it.wifiBytes },
            previousCycleMobileBytes = (19.5 * BYTES_PER_GB).toLong(),
            apps = apps,
            isDemoData = true,
            hasUsagePermission = hasUsagePermission,
            lastUpdatedMillis = System.currentTimeMillis()
        )
    }
}
