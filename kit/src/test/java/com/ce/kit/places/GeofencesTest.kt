package com.ce.kit.places

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A place counts as left only when a reading of the location really says so. */
class GeofencesTest {
    private fun there(distance: Int, accuracy: Int) = Geofences.stillThere(distance.toFloat(), accuracy.toFloat(), Geofences.RADIUS)

    @Test fun aGoodReadingDecidesByItself() {
        assertTrue(there(distance = 20, accuracy = 15))
        assertTrue(there(distance = 150, accuracy = 30))
        assertFalse(there(distance = 180, accuracy = 40))
        assertFalse(there(distance = 2_000, accuracy = 10))
    }

    @Test fun aVagueReadingOnlySaysLeftWhenAllOfItIsOutside() {
        assertTrue(there(distance = 600, accuracy = 500))
        assertFalse(there(distance = 900, accuracy = 500))
    }
}
