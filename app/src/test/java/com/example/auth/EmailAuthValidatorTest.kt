package com.example.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailAuthValidatorTest {

    @Test
    fun isValidEmailAcceptsStandardFormatsAndRejectsInvalid() {
        assertTrue(EmailAuthValidator.isValidEmail("ana@example.com"))
        assertTrue(EmailAuthValidator.isValidEmail("  flora.ciclo+test@proton.me  "))
        assertFalse(EmailAuthValidator.isValidEmail(""))
        assertFalse(EmailAuthValidator.isValidEmail("sem-arroba.com"))
        assertFalse(EmailAuthValidator.isValidEmail("sem@dominio"))
        assertFalse(EmailAuthValidator.isValidEmail("espaco aqui@example.com"))
    }

    @Test
    fun validateSignInChecksEmailAndMinimumPasswordLength() {
        assertEquals(
            EmailFormValidationError.INVALID_EMAIL,
            EmailAuthValidator.validateSignIn("invalido", "123456")
        )
        assertEquals(
            EmailFormValidationError.WEAK_PASSWORD,
            EmailAuthValidator.validateSignIn("ana@example.com", "12345")
        )
        assertNull(EmailAuthValidator.validateSignIn("ana@example.com", "123456"))
    }

    @Test
    fun validateRegisterChecksNameEmailLengthAndConfirmation() {
        assertEquals(
            EmailFormValidationError.EMPTY_NAME,
            EmailAuthValidator.validateRegister("   ", "ana@example.com", "123456", "123456")
        )
        assertEquals(
            EmailFormValidationError.INVALID_EMAIL,
            EmailAuthValidator.validateRegister("Ana", "ana@", "123456", "123456")
        )
        assertEquals(
            EmailFormValidationError.WEAK_PASSWORD,
            EmailAuthValidator.validateRegister("Ana", "ana@example.com", "123", "123")
        )
        assertEquals(
            EmailFormValidationError.PASSWORD_MISMATCH,
            EmailAuthValidator.validateRegister("Ana", "ana@example.com", "123456", "654321")
        )
        assertNull(EmailAuthValidator.validateRegister("Ana", "ana@example.com", "123456", "123456"))
    }

    @Test
    fun validateChangePasswordChecksCurrentNewConfirmAndDifference() {
        assertEquals(
            EmailFormValidationError.CURRENT_PASSWORD_REQUIRED,
            EmailAuthValidator.validateChangePassword("", "abcdef", "abcdef")
        )
        assertEquals(
            EmailFormValidationError.WEAK_PASSWORD,
            EmailAuthValidator.validateChangePassword("123456", "abc", "abc")
        )
        assertEquals(
            EmailFormValidationError.PASSWORD_MISMATCH,
            EmailAuthValidator.validateChangePassword("123456", "abcdef", "abcdeg")
        )
        assertEquals(
            EmailFormValidationError.SAME_PASSWORD,
            EmailAuthValidator.validateChangePassword("123456", "123456", "123456")
        )
        assertNull(EmailAuthValidator.validateChangePassword("123456", "abcdef", "abcdef"))
    }

    @Test
    fun mapFirebaseAuthErrorCodeMapsKnownCodesProperly() {
        assertEquals(
            EmailAuthError.EMAIL_ALREADY_IN_USE,
            mapFirebaseAuthErrorCode("ERROR_EMAIL_ALREADY_IN_USE")
        )
        assertEquals(
            EmailAuthError.WEAK_PASSWORD,
            mapFirebaseAuthErrorCode("ERROR_WEAK_PASSWORD")
        )
        assertEquals(
            EmailAuthError.INVALID_EMAIL,
            mapFirebaseAuthErrorCode("ERROR_INVALID_EMAIL")
        )
        assertEquals(
            EmailAuthError.INVALID_CREDENTIALS,
            mapFirebaseAuthErrorCode("INVALID_LOGIN_CREDENTIALS")
        )
        assertEquals(
            EmailAuthError.INVALID_CREDENTIALS,
            mapFirebaseAuthErrorCode("ERROR_WRONG_PASSWORD")
        )
        assertEquals(
            EmailAuthError.RECENT_LOGIN_REQUIRED,
            mapFirebaseAuthErrorCode("ERROR_REQUIRES_RECENT_LOGIN")
        )
        assertEquals(
            EmailAuthError.USER_NOT_FOUND,
            mapFirebaseAuthErrorCode("ERROR_USER_NOT_FOUND")
        )
        assertEquals(
            EmailAuthError.TOO_MANY_REQUESTS,
            mapFirebaseAuthErrorCode("ERROR_TOO_MANY_REQUESTS")
        )
        assertEquals(
            EmailAuthError.GENERIC,
            mapFirebaseAuthErrorCode("UNKNOWN_ERROR")
        )
    }
}
