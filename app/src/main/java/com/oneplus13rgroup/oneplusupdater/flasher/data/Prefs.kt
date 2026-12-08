package com.oneplus13rgroup.oneplusupdater.flasher.data

import android.content.Context

/** Build form. abl: "", "yes" or "no" (X9 Ultra only). */
data class Form(
    val device: String = "",
    val kind: String = "",
    val region: String = "",
    val otaUrl: String = "",
    val baseOtaUrl: String = "",
    val abl: String = "",
    val imageUrl: String = "",     // OTA link to take the images from
)

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("flasher", Context.MODE_PRIVATE)
    private fun s(k: String) = sp.getString(k, "") ?: ""

    fun loadForm() = Form(s("device"), s("kind"), s("region"), s("ota_url"), s("base_ota_url"), s("abl"), s("image_url"))

    fun saveForm(f: Form) = sp.edit()
        .putString("device", f.device).putString("kind", f.kind)
        .putString("region", f.region).putString("ota_url", f.otaUrl)
        .putString("base_ota_url", f.baseOtaUrl).putString("abl", f.abl)
        .putString("image_url", f.imageUrl).apply()
}
