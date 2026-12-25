package dev.mayur.island

import org.junit.Assert.assertEquals
import org.junit.Test

class HubTest {
    @Test fun priorityAndExpiry() {
        Hub.put(Live("m", Kind.MEDIA, "song"))
        Hub.put(Live("c", Kind.CALL, "caller", until = 100))
        assertEquals(listOf("c", "m"), Hub.active(0).map { it.id })
        assertEquals(listOf("m"), Hub.active(100).map { it.id })
        Hub.remove("m")
        assertEquals(0, Hub.active(100).size)
    }
}
