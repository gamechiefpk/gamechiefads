package com.gcl.gamechiefads

import org.json.JSONArray
import org.json.JSONObject

/**
 * Applies an optional JSON string (Firebase Remote Config value) over a base [AdsConfig]:
 * {"enabled":true,"placements":{"random":{"units":["a","b"],"every":3,"gap":30,"enabled":true,"mode":"preload"}}}
 * Fail open: null/blank/invalid JSON or bad single values leave the base config untouched.
 * Only existing placements are changed; a remote string can never add a new placement.
 */
internal object RemoteOverrides {

    fun apply(base: AdsConfig, json: String?): AdsConfig {
        if (json.isNullOrBlank()) return base
        val root = try { JSONObject(json) } catch (e: Exception) { return base }
        val allEnabled = if (root.opt("enabled") is Boolean) root.getBoolean("enabled") else true
        val remote = root.optJSONObject("placements")
        val merged = base.placements.mapValues { (name, p) ->
            val patched = remote?.optJSONObject(name)?.let { patch(p, it) } ?: p
            if (allEnabled) patched else patched.copy(enabled = false)
        }
        val title = if (root.has("loaderTitle")) root.optString("loaderTitle").takeIf { it.isNotBlank() } else base.loaderTitle
        val message = if (root.has("loaderMessage")) root.optString("loaderMessage").takeIf { it.isNotBlank() } else base.loaderMessage
        val noAd = if (root.has("noAdMessage")) root.optString("noAdMessage").takeIf { it.isNotBlank() } else base.noAdMessage
        val quiet = (root.opt("quietSecondsAfterAppOpen") as? Number)?.toInt()?.takeIf { it >= 0 } ?: base.quietSecondsAfterAppOpen
        return base.copy(
            maxAdsPerHour = (root.opt("maxAdsPerHour") as? Number)?.toInt()?.takeIf { it >= 0 } ?: base.maxAdsPerHour,
            maxAdsPerDay = (root.opt("maxAdsPerDay") as? Number)?.toInt()?.takeIf { it >= 0 } ?: base.maxAdsPerDay,
            placements = merged, loaderTitle = title, loaderMessage = message,
            enabled = if (root.opt("enabled") is Boolean) allEnabled else base.enabled, // a layer without the key keeps the earlier answer
            noAdMessage = noAd, quietSecondsAfterAppOpen = quiet,
            autoBanner = if (root.opt("autoBanner") is Boolean) root.getBoolean("autoBanner") else base.autoBanner,
            autoBannerExclude = stringList(root.optJSONArray("autoBannerExclude"))?.toSet() ?: base.autoBannerExclude,
            tagBanners = if (root.opt("tagBanners") is Boolean) root.getBoolean("tagBanners") else base.tagBanners,
            nativeUnitFallback = if (root.opt("nativeUnitFallback") is Boolean) root.getBoolean("nativeUnitFallback") else base.nativeUnitFallback,
        )
    }

    private fun patch(p: PlacementConfig, o: JSONObject): PlacementConfig {
        var r = p
        stringList(o.optJSONArray("units"))?.let { if (it.isNotEmpty()) r = r.copy(units = it) }
        o.optString("secondUnit", "").takeIf { it.isNotBlank() }?.let { r = r.copy(secondUnit = it) }
        (o.opt("everyNCalls") as? Number)?.toInt()?.takeIf { it >= 1 }?.let { r = r.copy(everyNCalls = it) }
        nonNegativeInt(o, "every")?.let { r = r.copy(everyNScreens = it) }
        nonNegativeInt(o, "gap")?.let { r = r.copy(minGapSeconds = it) }
        if (o.opt("enabled") is Boolean) r = r.copy(enabled = o.getBoolean("enabled"))
        parseMode(o.optString("mode", ""))?.let { r = r.copy(mode = it) }
        if (o.opt("double") is Boolean) r = r.copy(doubleRemote = o.getBoolean("double")) // the owner's master switch
        if (o.opt("auto") is Boolean) r = r.copy(autoShow = o.getBoolean("auto"))
        if (o.opt("premiumGetsReward") is Boolean) r = r.copy(premiumGetsReward = o.getBoolean("premiumGetsReward"))
        parseEnum<BannerType>(o.optString("bannerType", ""))?.let { r = r.copy(bannerType = it) }
        o.optString("nativeSize", "").trim().lowercase().takeIf { it.isNotEmpty() && it.length <= 20 }?.let { r = r.copy(nativeSize = it) }
        if (o.opt("flooring") is Boolean) r = r.copy(flooring = o.getBoolean("flooring"))
        parseEnum<WaterfallMode>(o.optString("waterfall", ""))?.let { r = r.copy(waterfall = it) }
        o.optJSONArray("disabledUnits")?.let { r = r.copy(disabledUnits = stringList(it).orEmpty().toSet()) }
        nonNegativeInt(o, "skipAfterFails")?.let { r = r.copy(skipAfterFails = it) }
        nonNegativeInt(o, "skipForSec")?.takeIf { it > 0 }?.let { r = r.copy(skipForSeconds = it) }
        if (o.has("loaderTitle")) r = r.copy(loaderTitle = o.optString("loaderTitle").takeIf { it.isNotBlank() })
        if (o.has("loaderMessage")) r = r.copy(loaderMessage = o.optString("loaderMessage").takeIf { it.isNotBlank() })
        return r
    }

    private fun stringList(a: JSONArray?): List<String>? {
        a ?: return null
        return (0 until a.length()).mapNotNull { a.optString(it, "").takeIf(String::isNotBlank) }
    }

    private fun nonNegativeInt(o: JSONObject, key: String): Int? {
        val v = o.opt(key) as? Number ?: return null
        return v.toInt().takeIf { it >= 0 }
    }

    private inline fun <reified E : Enum<E>> parseEnum(s: String): E? =
        enumValues<E>().firstOrNull { it.name.equals(s.trim().replace('-', '_'), ignoreCase = true) }

    private fun parseMode(s: String): AdMode? = when (s.lowercase()) {
        "preload" -> AdMode.PRELOAD
        "on_demand", "ondemand", "on-demand" -> AdMode.ON_DEMAND
        else -> null
    }
}
