package com.oneplus13rgroup.oneplusupdater.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaSupportTest {
    private fun dev(maker: String, brand: String = maker, region: Int = 0, model: String = "CPH2691") = DeviceInfo(
        manufacturer = maker, model = model, product = model, marketName = model, otaVersion = "", androidRelease = "16",
        osVersion = "", fingerprint = "", regionId = region, brand = brand,
    )

    @Test fun supportedOnePlus_everyServedRegion() {
        for (r in 0..3) assertTrue("region $r", dev("OnePlus", region = r).otaSupport.supported)
    }

    @Test fun onePlusIsDetectedByManufacturerOrBrand() {
        assertTrue(dev("OnePlus", brand = "").otaSupport.supported)
        assertTrue(dev("", brand = "OnePlus").otaSupport.supported)
        assertTrue(dev("oneplus", brand = "oneplus").isOnePlus)
    }

    @Test fun onePlusNorthAmericaHasNoGateway_notSupported() {
        val s = dev("OnePlus", region = -1).otaSupport
        assertFalse(s.supported)
        assertEquals("This device is not supported.", s.message)
    }

    @Test fun onePlusUnknownRegion_notSupported() {
        assertFalse(dev("OnePlus", region = 9).otaSupport.supported)
    }

    @Test fun realme_isDetectedButNotSupported() {
        val d = dev("realme", model = "RMX3700")
        assertFalse(d.isOnePlus)
        assertFalse(d.otaSupport.supported)
        assertEquals("realme devices are not supported by this app.", d.otaSupport.message)
    }

    @Test fun otherMakers_notSupported() {
        for (m in listOf("samsung", "Xiaomi", "OPPO", "Google")) assertFalse(m, dev(m).otaSupport.supported)
    }

    @Test fun blankMaker_notSupported_genericMessage() {
        val s = dev("", brand = "").otaSupport
        assertFalse(s.supported)
        assertEquals("This device is not supported.", s.message)
    }

    @Test fun brandIsUsedWhenManufacturerIsBlank_forTheMessage() {
        assertEquals("Realme devices are not supported by this app.", dev("", brand = "Realme").otaSupport.message)
    }
}
