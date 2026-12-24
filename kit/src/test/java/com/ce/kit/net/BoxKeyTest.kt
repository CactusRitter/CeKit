package com.ce.kit.net

import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class BoxKeyTest {
    private val key = BoxKey.new()
    private val plain = "something of somebody ".repeat(500).toByteArray()

    @Test fun theOtherDeviceOpensItWithTheCode() {
        val other = BoxKey.of(" " + key.code("app") + "\n", "app")!!
        assertEquals(key.id, other.id)
        assertEquals(key.read, other.read)
        assertEquals(key.name("body"), other.name("body"))
        assertArrayEquals(plain, other.open("body", key.seal("body", plain)))
        assertArrayEquals(ByteArray(0), other.open("body", key.seal("body", ByteArray(0))))
    }

    /** Where every device writes, all of them come to the same key for it, and it is not the one for reading. */
    @Test fun allOfThemCanWrite() {
        assertEquals(key.write, BoxKey.of(key.code("app"), "app")!!.write)
        assertNotEquals(key.write, key.read)
        assertFalse(key.code("app").contains(key.write))
    }

    @Test fun nobodyElseOpensIt() {
        val sealed = key.seal("body", plain)
        assertThrows(IOException::class.java) { BoxKey.new().open("body", sealed) }
        assertThrows("handed out as another part", IOException::class.java) { key.open("meals", sealed) }
        assertThrows("changed on the way", IOException::class.java) { key.open("body", sealed.copyOf().also { it[40] = (it[40] + 1).toByte() }) }
        assertThrows("cut", IOException::class.java) { key.open("body", sealed.copyOf(5)) }
    }

    @Test fun theServerLearnsNothing() {
        assertNotEquals("the same thing twice does not look the same", key.seal("body", plain).toList(), key.seal("body", plain).toList())
        assertFalse(key.code("app").contains(key.read))
        assertFalse(key.name("body").contains("body"))
        assertNotEquals(key.name("body"), BoxKey.new().name("body"))
    }

    @Test fun anythingElseIsNotACode() {
        val code = key.code("app")
        listOf("", "https://example.com", code.dropLast(1), code + "x", code.replace("app:1", "app:2"), code.replace("app:", "other:")).forEach { assertNull(it, BoxKey.of(it, "app")) }
    }
}
