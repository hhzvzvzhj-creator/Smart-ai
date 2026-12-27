package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CityPreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "smart_ai_prefs")

data class UserPrefsState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val languageCode: String = "en",
    val voiceLanguageCode: String = "en-US",
    val voiceSpeed: Float = 1.0f,
    val autoReadReplies: Boolean = true,
    val memoryEnabled: Boolean = true,
    val displayName: String = "Explorer",
    val notificationsEnabled: Boolean = true,
    val selectedCity: String = "Islamabad",
    val selectedRegion: String = "Pakistan",
    val selectedLat: Double = 33.6844,
    val selectedLon: Double = 73.0479,
    val savedVillagePins: List<CityPreset> = emptyList(),
    val lastOwnerUid: String = "",
    val lastTab: String = "HOME",
    val lastSubScreen: String = "NONE",
    val lastConversationId: Long = -1L,
    val lastChatDraft: String = "",
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val AUTO_READ = booleanPreferencesKey("auto_read_replies")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val CITY = stringPreferencesKey("selected_city")
        val REGION = stringPreferencesKey("selected_region")
        val LAT = doublePreferencesKey("selected_lat")
        val LON = doublePreferencesKey("selected_lon")
        val SAVED_VILLAGE_PINS = stringPreferencesKey("saved_village_pins")
        val LAST_OWNER_UID = stringPreferencesKey("last_owner_uid")
        val LAST_TAB = stringPreferencesKey("last_tab")
        val LAST_SUBSCREEN = stringPreferencesKey("last_subscreen")
        val LAST_CONV_ID = longPreferencesKey("last_conv_id")
        val LAST_CHAT_DRAFT = stringPreferencesKey("last_chat_draft")
    }

    val prefsFlow: Flow<UserPrefsState> = context.dataStore.data.map { prefs ->
        UserPrefsState(
            themeMode = ThemeMode.entries.firstOrNull {
                it.name == prefs[Keys.THEME_MODE]
            } ?: ThemeMode.DARK,
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            voiceLanguageCode = prefs[Keys.VOICE_LANGUAGE] ?: "en-US",
            voiceSpeed = prefs[Keys.VOICE_SPEED] ?: 1.0f,
            autoReadReplies = prefs[Keys.AUTO_READ] ?: true,
            memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
            displayName = prefs[Keys.DISPLAY_NAME] ?: "Explorer",
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            selectedCity = prefs[Keys.CITY] ?: "Islamabad",
            selectedRegion = prefs[Keys.REGION] ?: "Pakistan",
            selectedLat = prefs[Keys.LAT] ?: 33.6844,
            selectedLon = prefs[Keys.LON] ?: 73.0479,
            savedVillagePins = decodeVillagePins(prefs[Keys.SAVED_VILLAGE_PINS]),
            lastOwnerUid = prefs[Keys.LAST_OWNER_UID] ?: "",
            lastTab = prefs[Keys.LAST_TAB] ?: "HOME",
            lastSubScreen = prefs[Keys.LAST_SUBSCREEN] ?: "NONE",
            lastConversationId = prefs[Keys.LAST_CONV_ID] ?: -1L,
            lastChatDraft = prefs[Keys.LAST_CHAT_DRAFT] ?: "",
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguageCode(code: String) {
        context.dataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun setVoiceLanguage(locale: String) {
        context.dataStore.edit { it[Keys.VOICE_LANGUAGE] = locale }
    }

    suspend fun setVoiceSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.VOICE_SPEED] = speed.coerceIn(0.6f, 1.8f) }
    }

    suspend fun setAutoReadReplies(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_READ] = enabled }
    }

    suspend fun setMemoryEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MEMORY_ENABLED] = enabled }
    }

    suspend fun setDisplayName(name: String) {
        context.dataStore.edit { it[Keys.DISPLAY_NAME] = name.trim().ifEmpty { "Explorer" } }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun setSelectedLocation(city: String, region: String, lat: Double, lon: Double) {
        context.dataStore.edit {
            it[Keys.CITY] = city
            it[Keys.REGION] = region
            it[Keys.LAT] = lat
            it[Keys.LON] = lon
        }
    }

    suspend fun setLastOwnerUid(uid: String) {
        context.dataStore.edit { it[Keys.LAST_OWNER_UID] = uid }
    }

    suspend fun setLastResumeState(tab: String, subScreen: String, conversationId: Long, chatDraft: String) {
        context.dataStore.edit {
            it[Keys.LAST_TAB] = tab
            it[Keys.LAST_SUBSCREEN] = subScreen
            it[Keys.LAST_CONV_ID] = conversationId
            it[Keys.LAST_CHAT_DRAFT] = chatDraft
        }
    }

    suspend fun setLastChatDraft(draft: String) {
        context.dataStore.edit { it[Keys.LAST_CHAT_DRAFT] = draft }
    }

    suspend fun saveVillagePin(pin: CityPreset) {
        val cleanName = pin.name.trim()
        if (cleanName.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = decodeVillagePins(prefs[Keys.SAVED_VILLAGE_PINS])
                .filterNot { it.name.equals(cleanName, ignoreCase = true) }
            val updated = listOf(pin.copy(name = cleanName)) + current
            prefs[Keys.SAVED_VILLAGE_PINS] = encodeVillagePins(updated)
        }
    }

    suspend fun removeVillagePin(name: String) {
        val cleanName = name.trim()
        context.dataStore.edit { prefs ->
            val updated = decodeVillagePins(prefs[Keys.SAVED_VILLAGE_PINS])
                .filterNot { it.name.equals(cleanName, ignoreCase = true) }
            prefs[Keys.SAVED_VILLAGE_PINS] = encodeVillagePins(updated)
        }
    }

    private fun decodeVillagePins(raw: String?): List<CityPreset> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    val lat = obj.optDouble("lat", Double.NaN)
                    val lon = obj.optDouble("lon", Double.NaN)
                    if (name.isNotEmpty() && !lat.isNaN() && !lon.isNaN()) {
                        add(
                            CityPreset(
                                name = name,
                                region = obj.optString("region", "Saved Map Pin"),
                                latitude = lat,
                                longitude = lon,
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeVillagePins(pins: List<CityPreset>): String {
        val array = JSONArray()
        pins.forEach { pin ->
            array.put(
                JSONObject().apply {
                    put("name", pin.name)
                    put("region", pin.region)
                    put("lat", pin.latitude)
                    put("lon", pin.longitude)
                }
            )
        }
        return array.toString()
    }
}
