// SPDX-License-Identifier: GPL-3.0-or-later

package org.s0me0ne25.cellprobe.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.s0me0ne25.cellprobe.core.actions.AppRole
import org.s0me0ne25.cellprobe.core.monitoring.MonitoringSettings
import org.s0me0ne25.cellprobe.core.resources.ResourceListId
import org.s0me0ne25.cellprobe.core.resources.StoredResourceList
import org.s0me0ne25.cellprobe.core.vless.VlessEntry
import java.io.InputStream
import java.io.OutputStream

/**
 * Root of the persisted settings. Stored as JSON; new fields must have
 * defaults so older files keep loading.
 */
@Serializable
data class AppSettings(
    val resourceLists: Map<ResourceListId, StoredResourceList> = emptyMap(),
    val vlessEntries: List<VlessEntry> = emptyList(),
    /** Package name of the app assigned to each role. */
    val appRoles: Map<AppRole, String> = emptyMap(),
    val monitoring: MonitoringSettings = MonitoringSettings(),
    /** The journal shows every check with its results; otherwise runs of equal results are merged. */
    val detailedJournal: Boolean = false,
    /** API 24–25 only, which have no notification channels (spec §1.1). */
    val legacyAlerts: LegacyAlerts = LegacyAlerts(),
)

/**
 * Sound and vibration of the transition notifications on API 24–25, which
 * have no notification channels (spec §1.1): one pair for each kind,
 * "Important changes" and "Status changes". From API 26 the channels do it.
 */
@Serializable
data class LegacyAlerts(
    val importantSound: Boolean = true,
    val importantVibration: Boolean = true,
    val changesSound: Boolean = true,
    val changesVibration: Boolean = false,
)

object AppSettingsSerializer : Serializer<AppSettings> {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val defaultValue: AppSettings = AppSettings()

    override suspend fun readFrom(input: InputStream): AppSettings =
        try {
            json.decodeFromString(AppSettings.serializer(), input.readBytes().decodeToString())
        } catch (e: SerializationException) {
            throw CorruptionException("Cannot parse settings", e)
        } catch (e: IllegalArgumentException) {
            throw CorruptionException("Cannot parse settings", e)
        }

    override suspend fun writeTo(t: AppSettings, output: OutputStream) {
        output.write(json.encodeToString(AppSettings.serializer(), t).encodeToByteArray())
    }
}
