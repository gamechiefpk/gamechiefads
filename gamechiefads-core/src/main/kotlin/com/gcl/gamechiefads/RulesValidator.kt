package com.gcl.gamechiefads

import org.json.JSONArray
import org.json.JSONObject

/**
 * Checks a rules JSON (the Firebase value `gamechief_ads_config`, the shared https file, or what you paste in the debug panel) BEFORE it is published.
 * The app ignores a wrong key or value quietly (fail open), so a typo like "everyNCall" simply does nothing: this tells you.
 * Pure logic. The same schema is in docs/gamechiefads-check.gradle (task gamechiefAdsValidateRules); a unit test keeps both equal.
 * Messages start with [ERROR] (ignored by the app, fix it) or [WARN] (probably fine, look at it).
 */
internal object RulesValidator {
    // ---- the schema (one line per entry; the Gradle script carries the same text, see schemaText())
    val TOP: Map<String, String> = linkedMapOf(
        "enabled" to "bool", "placements" to "object", "loaderTitle" to "string", "loaderMessage" to "string", "noAdMessage" to "string",
        "quietSecondsAfterAppOpen" to "int>=0", "maxAdsPerHour" to "int>=0", "maxAdsPerDay" to "int>=0", "tagBanners" to "bool", "autoBanner" to "bool", "autoBannerExclude" to "strings", "nativeUnitFallback" to "bool",
    )
    val PLACEMENT: Map<String, String> = linkedMapOf(
        "units" to "strings", "secondUnit" to "string", "everyNCalls" to "int>=1", "every" to "int>=0", "gap" to "int>=0",
        "enabled" to "bool", "mode" to "enum:mode", "double" to "bool", "auto" to "bool", "premiumGetsReward" to "bool",
        "bannerType" to "enum:bannerType", "nativeSize" to "string", "flooring" to "bool", "waterfall" to "enum:waterfall",
        "disabledUnits" to "strings", "skipAfterFails" to "int>=0", "skipForSec" to "int>0", "loaderTitle" to "string", "loaderMessage" to "string",
    )
    val ENUMS: Map<String, List<String>> = linkedMapOf(
        "mode" to listOf("preload", "on_demand", "ondemand", "on-demand"),
        "bannerType" to BannerType.entries.map { it.name },
        "waterfall" to WaterfallMode.entries.map { it.name },
    )
    val PLACEMENT_NAMES: List<String> = listOf(
        Placements.SPLASH, Placements.SPLASH_INTERSTITIAL, Placements.SPLASH_BANNER, Placements.APP_OPEN, Placements.BANNER, Placements.EXIT_BANNER,
        Placements.RANDOM, Placements.LANGUAGE_NATIVE, Placements.INTRO_NATIVE, Placements.INTRO_SLIDE_NATIVE, Placements.FULLSCREEN_NATIVE,
        Placements.LIST_NATIVE, Placements.REWARDED,
    )
    private val UNIT_ID = Regex("""ca-app-pub-\d{16}/\d{10}""")
    private const val GOOGLE_TEST_PREFIX = "ca-app-pub-3940256099942544/"

    /** The schema as the Groovy text kept inside docs/gamechiefads-check.gradle (a unit test compares it with the file). */
    fun schemaText(): String = buildString {
        fun map(name: String, m: Map<String, String>) {
            append("def $name = [\n")
            m.entries.forEach { append("    '${it.key}': '${it.value}',\n") }
            append("]\n")
        }
        map("gcaTop", TOP)
        map("gcaPlacement", PLACEMENT)
        append("def gcaEnums = [\n")
        ENUMS.entries.forEach { e -> append("    '${e.key}': [${e.value.joinToString(", ") { "'$it'" }}],\n") }
        append("]\n")
        append("def gcaPlacementNames = [${PLACEMENT_NAMES.joinToString(", ") { "'$it'" }}]\n")
    }

