package com.particlesdevs.photoncamera.ui.camera.foldable

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverPreviewMathTest {

    @Test
    fun centerCrop_portrait34IntoFlipSquareCoverScreen() {
        // Z Flip 7 FlexWindow is roughly square (e.g. 1048x948)
        val vp = CoverPreviewMath.computeViewport(
            srcWidth = 1080,
            srcHeight = 1440,
            dstWidth = 1048,
            dstHeight = 948,
            centerCrop = true
        )
        assertEquals(1048, vp.width)
        assertEquals(1397, vp.height)
        assertEquals(0, vp.x)
        assertEquals((948 - 1397) / 2, vp.y)
    }

    @Test
    fun centerFit_portrait34IntoFlipSquareCoverScreen() {
        val vp = CoverPreviewMath.computeViewport(
            srcWidth = 1080,
            srcHeight = 1440,
            dstWidth = 1048,
            dstHeight = 948,
            centerCrop = false
        )
        assertEquals(711, vp.width)
        assertEquals(948, vp.height)
        assertEquals((1048 - 711) / 2, vp.x)
        assertEquals(0, vp.y)
    }

    @Test
    fun centerCrop_landscapeSourceIntoSquareCoverScreen() {
        val vp = CoverPreviewMath.computeViewport(
            srcWidth = 1920,
            srcHeight = 1080,
            dstWidth = 1000,
            dstHeight = 1000,
            centerCrop = true
        )
        assertEquals(1778, vp.width)
        assertEquals(1000, vp.height)
        assertEquals((1000 - 1778) / 2, vp.x)
        assertEquals(0, vp.y)
    }

    @Test
    fun centerFit_landscapeSourceIntoSquareCoverScreen() {
        val vp = CoverPreviewMath.computeViewport(
            srcWidth = 1920,
            srcHeight = 1080,
            dstWidth = 1000,
            dstHeight = 1000,
            centerCrop = false
        )
        assertEquals(1000, vp.width)
        assertEquals(563, vp.height)
        assertEquals(0, vp.x)
        assertEquals((1000 - 563) / 2, vp.y)
    }

    @Test
    fun invalidDimensionsFallbackGracefully() {
        val vp = CoverPreviewMath.computeViewport(
            srcWidth = 0,
            srcHeight = -10,
            dstWidth = 0,
            dstHeight = 500,
            centerCrop = true
        )
        assertEquals(0, vp.x)
        assertEquals(0, vp.y)
        assertEquals(1, vp.width)
        assertEquals(500, vp.height)
    }

    @Test
    fun effectiveMirrorXorLogic() {
        assertTrue(CoverPreviewMath.computeEffectiveMirror(rearMirrorEnabled = true, mainMirrorPreview = false))
        assertFalse(CoverPreviewMath.computeEffectiveMirror(rearMirrorEnabled = true, mainMirrorPreview = true))
        assertFalse(CoverPreviewMath.computeEffectiveMirror(rearMirrorEnabled = false, mainMirrorPreview = false))
        assertTrue(CoverPreviewMath.computeEffectiveMirror(rearMirrorEnabled = false, mainMirrorPreview = true))
    }
}
