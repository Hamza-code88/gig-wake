package com.hamzacode.gigwake

import com.hamzacode.gigwake.data.FilterDecision
import com.hamzacode.gigwake.data.GigWakeSettings
import com.hamzacode.gigwake.logic.NotificationFilterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationFilterEngineTest {

    private val defaultSettings = GigWakeSettings(
        isArmed = true,
        alwaysArmed = false,
        scheduleStartMinutes = 23 * 60,
        scheduleEndMinutes = 7 * 60,
        watchedPackages = setOf("com.fiverr.fiverr")
    )

    @Test
    fun overnightSchedule_handlesMidnightWrapCorrectly() {
        assertTrue(NotificationFilterEngine.isWithinArmedHours(23 * 60, false, 23 * 60, 7 * 60))
        assertTrue(NotificationFilterEngine.isWithinArmedHours(2 * 60 + 15, false, 23 * 60, 7 * 60))
        assertTrue(NotificationFilterEngine.isWithinArmedHours(6 * 60 + 59, false, 23 * 60, 7 * 60))
        assertFalse(NotificationFilterEngine.isWithinArmedHours(7 * 60, false, 23 * 60, 7 * 60))
        assertFalse(NotificationFilterEngine.isWithinArmedHours(15 * 60, false, 23 * 60, 7 * 60))
        assertFalse(NotificationFilterEngine.isWithinArmedHours(22 * 60 + 59, false, 23 * 60, 7 * 60))
    }

    @Test
    fun clientMessage_duringNight_triggersAlarm() {
        val result = NotificationFilterEngine.evaluate(
            packageName = "com.fiverr.fiverr",
            title = "New message from john_client",
            text = "Can you update the design before morning?",
            subText = "",
            nowMinutes = 1 * 60 + 30,
            settings = defaultSettings
        )
        assertEquals(FilterDecision.ALARM_RANG, result.decision)
    }

    @Test
    fun promoContainingOrderWord_neverRings() {
        val result = NotificationFilterEngine.evaluate(
            packageName = "com.fiverr.fiverr",
            title = "Weekend Promo: 20% off",
            text = "Get a discount on your next order today!",
            subText = "",
            nowMinutes = 2 * 60,
            settings = defaultSettings
        )
        assertEquals(FilterDecision.IGNORED_FILTER, result.decision)
    }

    @Test
    fun clientMessage_outsideArmedHours_loggedSilently() {
        val result = NotificationFilterEngine.evaluate(
            packageName = "com.fiverr.fiverr",
            title = "New message from client",
            text = "Hello",
            subText = "",
            nowMinutes = 14 * 60,
            settings = defaultSettings
        )
        assertEquals(FilterDecision.OUTSIDE_HOURS, result.decision)
    }

    @Test
    fun alwaysArmed_ringsDuringDaytime() {
        val alwaysSettings = defaultSettings.copy(alwaysArmed = true)
        val result = NotificationFilterEngine.evaluate(
            packageName = "com.fiverr.fiverr",
            title = "New order received",
            text = "Buyer placed an order",
            subText = "",
            nowMinutes = 14 * 60,
            settings = alwaysSettings
        )
        assertEquals(FilterDecision.ALARM_RANG, result.decision)
    }

    @Test
    fun unselectedApp_isNotWatched() {
        val result = NotificationFilterEngine.evaluate(
            packageName = "com.random.game",
            title = "New message",
            text = "Special offer",
            subText = "",
            nowMinutes = 2 * 60,
            settings = defaultSettings
        )
        assertEquals(FilterDecision.NOT_WATCHED, result.decision)
    }
}
