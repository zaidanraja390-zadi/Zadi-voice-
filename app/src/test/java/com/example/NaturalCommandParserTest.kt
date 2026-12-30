package com.example

import com.example.data.ZadiAction
import com.example.engine.NaturalCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NaturalCommandParserTest {

    private val parser = NaturalCommandParser()

    @Test
    fun parsesEnglishAndHindiOpenApp() {
        assertEquals(listOf(ZadiAction.OpenApp("YouTube")), parser.parse("Open YouTube"))
        assertEquals(listOf(ZadiAction.OpenApp("YouTube")), parser.parse("YouTube खोलो"))
        assertEquals(listOf(ZadiAction.OpenGallery), parser.parse("गैलरी खोलो"))
    }

    @Test
    fun parsesMultiStepHindiCommand() {
        val actions = parser.parse("YouTube खोलो और नीचे स्क्रॉल करो।")
        assertEquals(2, actions.size)
        assertEquals(ZadiAction.OpenApp("YouTube"), actions[0])
        assertEquals(ZadiAction.ScrollDown, actions[1])
    }

    @Test
    fun parsesEmergencyStopAndWakePhrase() {
        assertEquals(listOf(ZadiAction.EmergencyStop), parser.parse("Stop Zadi"))
        assertEquals(listOf(ZadiAction.WakeAcknowledge), parser.parse("Hey Zadi"))
        assertEquals(listOf(ZadiAction.OpenApp("Chrome")), parser.parse("Hey Zadi open Chrome"))
    }

    @Test
    fun parsesNavigationVolumeFlashlightAndLock() {
        assertEquals(listOf(ZadiAction.ScrollUp), parser.parse("ऊपर स्क्रॉल करो"))
        assertEquals(listOf(ZadiAction.GoBack), parser.parse("पीछे जाओ"))
        assertEquals(listOf(ZadiAction.LockPhone), parser.parse("फोन लॉक करो"))
        assertEquals(listOf(ZadiAction.VolumeUp), parser.parse("वॉल्यूम बढ़ाओ"))
        assertEquals(listOf(ZadiAction.VolumeDown), parser.parse("वॉल्यूम कम करो"))
        assertEquals(listOf(ZadiAction.SetFlashlight(true)), parser.parse("टॉर्च ऑन करो"))
        assertEquals(listOf(ZadiAction.SetVolumePercent(45)), parser.parse("set media volume to 45%"))
    }

    @Test
    fun parsesCallsAndEmergencySafety() {
        val familyCall = parser.parse("मेरी फैमिली को कॉल करो").first()
        assertTrue(familyCall is ZadiAction.CallContact && familyCall.isSensitive)

        val emergencyCall = parser.parse("call emergency").first()
        assertTrue(emergencyCall is ZadiAction.DialNumber && emergencyCall.isEmergency)
    }

    @Test
    fun parsesAlarmAndTimer() {
        assertEquals(listOf(ZadiAction.SetAlarm(19, 30)), parser.parse("Set alarm for 7:30 pm"))
        assertEquals(listOf(ZadiAction.SetTimer(300)), parser.parse("Set timer for 5 minutes"))
    }
}
