package com.y700.gamehz

enum class GameUltraHdMode { INHERIT, FORCE_ON, FORCE_OFF }

data class GameProfile(
    val packageName: String,
    val gameHz: Float? = null,
    val ultraHdMode: GameUltraHdMode = GameUltraHdMode.INHERIT,
    val ultraHdInterp: Boolean? = null,
    val ultraHdUpscale: Boolean? = null
) {
    fun isDefault(): Boolean =
        gameHz == null &&
            ultraHdMode == GameUltraHdMode.INHERIT &&
            ultraHdInterp == null &&
            ultraHdUpscale == null
}

object GameProfileCodec {

    private const val NULL_TOKEN = "-"
    private val PKG_REGEX = Regex("^[a-zA-Z0-9._-]+$")
    private val VALID_HZ = setOf(60f, 90f, 120f, 144f, 165f)

    fun encode(profiles: Map<String, GameProfile>): String =
        profiles.entries
            .filter { it.key.isNotBlank() && !it.value.isDefault() }
            .sortedBy { it.key }
            .joinToString("\n") { (pkg, profile) ->
                val normalized = profile.copy(packageName = pkg)
                buildString {
                    append(pkg)
                    append('|')
                    append(formatFloat(normalized.gameHz))
                    append('|')
                    append(normalized.ultraHdMode.name)
                    append('|')
                    append(formatBool(normalized.ultraHdInterp))
                    append('|')
                    append(formatBool(normalized.ultraHdUpscale))
                }
            }

    fun decode(raw: String): Map<String, GameProfile> {
        val result = LinkedHashMap<String, GameProfile>()
        raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { line ->
                val parts = line.split('|')
                if (parts.size != 5) return@forEach
                val pkg = parts[0].trim()
                if (pkg.isEmpty() || !PKG_REGEX.matches(pkg)) return@forEach
                val profile = GameProfile(
                    packageName = pkg,
                    gameHz = parseHz(parts[1]),
                    ultraHdMode = parseMode(parts[2]),
                    ultraHdInterp = parseBool(parts[3]),
                    ultraHdUpscale = parseBool(parts[4])
                )
                if (profile.isDefault()) return@forEach
                result[pkg] = profile
            }
        return result
    }

    private fun formatFloat(value: Float?): String {
        if (value == null) return NULL_TOKEN
        return if (value % 1f == 0f) value.toInt().toString() else value.toString()
    }

    private fun formatBool(value: Boolean?): String =
        when (value) {
            true -> "1"
            false -> "0"
            null -> NULL_TOKEN
        }

    private fun parseHz(token: String): Float? {
        val trimmed = token.trim()
        if (trimmed.isEmpty() || trimmed == NULL_TOKEN) return null
        val value = trimmed.toFloatOrNull() ?: return null
        return if (VALID_HZ.contains(value)) value else null
    }

    private fun parseMode(token: String): GameUltraHdMode {
        val trimmed = token.trim()
        return GameUltraHdMode.entries.firstOrNull { it.name == trimmed }
            ?: GameUltraHdMode.INHERIT
    }

    private fun parseBool(token: String): Boolean? =
        when (token.trim()) {
            "1" -> true
            "0" -> false
            else -> null
        }
}

object GameProfilePolicy {

    val GAME_HZ_OPTIONS: List<Float> = listOf(120f, 144f, 165f)

    fun effectiveConfig(
        base: PolicyConfig,
        foregroundPkg: String?,
        profiles: Map<String, GameProfile>
    ): PolicyConfig {
        if (foregroundPkg.isNullOrBlank()) return base
        val profile = profiles[foregroundPkg] ?: return base
        val ultraHdEnabled = when (profile.ultraHdMode) {
            GameUltraHdMode.FORCE_ON -> true
            GameUltraHdMode.FORCE_OFF -> false
            GameUltraHdMode.INHERIT -> base.ultraHdEnabled
        }
        return base.copy(
            gameHz = profile.gameHz ?: base.gameHz,
            ultraHdEnabled = ultraHdEnabled,
            ultraHdInterp = profile.ultraHdInterp ?: base.ultraHdInterp,
            ultraHdUpscale = profile.ultraHdUpscale ?: base.ultraHdUpscale
        )
    }

    fun formatSummary(profile: GameProfile): String {
        if (profile.isDefault()) return "기본값 사용"
        val parts = mutableListOf<String>()
        profile.gameHz?.let { parts.add("${formatHz(it)}Hz") }
        when (profile.ultraHdMode) {
            GameUltraHdMode.FORCE_ON -> parts.add("Ultra HD 강제 ON")
            GameUltraHdMode.FORCE_OFF -> parts.add("Ultra HD 강제 OFF")
            GameUltraHdMode.INHERIT -> Unit
        }
        profile.ultraHdInterp?.let { parts.add("보간 ${onOff(it)}") }
        profile.ultraHdUpscale?.let { parts.add("업스케일 ${onOff(it)}") }
        return if (parts.isEmpty()) "기본값 사용" else parts.joinToString(" · ")
    }

    private fun formatHz(hz: Float): String =
        if (hz % 1f == 0f) hz.toInt().toString() else hz.toString()

    private fun onOff(value: Boolean): String = if (value) "ON" else "OFF"
}
