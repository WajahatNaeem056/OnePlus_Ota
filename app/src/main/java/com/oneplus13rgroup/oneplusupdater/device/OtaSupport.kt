package com.oneplus13rgroup.oneplusupdater.device

/** Result of asking "can this app fetch OTA updates for this device?". Reading the device never decides this. */
data class OtaSupport(val supported: Boolean, val message: String = "") {
    companion object { val Supported = OtaSupport(true) }
}

/**
 * The makers this app has an OTA source for. Today that is OnePlus only (OnePlus gateways, Early Access, backup source).
 * To add another maker: write its OtaSource, register it in ServiceLocator.chain, then add its name here.
 */
object OtaIntegrations {
    private val makers = setOf("oneplus")

    /** Region ids the OnePlus sources can serve: 0 Global, 1 China, 2 India, 3 Europe. North America (-1) has no gateway. */
    private val servedRegions = 0..3

    fun support(d: DeviceInfo): OtaSupport {
        val known = listOf(d.manufacturer, d.brand).any { it.trim().lowercase() in makers }
        if (!known) {
            val name = d.manufacturer.ifBlank { d.brand }
            return OtaSupport(false, if (name.isBlank()) "This device is not supported." else "$name devices are not supported by this app.")
        }
        if (d.regionId !in servedRegions) return OtaSupport(false, "This device is not supported.")
        return OtaSupport.Supported
    }
}
