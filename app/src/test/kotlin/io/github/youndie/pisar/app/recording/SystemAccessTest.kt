package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.ControlMessage.Grants
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the system allows, through a companion of its own per question (B-49, protocol 0.4). */
class SystemAccessTest {
    @Test
    fun `the status and a request come from a companion of their own, closed after the question`() {
        val grants = Grants(Grants.GRANTED, Grants.DENIED)
        val status = FakeCompanion(emptyList(), grants = grants)
        assertEquals(grants, CompanionSystemAccess({ status }).status())
        assertTrue(status.destroyed)
        val request = FakeCompanion(emptyList(), grants = grants)
        assertEquals(grants, CompanionSystemAccess({ request }).request(SystemAccess.SYSTEM_AUDIO))
        assertEquals(listOf(SystemAccess.SYSTEM_AUDIO), request.requested)
        assertTrue(request.destroyed)
    }

    @Test
    fun `a companion without the permissions' messages reports nothing rather than failing`() {
        val old = FakeCompanion(emptyList())
        assertNull(CompanionSystemAccess({ old }).status())
        assertTrue(old.destroyed)
        assertNull(CompanionSystemAccess({ FakeCompanion(emptyList()) }).request(SystemAccess.MICROPHONE))
    }
}
