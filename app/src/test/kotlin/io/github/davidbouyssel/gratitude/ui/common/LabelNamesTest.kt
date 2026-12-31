package io.github.davidbouyssel.gratitude.ui.common

import io.github.davidbouyssel.gratitude.domain.BuiltInLabels
import org.junit.Assert.assertEquals
import org.junit.Test

class LabelNamesTest {
    @Test
    fun `every built-in label has a translated name, and nothing more`() {
        assertEquals(BuiltInLabels.all.map { it.id }.toSet(), builtInLabelNames.keys)
    }
}
