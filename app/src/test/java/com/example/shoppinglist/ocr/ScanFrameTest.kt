package com.example.shoppinglist.ocr

import org.junit.Assert.*
import org.junit.Test

class ScanFrameTest {
    @Test fun excludesAdjacentLabelsAfterCenterCrop() {
        val frame = ScanFrame(720, 1440, 600)
        assertTrue(frame.contains(PixelBox(450, 320, 510, 420), 960, 1280))
        assertFalse(frame.contains(PixelBox(120, 320, 180, 420), 960, 1280))
        assertFalse(frame.contains(PixelBox(450, 720, 510, 820), 960, 1280))
        assertFalse(frame.contains(null, 960, 1280))
    }
}
