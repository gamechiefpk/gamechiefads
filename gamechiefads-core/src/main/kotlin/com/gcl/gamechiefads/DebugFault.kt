package com.gcl.gamechiefads

/**
 * QA only (debug builds, never in release): makes every ad request behave badly so you can test the failure paths without
 * turning the phone offline. Set it with [GamechiefAds.setDebugFault].
 */
enum class DebugFault {
    /** Normal. */
    NONE,

    /** Every request finds no ad (like offline or no fill): tests the no-ad message, the 60 s wait and fail-open screens. */
    NO_FILL,

    /** Every request is delayed 8 seconds before the real request: tests time limits and the loading dialog on a slow network. */
    SLOW,
}
