package com.bachtiyar.tunertone

import org.junit.Assert.assertEquals
import org.junit.Test

class UltraMp3VisualizerTest {

    @Test
    fun styleCyclesCorrectly() {
        assertEquals(UltraMp3Style.WAVE, UltraMp3Style.BAR.next())
        assertEquals(UltraMp3Style.WAVE_STACK, UltraMp3Style.WAVE.next())
        assertEquals(UltraMp3Style.BAR, UltraMp3Style.VU.next())
    }
}
