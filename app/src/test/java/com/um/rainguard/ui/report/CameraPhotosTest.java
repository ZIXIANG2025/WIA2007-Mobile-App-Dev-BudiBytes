package com.um.rainguard.ui.report;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CameraPhotosTest {
    @Test
    public void largePhotosAreReadSmallerButNeverTooSmall() {
        assertEquals(1, CameraPhotos.sampleSize(1200, 900));
        assertEquals(1, CameraPhotos.sampleSize(3000, 2000));
        assertEquals(2, CameraPhotos.sampleSize(4000, 3000));
        assertEquals(4, CameraPhotos.sampleSize(6400, 4800));
    }
}
