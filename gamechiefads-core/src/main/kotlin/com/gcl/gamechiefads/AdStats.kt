package com.gcl.gamechiefads

/**
 * Fill and speed of every placement and every ad unit since the app started (memory only, nothing is sent anywhere), for the debug panel's Health tab:
 * a weak floor shows up at a glance. A unit that did not answer in time counts as a miss. Pure logic.
 */
internal class AdStats {
    private class Count { var tries = 0; var fills = 0; var fillMs = 0L; var lastMs = -1L }

    private val passes = LinkedHashMap<String, Count>()
    private val units = LinkedHashMap<String, LinkedHashMap<String, Count>>()

    @Synchronized
    fun recordPass(placement: String, filled: Boolean, ms: Long) = add(passes.getOrPut(placement) { Count() }, filled, ms)

    @Synchronized
    fun recordUnit(placement: String, unit: String, filled: Boolean, ms: Long) =
        add(units.getOrPut(placement) { LinkedHashMap() }.getOrPut(unit) { Count() }, filled, ms)

    @Synchronized
    fun clear() { passes.clear(); units.clear() }

    /** Readable lines: one per placement, its units indented below. A unit with 5+ tries and under 30% fill is marked WEAK. */
    @Synchronized
    fun lines(): List<String> {
        if (passes.isEmpty() && units.isEmpty()) return listOf("No ad was requested yet in this session. Use the Test tab, then come back.")
        val out = ArrayList<String>()
        for (name in (passes.keys + units.keys).distinct()) {
            passes[name]?.let { out += "$name: ${text(it)}" } ?: run { out += name }
            units[name]?.forEach { (u, c) ->
                val weak = if (c.tries >= 5 && c.fills * 100 / c.tries < 30) "   WEAK: consider another unit id" else ""
                out += "    ${shortUnit(u)}  ${text(c)}$weak"
            }
        }
        return out
    }

    private fun add(c: Count, filled: Boolean, ms: Long) {
        c.tries++
        c.lastMs = ms
        if (filled) { c.fills++; c.fillMs += ms }
    }

    private fun text(c: Count): String {
        val rate = if (c.tries == 0) 0 else c.fills * 100 / c.tries
        val avg = if (c.fills == 0) "-" else "${c.fillMs / c.fills} ms"
        return "${c.tries} requests, ${c.fills} filled ($rate%), average $avg, last ${if (c.lastMs < 0) "-" else "${c.lastMs} ms"}"
    }

    private fun shortUnit(u: String) = if (u.length > 18) "..." + u.takeLast(15) else u
}
