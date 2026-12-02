package com.particlesdevs.photoncamera.ui.camera.foldable

import com.particlesdevs.photoncamera.ui.camera.foldable.CoverScreenStateResolver.CapabilityState
import com.particlesdevs.photoncamera.ui.camera.foldable.CoverScreenStateResolver.CoverAction
import org.junit.Assert.assertEquals
import org.junit.Test

class CoverScreenStateResolverTest {

    @Test
    fun prefersDualPreviewOverRearTransferAndFallback() {
        val action = CoverScreenStateResolver.resolveToggleAction(
            hasActiveSession = false,
            presentStatus = CapabilityState.AVAILABLE,
            transferStatus = CapabilityState.AVAILABLE,
            hasFallbackPresentationDisplay = true
        )
        assertEquals(CoverAction.DUAL_PREVIEW, action)
    }

    @Test
    fun fallsBackToRearTransferWhenDualPreviewUnavailable() {
        val action = CoverScreenStateResolver.resolveToggleAction(
            hasActiveSession = false,
            presentStatus = CapabilityState.UNSUPPORTED,
            transferStatus = CapabilityState.AVAILABLE,
            hasFallbackPresentationDisplay = true
        )
        assertEquals(CoverAction.REAR_TRANSFER, action)
    }

    @Test
    fun fallsBackToPresentationDisplayWhenWindowAreaUnavailable() {
        val action = CoverScreenStateResolver.resolveToggleAction(
            hasActiveSession = false,
            presentStatus = CapabilityState.UNAVAILABLE,
            transferStatus = CapabilityState.UNAVAILABLE,
            hasFallbackPresentationDisplay = true
        )
        assertEquals(CoverAction.PRESENTATION_FALLBACK, action)
    }

    @Test
    fun returnsUnavailableWhenNoCoverPathAvailable() {
        val action = CoverScreenStateResolver.resolveToggleAction(
            hasActiveSession = false,
            presentStatus = CapabilityState.UNSUPPORTED,
            transferStatus = CapabilityState.UNAVAILABLE,
            hasFallbackPresentationDisplay = false
        )
        assertEquals(CoverAction.UNAVAILABLE, action)
    }

    @Test
    fun closesActiveSessionWhenFlagOrCapabilityIsActive() {
        assertEquals(
            CoverAction.CLOSE_ACTIVE,
            CoverScreenStateResolver.resolveToggleAction(
                hasActiveSession = true,
                presentStatus = CapabilityState.AVAILABLE,
                transferStatus = CapabilityState.AVAILABLE,
                hasFallbackPresentationDisplay = true
            )
        )
        assertEquals(
            CoverAction.CLOSE_ACTIVE,
            CoverScreenStateResolver.resolveToggleAction(
                hasActiveSession = false,
                presentStatus = CapabilityState.ACTIVE,
                transferStatus = CapabilityState.UNAVAILABLE,
                hasFallbackPresentationDisplay = false
            )
        )
        assertEquals(
            CoverAction.CLOSE_ACTIVE,
            CoverScreenStateResolver.resolveToggleAction(
                hasActiveSession = false,
                presentStatus = CapabilityState.UNSUPPORTED,
                transferStatus = CapabilityState.ACTIVE,
                hasFallbackPresentationDisplay = false
            )
        )
    }
}
