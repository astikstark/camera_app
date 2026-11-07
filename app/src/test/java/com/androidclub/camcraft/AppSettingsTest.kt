package com.androidclub.camcraft

import com.androidclub.camcraft.data.model.AppSettings
import com.androidclub.camcraft.data.model.FlashModeOption
import com.androidclub.camcraft.data.model.SaveLocationMode
import com.androidclub.camcraft.data.model.SelfTimerOption
import org.junit.Assert.assertEquals
import org.junit.Test

class AppSettingsTest {

    @Test
    fun defaultSettings_pointToMediaStoreCamCraft() {
        val settings = AppSettings()
        assertEquals(SaveLocationMode.PUBLIC_MEDIASTORE, settings.saveLocationMode)
        assertEquals(FlashModeOption.AUTO, settings.flashMode)
        assertEquals(SelfTimerOption.OFF, settings.selfTimer)
    }

    @Test
    fun flashAndTimerCycleOrder_isConsistent() {
        assertEquals(FlashModeOption.ON, FlashModeOption.AUTO.next())
        assertEquals(FlashModeOption.OFF, FlashModeOption.ON.next())
        assertEquals(FlashModeOption.AUTO, FlashModeOption.OFF.next())

        assertEquals(SelfTimerOption.THREE_SEC, SelfTimerOption.OFF.next())
        assertEquals(SelfTimerOption.FIVE_SEC, SelfTimerOption.THREE_SEC.next())
        assertEquals(SelfTimerOption.TEN_SEC, SelfTimerOption.FIVE_SEC.next())
        assertEquals(SelfTimerOption.OFF, SelfTimerOption.TEN_SEC.next())
    }
}
