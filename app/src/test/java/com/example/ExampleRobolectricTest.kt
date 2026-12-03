package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.RemotePreferencesRepository
import com.example.ir.IrHardwareUnavailableException
import com.example.ir.IrTransmissionReport
import com.example.ir.IrTransmitter
import com.example.model.AcMode
import com.example.model.IrCompatibilityStatus
import com.example.model.IrHardwareInfo
import com.example.model.TransmissionStatus
import com.example.model.VerificationStatus
import com.example.ui.RemoteViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun resetPrefs() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        RemotePreferencesRepository(app).clearAll()
    }

    private class FakeIrTransmitter(private val hasHardware: Boolean) : IrTransmitter {
        val transmittedFrequencies = mutableListOf<Int>()
        val transmittedPatterns = mutableListOf<IntArray>()

        override fun inspectHardware(): IrHardwareInfo = IrHardwareInfo(
            manufacturer = "TestOEM",
            model = "IRPhone",
            androidVersion = "15",
            sdkInt = 36,
            hasConsumerIrFeature = hasHardware,
            hasIrEmitter = hasHardware,
            supportedFrequenciesHz = if (hasHardware) listOf(36_000..40_000) else emptyList(),
            compatibilityStatus = if (hasHardware) IrCompatibilityStatus.READY else IrCompatibilityStatus.NO_IR_HARDWARE,
            statusSummary = if (hasHardware) "Ready" else "No IR",
            externalAdapterArchitectureNote = "External IR bridge architecture",
        )

        override suspend fun transmit(
            frequencyHz: Int,
            patternMicros: IntArray,
            repeats: Int,
            interFrameGapMicros: Int,
        ): Result<IrTransmissionReport> {
            return if (!hasHardware) {
                Result.failure(IrHardwareUnavailableException("No IR blaster"))
            } else {
                transmittedFrequencies.add(frequencyHz)
                transmittedPatterns.add(patternMicros)
                Result.success(
                    IrTransmissionReport(
                        actualFrequencyHz = frequencyHz,
                        framesSent = 1 + repeats,
                        totalPulseElements = patternMicros.size,
                        totalDurationMicros = patternMicros.sumOf { it.toLong() },
                    )
                )
            }
        }
    }

    @Test
    fun `app name matches Midea AC Remote`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Midea AC Remote", appName)
    }

    @Test
    fun `missing IR hardware encodes only and shows honest warning`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RemoteViewModel(
            application = app,
            repository = RemotePreferencesRepository(app),
            irTransmitter = FakeIrTransmitter(hasHardware = false),
        )

        composeTestRule.setContent {
            MideaAcRemoteApp(viewModel = vm)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("no_ir_warning_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("power_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected power ON after click", vm.uiState.value.acState.isPowerOn)
        composeTestRule.waitUntil(timeoutMillis = 3_000) {
            vm.uiState.value.lastTransmissionStatus == TransmissionStatus.ENCODED_ONLY
        }

        assertEquals(TransmissionStatus.ENCODED_ONLY, vm.uiState.value.lastTransmissionStatus)
    }

    @Test
    fun `ready IR blaster transmits power, temp, mode, and tracks verification separately`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val fakeTx = FakeIrTransmitter(hasHardware = true)
        val vm = RemoteViewModel(
            application = app,
            repository = RemotePreferencesRepository(app),
            irTransmitter = fakeTx,
        )

        composeTestRule.setContent {
            MideaAcRemoteApp(viewModel = vm)
        }
        composeTestRule.waitForIdle()

        // Power ON
        composeTestRule.onNodeWithTag("power_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.acState.isPowerOn)
        composeTestRule.waitUntil(timeoutMillis = 3_000) {
            vm.uiState.value.lastTransmissionStatus == TransmissionStatus.TRANSMITTED
        }
        assertEquals(TransmissionStatus.TRANSMITTED, vm.uiState.value.lastTransmissionStatus)

        // Increase temp from default 24 to 25 (after brief debounce window)
        Thread.sleep(130)
        composeTestRule.onNodeWithTag("temp_up_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(25, vm.uiState.value.acState.targetTempC)
        composeTestRule.onNodeWithTag("temperature_display").assertTextContains("25", substring = true)

        // Select DRY mode directly
        Thread.sleep(130)
        composeTestRule.onNodeWithTag("mode_chip_dry").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AcMode.DRY, vm.uiState.value.acState.mode)

        // Verification checklist remains "Sent — Awaiting AC Check", NOT automatically verified
        composeTestRule.waitUntil(timeoutMillis = 3_000) {
            vm.uiState.value.verificationItems.first { it.id == "power_on" }.status ==
                VerificationStatus.TRANSMITTED_AWAITING_CHECK
        }
        val powerOnCheck = vm.uiState.value.verificationItems.first { it.id == "power_on" }
        assertEquals(VerificationStatus.TRANSMITTED_AWAITING_CHECK, powerOnCheck.status)

        // Navigate to Protocol tab and confirm verification checklist is visible
        composeTestRule.onNodeWithTag("nav_protocol").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Physical AC Verification Checklist")
            .performScrollTo()
            .assertIsDisplayed()

        // Navigate to Settings & Diagnostics tab
        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hardware_diagnostics_card")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
