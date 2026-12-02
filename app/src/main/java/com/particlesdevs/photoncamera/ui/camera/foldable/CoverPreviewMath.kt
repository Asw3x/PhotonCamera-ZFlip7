package com.particlesdevs.photoncamera.ui.camera.foldable

import kotlin.math.roundToInt

/**
 * Viewport and mirror math for rendering the viewfinder texture onto a cover display surface.
 */
object CoverPreviewMath {

    data class ViewportRect(
        val x: Int,
        val y: Int,
        val width: Int,
        val height: Int
    )

    @JvmStatic
    fun computeViewport(
        srcWidth: Int,
        srcHeight: Int,
        dstWidth: Int,
        dstHeight: Int,
        centerCrop: Boolean
    ): ViewportRect {
        val safeDstW = dstWidth.coerceAtLeast(1)
        val safeDstH = dstHeight.coerceAtLeast(1)
        if (srcWidth <= 0 || srcHeight <= 0) {
            return ViewportRect(0, 0, safeDstW, safeDstH)
        }

        val srcAspect = srcWidth.toFloat() / srcHeight.toFloat()
        val dstAspect = safeDstW.toFloat() / safeDstH.toFloat()

        val fitW: Int
        val fitH: Int
        if (centerCrop) {
            if (srcAspect > dstAspect) {
                fitH = safeDstH
                fitW = (safeDstH * srcAspect).roundToInt().coerceAtLeast(1)
            } else {
                fitW = safeDstW
                fitH = (safeDstW / srcAspect).roundToInt().coerceAtLeast(1)
            }
        } else {
            if (srcAspect > dstAspect) {
                fitW = safeDstW
                fitH = (safeDstW / srcAspect).roundToInt().coerceAtLeast(1)
            } else {
                fitH = safeDstH
                fitW = (safeDstH * srcAspect).roundToInt().coerceAtLeast(1)
            }
        }

        val vpX = (safeDstW - fitW) / 2
        val vpY = (safeDstH - fitH) / 2
        return ViewportRect(vpX, vpY, fitW, fitH)
    }

    @JvmStatic
    fun computeEffectiveMirror(rearMirrorEnabled: Boolean, mainMirrorPreview: Boolean): Boolean {
        return rearMirrorEnabled xor mainMirrorPreview
    }
}
