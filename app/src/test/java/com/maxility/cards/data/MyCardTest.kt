package com.maxility.cards.data

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MyCardTest {
    private val me = MyCard(
        name = "Jordan Rivers", title = "Founder", company = "Maxility",
        mobile = "+971 50 123 4567", email = "jordan@maxility.com", website = "https://maxility.com",
        linkedin = "jordanrivers", instagram = "@jordan.r", address = "Business Bay, Dubai; UAE",
    )

    @Test
    fun vCardHasTheDetails() {
        val v = me.toVCard()
        assertTrue(v.startsWith("BEGIN:VCARD\r\nVERSION:3.0"))
        assertTrue(v.contains("N:Rivers;Jordan;;;"))
        assertTrue(v.contains("FN:Jordan Rivers"))
        assertTrue(v.contains("ORG:Maxility"))
        assertTrue(v.contains("TEL;TYPE=CELL:+971 50 123 4567"))
        assertTrue(v.contains("URL;TYPE=LinkedIn:https://linkedin.com/in/jordanrivers"))
        assertTrue(v.contains("URL;TYPE=Instagram:https://instagram.com/jordan.r"))
        assertTrue(v.contains("ADR;TYPE=WORK:;;Business Bay\\, Dubai\\; UAE;;;;"))
        assertTrue(v.endsWith("END:VCARD"))
    }

    /** Encode the vCard as a QR code and decode it again, as a phone camera would. */
    @Test
    fun qrRoundTrip() {
        val text = me.toVCard()
        val size = 600
        val m = QRCodeWriter().encode(
            text, BarcodeFormat.QR_CODE, size, size,
            mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 1),
        )
        val px = IntArray(size * size) { i -> if (m[i % size, i / size]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        val decoded = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(size, size, px)))).text
        assertEquals(text, decoded)
    }
}
