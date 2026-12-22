package com.ce.kit.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApkIdentityTest {
    private val installed = ApkIdentity("com.x.app", 10, setOf("aa"))

    @Test fun aNewerVersionOfTheSameAppIsInstalled() {
        assertNull(installed.copy(versionCode = 11).problemFor(installed))
        // Android could not tell who signed the file: its installer checks it.
        assertNull(installed.copy(versionCode = 11, signers = emptySet()).problemFor(installed))
    }

    @Test fun anythingElseIsNot() {
        assertEquals("it is another app", ApkIdentity("com.evil", 11, setOf("aa")).problemFor(installed))
        assertEquals("it is signed by someone else", installed.copy(versionCode = 11, signers = setOf("bb")).problemFor(installed))
        assertEquals("it is signed by someone else", installed.copy(versionCode = 11, signers = setOf("aa", "bb")).problemFor(installed))
        assertEquals("it is not newer", installed.problemFor(installed))
        assertEquals("it is not newer", installed.copy(versionCode = 9).problemFor(installed))
    }
}
