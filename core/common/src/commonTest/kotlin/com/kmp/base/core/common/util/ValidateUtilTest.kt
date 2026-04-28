package com.kmp.base.core.common.util

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ValidateUtilTest {
    @Test
    fun `isValidEmail returns true for valid emails`() {
        assertTrue(ValidateUtil.isValidEmail("test@example.com"))
        assertTrue(ValidateUtil.isValidEmail("user.name@domain.co.uk"))
        assertTrue(ValidateUtil.isValidEmail("abc@xyz.io"))
    }

    @Test
    fun `isValidEmail returns false for invalid emails`() {
        assertFalse(ValidateUtil.isValidEmail(""))
        assertFalse(ValidateUtil.isValidEmail("plainaddress"))
        assertFalse(ValidateUtil.isValidEmail("@missingusername.com"))
        assertFalse(ValidateUtil.isValidEmail("username@.com"))
        assertFalse(ValidateUtil.isValidEmail("username@domain"))
    }
}
