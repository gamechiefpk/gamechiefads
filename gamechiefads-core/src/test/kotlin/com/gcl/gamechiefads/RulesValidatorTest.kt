package com.gcl.gamechiefads

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules checker: catches the typos the app would ignore quietly, and the Gradle copy of its schema never drifts. */
class RulesValidatorTest {
    private fun errors(json: String) = RulesValidator.validate(json).filter { it.startsWith("[ERROR]") }
    private fun repoFile(path: String): File = listOf(File(path), File("../$path")).first { it.exists() }

    @Test fun aGoodFileHasNothingToReport() {
        val ok = """{"enabled":true,"placements":{"random":{"units":["ca-app-pub-3940256099942544/1033173712"],"every":3,"gap":30,"double":true,"mode":"preload"},"banner":{"bannerType":"collapsible_bottom"}}}"""
        assertEquals(emptyList<String>(), RulesValidator.validate(ok))
    }

    @Test fun aTypoedKeyIsAnErrorWithASuggestion() {
        val r = errors("""{"placements":{"random":{"everyNCall":3}}}""")
        assertEquals(1, r.size)
        assertTrue(r[0], r[0].contains("Did you mean \"everyNCalls\""))
        assertTrue(errors("""{"enable":false}""")[0].contains("Did you mean \"enabled\""))
    }

    @Test fun wrongTypesAreErrors() {
        assertEquals(1, errors("""{"placements":{"random":{"double":"true"}}}""").size)   // a text instead of a boolean
        assertEquals(1, errors("""{"placements":{"random":{"gap":"30"}}}""").size)
        assertEquals(1, errors("""{"placements":{"random":{"everyNCalls":0}}}""").size)
        assertEquals(1, errors("""{"placements":{"random":{"units":"abc"}}}""").size)
        assertEquals(1, errors("""{"placements":{"banner":{"bannerType":"collapsible"}}}""").size)   // not an enum value
        assertEquals(1, errors("""{"placements":[]}""").size)
    }

    @Test fun anUnknownSlotNameIsOnlyAWarning() {
        val r = RulesValidator.validate("""{"placements":{"after_save":{"enabled":false}}}""")
        assertEquals(1, r.size); assertTrue(r[0].startsWith("[WARN]"))
        assertTrue(RulesValidator.validate("""{"placements":{"rnadom":{}}}""")[0].contains("Did you mean \"random\""))
    }

    @Test fun brokenJsonOrEmptyIsAnError() {
        assertEquals(1, errors("{not json").size)
        assertEquals(1, errors("").size)
    }

    @Test fun unitIdsThatDoNotLookRealAreWarned() {
        val r = RulesValidator.validate("""{"placements":{"random":{"units":["abc"]}}}""")
        assertTrue(r.single().startsWith("[WARN]"))
    }

    @Test fun everyKeyOfTheLibraryParserIsInTheSchema() {
        // the keys RemoteOverrides reads must all be known, or a valid file would be reported as an error
        val src = repoFile("gamechiefads-core/src/main/kotlin/com/gcl/gamechiefads/RemoteOverrides.kt").readText()
        val read = Regex("""(?:o|root)\.(?:opt|optString|optJSONArray|optJSONObject|has|getBoolean)\("(\w+)"""").findAll(src).map { it.groupValues[1] }.toSet() +
            Regex("""(?:nonNegativeInt|stringList)\((?:o|root)?,? ?"(\w+)"""").findAll(src).map { it.groupValues[1] }
        val known = RulesValidator.TOP.keys + RulesValidator.PLACEMENT.keys
        assertTrue("keys read by RemoteOverrides but missing in the schema: ${read - known}", (read - known).isEmpty())
    }

    @Test fun theShippedExampleFilesAreValid() {
        for (f in listOf("docs/firebase/gamechief_ads_config.json", "docs/ads_rules.example.json")) {
            assertEquals(f, emptyList<String>(), errors(repoFile(f).readText()))
        }
    }

    @Test fun theGradleScriptCarriesTheSameSchema() {
        val script = repoFile("docs/gamechiefads-check.gradle").readText().replace("\r\n", "\n")
        assertFalse("the schema block is missing", !script.contains("// RULES-SCHEMA-BEGIN"))
        assertTrue("docs/gamechiefads-check.gradle schema differs from RulesValidator.schemaText():\n${RulesValidator.schemaText()}", script.contains(RulesValidator.schemaText()))
    }
}
