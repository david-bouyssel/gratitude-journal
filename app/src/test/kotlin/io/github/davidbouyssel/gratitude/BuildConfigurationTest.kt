package io.github.davidbouyssel.gratitude

import org.junit.Assert.assertEquals
import org.junit.Test

class BuildConfigurationTest {
    /** The application id can never change once published: this guards against an accidental rename. */
    @Test
    fun `package name stays stable`() {
        assertEquals("io.github.davidbouyssel.gratitude", MainActivity::class.java.packageName)
    }
}
