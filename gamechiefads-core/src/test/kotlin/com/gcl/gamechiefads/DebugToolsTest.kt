package com.gcl.gamechiefads

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The QA tools of the debug panel: faults on every request, and "make the next random ad due". */
@OptIn(ExperimentalCoroutinesApi::class)
class DebugToolsTest {
    private class Spy : InterstitialListener {
        val calls = mutableListOf<String>()
        override fun onNotShown(reason: String) { calls += "not:$reason" }
        override fun onComplete(wasShown: Boolean) { calls += "complete:$wasShown" }
    }

    private fun TestScope.rig() = Rig(this, AdsConfig.builder().randomInterstitialUnits("a").minGapSeconds(0).everyNCalls(3).tierTimeoutMs(3_000).build())

    @Test fun noFillFaultMeansNoRequestReachesTheSdkAndTheAppMovesOn() = runTest {
        val r = rig(); r.fault = DebugFault.NO_FILL
        val s = Spy()
        r.interstitial.makeNextClickDue()
        r.interstitial.showRandom(r.activity, s, false); advanceUntilIdle()
        assertTrue(r.loads.isEmpty())
        assertEquals(listOf("not:no fill", "complete:false"), s.calls)
    }

    @Test fun slowFaultLongerThanTheTierTimeoutGivesNoAdAndNeverHangs() = runTest {
        val r = rig(); r.fault = DebugFault.SLOW
        val s = Spy()
        r.interstitial.makeNextClickDue()
        r.interstitial.showRandom(r.activity, s, false); advanceUntilIdle()
        assertTrue(r.loads.isEmpty())
        assertEquals("complete:false", s.calls.last())
    }

    @Test fun faultNoneLoadsNormally() = runTest {
        val r = rig()
        r.interstitial.makeNextClickDue()
        r.interstitial.showRandom(r.activity, null, false); advanceUntilIdle()
        assertEquals(listOf("a"), r.loads)
    }

    @Test fun makeNextClickDueSkipsTheEveryNWait() = runTest {
        val r = rig(); val s = Spy()
        r.interstitial.showRandom(r.activity, s, false); advanceUntilIdle()      // click 1 of 3
        assertEquals(listOf("not:DENY_EVERY_N", "complete:false"), s.calls)
        r.interstitial.makeNextClickDue()
        r.interstitial.showRandom(r.activity, null, false); advanceUntilIdle()   // now due
        assertEquals(listOf("a"), r.loads)
    }

    @Test fun resetPacingClearsGapScreensAndQuietTime() {
        val st = AdState()
        st.markShown(500); st.markAppOpenClosed(600); st.onScreenResumed()
        st.resetPacing()
        assertEquals(null, st.lastShownAtMs.value)
        assertEquals(null, st.lastAppOpenClosedAtMs.value)
        assertEquals(0, st.screensSinceAd.value)
    }

    @Test fun noFillCooldownListsWhatIsWaitingAndCanBeCleared() {
        var now = 0L
        val c = NoFillCooldown({ now }, { 60 })
        c.recordFail("random")
        now = 10_000
        assertEquals(mapOf("random" to 50_000L), c.waiting())
        c.clear()
        assertTrue(c.waiting().isEmpty())
    }
}
