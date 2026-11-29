package com.ce.kit.ui.glass

import androidx.compose.ui.graphics.Color
import com.ce.kit.ui.theme.Skin
import com.ce.kit.ui.theme.contrast
import com.ce.kit.ui.theme.customPalette
import com.ce.kit.ui.theme.skinTheme
import org.junit.Assert.assertTrue
import org.junit.Test

class BrutalContrastTest {
    /** Whatever the accent (any hue), accent and error text reads on the container, the cards and the background. */
    @Test
    fun brutalistAccentTextIsReadable() {
        for (dark in listOf(false, true)) for (hue in 0 until 360 step 5) {
            val theme = skinTheme(Skin.BRUTAL, dark, customPalette(hue.toFloat()))
            val c = theme.scheme
            fun check(name: String, fg: Color, bg: Color) =
                assertTrue("$name dark=$dark hue=$hue: ${contrast(fg, bg)}", contrast(fg, bg) >= 4.5f)
            check("primary/container", c.primary, c.primaryContainer)
            check("primary/card", c.primary, theme.glass.card)
            check("primary/background", c.primary, theme.glass.background)
            check("onPrimary/primary", c.onPrimary, c.primary)
            check("error/container", c.error, c.primaryContainer)
            check("error/card", c.error, theme.glass.card)
        }
    }
}
