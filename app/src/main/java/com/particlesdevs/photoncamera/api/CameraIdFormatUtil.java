package com.particlesdevs.photoncamera.api;

import android.hardware.camera2.CameraCharacteristics;

import java.util.Set;

/**
 * Formats and migrates Camera2 IDs on Samsung devices so front and standalone cameras
 * stay plain while physical sub-sensors of logical camera 0 use "0-&lt;phys&gt;".
 */
final class CameraIdFormatUtil {

    private CameraIdFormatUtil() {
    }

    static String formatCameraId(int num, boolean isSamsung, Integer lensFacing, Set<String> logicalZeroPhysicalIds) {
        String rawId = String.valueOf(num);
        if (isSamsung
                && lensFacing != null
                && lensFacing == CameraCharacteristics.LENS_FACING_BACK
                && logicalZeroPhysicalIds != null
                && logicalZeroPhysicalIds.contains(rawId)) {
            return "0-" + rawId;
        }
        return rawId;
    }

    static String sanitizeSavedCameraId(String savedId, Integer lensFacing, Set<String> logicalZeroPhysicalIds) {
        if (savedId != null && savedId.startsWith("0-")) {
            String[] parts = savedId.split("-");
            if (parts.length == 2) {
                String phys = parts[1];
                boolean isFront = lensFacing != null && lensFacing == CameraCharacteristics.LENS_FACING_FRONT;
                boolean notInLogicalZero = logicalZeroPhysicalIds != null
                        && !logicalZeroPhysicalIds.isEmpty()
                        && !logicalZeroPhysicalIds.contains(phys);
                if (isFront || notInLogicalZero) {
                    return phys;
                }
            }
        }
        return savedId;
    }
}
