package com.particlesdevs.photoncamera.api;

import android.hardware.camera2.CameraCharacteristics;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;

public class CameraManager2IdFormatTest {

    private static final Set<String> ZFLIP7_LOGICAL_ZERO_PHYS =
            new HashSet<>(Arrays.asList("5", "2"));

    @Test
    public void samsungBackPhysicalMembersGetCompositeId() {
        assertEquals("0-5", CameraIdFormatUtil.formatCameraId(
                5, true, CameraCharacteristics.LENS_FACING_BACK, ZFLIP7_LOGICAL_ZERO_PHYS));
        assertEquals("0-2", CameraIdFormatUtil.formatCameraId(
                2, true, CameraCharacteristics.LENS_FACING_BACK, ZFLIP7_LOGICAL_ZERO_PHYS));
    }

    @Test
    public void samsungFrontCameraUsesPlainId() {
        assertEquals("1", CameraIdFormatUtil.formatCameraId(
                1, true, CameraCharacteristics.LENS_FACING_FRONT, ZFLIP7_LOGICAL_ZERO_PHYS));
        assertEquals("3", CameraIdFormatUtil.formatCameraId(
                3, true, CameraCharacteristics.LENS_FACING_FRONT, ZFLIP7_LOGICAL_ZERO_PHYS));
    }

    @Test
    public void samsungStandaloneBackCameraNotInLogicalZeroUsesPlainId() {
        assertEquals("56", CameraIdFormatUtil.formatCameraId(
                56, true, CameraCharacteristics.LENS_FACING_BACK, ZFLIP7_LOGICAL_ZERO_PHYS));
    }

    @Test
    public void nonSamsungDeviceAlwaysUsesPlainId() {
        assertEquals("5", CameraIdFormatUtil.formatCameraId(
                5, false, CameraCharacteristics.LENS_FACING_BACK, ZFLIP7_LOGICAL_ZERO_PHYS));
        assertEquals("1", CameraIdFormatUtil.formatCameraId(
                1, false, CameraCharacteristics.LENS_FACING_FRONT, Collections.emptySet()));
    }

    @Test
    public void sanitizeRepairsCachedFrontCompositeId() {
        assertEquals("1", CameraIdFormatUtil.sanitizeSavedCameraId(
                "0-1", CameraCharacteristics.LENS_FACING_FRONT, ZFLIP7_LOGICAL_ZERO_PHYS));
    }

    @Test
    public void sanitizePreservesValidBackCompositeAndIszIds() {
        assertEquals("0-5", CameraIdFormatUtil.sanitizeSavedCameraId(
                "0-5", CameraCharacteristics.LENS_FACING_BACK, ZFLIP7_LOGICAL_ZERO_PHYS));
        assertEquals("0-2", CameraIdFormatUtil.sanitizeSavedCameraId(
                "0-2", CameraCharacteristics.LENS_FACING_BACK, ZFLIP7_LOGICAL_ZERO_PHYS));
        assertEquals("0-5-isz", CameraIdFormatUtil.sanitizeSavedCameraId(
                "0-5-isz", CameraCharacteristics.LENS_FACING_BACK, ZFLIP7_LOGICAL_ZERO_PHYS));
    }
}
