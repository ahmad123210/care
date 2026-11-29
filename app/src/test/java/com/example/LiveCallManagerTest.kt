package com.example

import com.example.call.LiveCallManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Actions with no call in progress must leave the manager idle. */
class LiveCallManagerTest {

    @Test
    fun idleActionsDoNothing() {
        assertEquals(LiveCallManager.State.Idle, LiveCallManager.state.value)
        LiveCallManager.hangUp()
        LiveCallManager.toggleMute()
        LiveCallManager.decline()
        LiveCallManager.dismissEnded()
        assertEquals(LiveCallManager.State.Idle, LiveCallManager.state.value)
        assertFalse(LiveCallManager.isBusy)
    }
}
