package com.y700.gamehz

data class SettingWrite(val namespace: String, val key: String, val value: String)

object UserServiceCommandPolicy {

    val PRIMARY_FOCUS_DUMPSYS_CMD: List<String> = listOf("dumpsys", "window", "displays")

    val FALLBACK_FOCUS_DUMPSYS_CMD: List<String> = listOf("dumpsys", "window")

    val ALLOWED_NAMESPACES: Set<String> = setOf("system", "global", "secure")

    val SAFE_KEY_REGEX: Regex = Regex("^[a-zA-Z0-9._-]+$")

    val SAFE_VALUE_REGEX: Regex = Regex("^[a-zA-Z0-9._+-]+$")

    fun validateWrite(write: SettingWrite): String? {
        if (write.namespace !in ALLOWED_NAMESPACES) {
            return "Invalid namespace: ${write.namespace}. Allowed: ${ALLOWED_NAMESPACES.joinToString(", ")}"
        }
        if (!SAFE_KEY_REGEX.matches(write.key)) {
            return "Invalid key: ${write.key}. Only letters, digits, '.', '_' and '-' are allowed."
        }
        if (!SAFE_VALUE_REGEX.matches(write.value)) {
            return "Invalid value: ${write.value}. Only letters, digits, '.', '_', '+' and '-' are allowed."
        }
        return null
    }

    fun buildSettingsCommand(writes: List<SettingWrite>): List<String> {
        if (writes.isEmpty()) return emptyList()
        for (write in writes) {
            val err = validateWrite(write)
            if (err != null) throw IllegalArgumentException(err)
        }
        if (writes.size == 1) {
            val w = writes[0]
            return listOf("settings", "put", w.namespace, w.key, w.value)
        }
        val joined = writes.joinToString(" && ") { "settings put ${it.namespace} ${it.key} ${it.value}" }
        return listOf("sh", "-c", joined)
    }

    fun buildRefreshRateWrites(hzFormatted: String, writeAllRates: Boolean, writePeakRate: Boolean): List<SettingWrite> {
        val writes = mutableListOf<SettingWrite>()
        if (writeAllRates) {
            writes += SettingWrite("system", "key_all_rates", hzFormatted)
        }
        if (writePeakRate) {
            writes += SettingWrite("system", "peak_refresh_rate", hzFormatted)
        }
        return writes
    }

    fun buildUltraHdSwitchWrites(enabled: Boolean, interpF: Int, upscaleF: Int): List<SettingWrite> {
        val interpValue = if (enabled && interpF > 0) "1" else "0"
        val upscaleValue = if (enabled && upscaleF > 0) "1" else "0"
        return listOf(
            SettingWrite("global", "key_game_assistant_switch_interpf", interpValue),
            SettingWrite("global", "key_game_assistant_switch_upscalef", upscaleValue)
        )
    }
}
