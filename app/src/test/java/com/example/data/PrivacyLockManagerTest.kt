package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrivacyLockManagerTest {

    @Test
    fun `saves 4-digit PIN with biometrics and verifies accurately`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = PrivacyLockManager(context)
        val uid = "test-user-pin-1"

        manager.savePinAndEnable(uid = uid, pin = "4829", enableBiometric = true)

        val config = manager.observeConfig(uid).first()
        assertTrue(config.hasPinConfigured)
        assertTrue(config.isLockEnabled)
        assertTrue(config.isBiometricEnabled)

        assertTrue(manager.verifyPin(uid, "4829"))
        assertFalse(manager.verifyPin(uid, "0000"))
        assertFalse(manager.verifyPin(uid, "482"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects non-4-digit PIN when saving`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = PrivacyLockManager(context)
        manager.savePinAndEnable(uid = "test-user-pin-2", pin = "12a4", enableBiometric = false)
    }
}