    fun validate(json: String?): List<String> {
        if (json.isNullOrBlank()) return listOf("[ERROR] The rules are empty.")
        val root = try { JSONObject(json) } catch (e: Exception) { return listOf("[ERROR] Not valid JSON: ${e.message?.lineSequence()?.firstOrNull()}") }
        val out = ArrayList<String>()
        for (k in root.keys()) {
            val type = TOP[k]
            if (type == null) { out += unknown("", k, TOP.keys); continue }
            if (k == "placements") continue
            typeProblem(k, root.opt(k), type)?.let { out += it }
        }
        val pl = root.opt("placements")
        if (pl != null && pl !is JSONObject) out += "[ERROR] \"placements\" must be an object like {\"random\":{...}}."
        if (pl is JSONObject) for (name in pl.keys()) {
            val o = pl.opt(name)
            if (name !in PLACEMENT_NAMES) out += "[WARN] placements.$name is not a built-in slot (${PLACEMENT_NAMES.joinToString()}): it only works if your config declares a custom spot with this name." + suggest(name, PLACEMENT_NAMES)
            if (o !is JSONObject) { out += "[ERROR] placements.$name must be an object."; continue }
            for (k in o.keys()) {
                val type = PLACEMENT[k]
                if (type == null) { out += unknown("placements.$name.", k, PLACEMENT.keys); continue }
                typeProblem("placements.$name.$k", o.opt(k), type)?.let { out += it }
                if (type == "strings") (o.opt(k) as? JSONArray)?.let { a ->
                    for (i in 0 until a.length()) {
                        val u = a.optString(i, "")
                        if (!u.startsWith(GOOGLE_TEST_PREFIX) && !UNIT_ID.matches(u)) out += "[WARN] placements.$name.$k[$i] \"$u\" does not look like an AdMob unit id (ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX)."
                    }
                }
            }
        }
        return out
    }

    private fun unknown(prefix: String, key: String, known: Collection<String>) =
        "[ERROR] Unknown key \"$prefix$key\": the app ignores it." + suggest(key, known)

    private fun suggest(key: String, known: Collection<String>): String {
        val best = known.map { it to distance(key.lowercase(), it.lowercase()) }.minByOrNull { it.second }
        return if (best != null && best.second <= 2) " Did you mean \"${best.first}\"?" else ""
    }

    private fun typeProblem(path: String, v: Any?, type: String): String? {
        fun isInt(x: Any?) = x is Number && x.toDouble() % 1.0 == 0.0
        return when {
            type == "bool" -> if (v is Boolean) null else "[ERROR] \"$path\" must be true or false (not a text in quotes)."
            type == "string" -> if (v is String) null else "[ERROR] \"$path\" must be a text."
            type == "strings" -> if (v is JSONArray && (0 until v.length()).all { v.opt(it) is String }) null else "[ERROR] \"$path\" must be a list of texts, e.g. [\"id1\", \"id2\"]."
            type == "int>=0" -> if (isInt(v) && (v as Number).toLong() >= 0) null else "[ERROR] \"$path\" must be a whole number, 0 or more (not a text in quotes)."
            type == "int>=1" -> if (isInt(v) && (v as Number).toLong() >= 1) null else "[ERROR] \"$path\" must be a whole number, 1 or more."
            type == "int>0" -> if (isInt(v) && (v as Number).toLong() > 0) null else "[ERROR] \"$path\" must be a whole number above 0."
            type.startsWith("enum:") -> {
                val allowed = ENUMS.getValue(type.removePrefix("enum:"))
                if (v is String && allowed.any { it.equals(v.trim().replace('-', '_'), true) || it.equals(v.trim(), true) }) null
                else "[ERROR] \"$path\" must be one of ${allowed.joinToString()}." + (if (v is String) suggest(v, allowed) else "")
            }
            else -> null
        }
    }

    /** Edit distance (small strings). */
    fun distance(a: String, b: String): Int {
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) for (j in 1..b.length)
            d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        return d[a.length][b.length]
    }
}
