package com.example

import com.example.ui.viewmodel.AuthViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthValidationTest {

    @Test
    fun `empty fields are rejected`() {
        assertEquals(R.string.fill_all_fields, AuthViewModel.validateSignUp("", "secret1", "secret1"))
        assertEquals(R.string.fill_all_fields, AuthViewModel.validateSignUp("a@b.com", "", ""))
    }

    @Test
    fun `passwords must match`() {
        assertEquals(R.string.passwords_mismatch, AuthViewModel.validateSignUp("a@b.com", "secret1", "secret2"))
    }

    @Test
    fun `password needs six characters`() {
        assertEquals(R.string.password_too_short, AuthViewModel.validateSignUp("a@b.com", "abc", "abc"))
    }

    @Test
    fun `valid form passes`() {
        assertNull(AuthViewModel.validateSignUp("a@b.com", "secret1", "secret1"))
    }
}
