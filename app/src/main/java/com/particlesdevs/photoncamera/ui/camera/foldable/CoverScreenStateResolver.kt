package com.particlesdevs.photoncamera.ui.camera.foldable

/**
 * Resolves which cover-screen preview mode can be activated for the current device state.
 */
object CoverScreenStateResolver {

    enum class CapabilityState {
        UNSUPPORTED,
        UNAVAILABLE,
        AVAILABLE,
        ACTIVE
    }

    enum class CoverAction {
        CLOSE_ACTIVE,
        DUAL_PREVIEW,
        REAR_TRANSFER,
        PRESENTATION_FALLBACK,
        UNAVAILABLE
    }

    @JvmStatic
    fun resolveToggleAction(
        hasActiveSession: Boolean,
        presentStatus: CapabilityState,
        transferStatus: CapabilityState,
        hasFallbackPresentationDisplay: Boolean
    ): CoverAction {
        if (hasActiveSession ||
            presentStatus == CapabilityState.ACTIVE ||
            transferStatus == CapabilityState.ACTIVE
        ) {
            return CoverAction.CLOSE_ACTIVE
        }
        if (presentStatus == CapabilityState.AVAILABLE) {
            return CoverAction.DUAL_PREVIEW
        }
        if (transferStatus == CapabilityState.AVAILABLE) {
            return CoverAction.REAR_TRANSFER
        }
        if (hasFallbackPresentationDisplay) {
            return CoverAction.PRESENTATION_FALLBACK
        }
        return CoverAction.UNAVAILABLE
    }
}
