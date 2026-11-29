package com.example

import com.example.data.repository.AuthRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The "developer console" error (missing SHA-1 in Firebase) gets its own explanation. */
class GoogleSignInErrorTest {
    @Test
    fun `recognises the missing fingerprint error`() {
        assertTrue(
            AuthRepository.isDeveloperConsoleError(
                "During begin sign in, failure response from one tap: 10: [28444] Developer console is not set up correctly."
            )
        )
        assertTrue(AuthRepository.isDeveloperConsoleError("10: something"))
    }

    @Test
    fun `leaves other errors alone`() {
        assertFalse(AuthRepository.isDeveloperConsoleError("Network error"))
        assertFalse(AuthRepository.isDeveloperConsoleError("16: Cancelled by user"))
        assertFalse(AuthRepository.isDeveloperConsoleError("110: other"))
    }
}
