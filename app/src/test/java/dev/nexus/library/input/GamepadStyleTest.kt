package dev.nexus.library.input

import dev.nexus.library.core.designsystem.component.PadStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class GamepadStyleTest {

    @Test
    fun sonyVendorOrNames_arePlayStation() {
        assertEquals(PadStyle.PlayStation, Gamepad.styleOf(0x054C, "Whatever"))
        assertEquals(PadStyle.PlayStation, Gamepad.styleOf(0, "DualSense Wireless Controller"))
        assertEquals(PadStyle.PlayStation, Gamepad.styleOf(0, "Wireless Controller"))
    }

    @Test
    fun microsoftVendorOrNames_areXbox() {
        assertEquals(PadStyle.Xbox, Gamepad.styleOf(0x045E, "Controller"))
        assertEquals(PadStyle.Xbox, Gamepad.styleOf(0x1234, "Xbox Wireless Controller"))
    }

    @Test
    fun everythingElse_isGeneric() {
        assertEquals(PadStyle.Generic, Gamepad.styleOf(0x057E, "Pro Controller"))
        assertEquals(PadStyle.Generic, Gamepad.styleOf(0x2DC8, "8BitDo SN30 Pro"))
        assertEquals(PadStyle.Generic, Gamepad.styleOf(0, null))
    }
}
