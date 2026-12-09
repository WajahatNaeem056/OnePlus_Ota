package com.oneplus13rgroup.oneplusupdater.data

import android.util.Log
import com.oneplus13rgroup.oneplusupdater.BuildConfig
import com.oneplus13rgroup.oneplusupdater.device.DeviceInfo
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.security.PublicKey
import java.security.SecureRandom
import java.security.cert.CertificateFactory
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Oplus OTA protocol /update/v6 (used for the "taste" = Early Access channel).
 *  1. POST /crypto/cert/upgrade {"biz":"ota"} -> data.cert4Encrypt (X.509) + data.version (certVersion)
 *  2. random AES-128 key, wrapped RAW with the cert's RSA key (RSA/ECB/OAEPWithSHA-1AndMGF1Padding) = protectedKey
 *  3. POST /update/v6, headers incl. x-otci-cipherInfo, body {"params":"{\"cipher\":..,\"iv\":..}"} (AES/CTR/NoPadding)
 * Only the target (otaVersion + model) is sent; no local device values, so any model can be asked about.
 */
class OplusV6Client(private val http: OkHttpClient) {
    class Region(val host: String, val carrier: String, val language: String)

    private class Cert(val key: PublicKey, val version: Long, val fetchedAt: Long)

    private val certs = ConcurrentHashMap<String, Cert>()

    /** Cert fetch + RSA wrap + request + decrypt. Blocking: call from Dispatchers.IO. */
    /** [patch] overrides the device's own patch level (used when the build being asked about comes from a catalog). */
    fun query(dev: DeviceInfo, otaVersion: String, model: String, mode: String, patch: String = ""): JSONObject {
        val region = regionOf(dev.regionId) ?: error("Region ${dev.regionId} not supported on v6")
        val cert = cert(region.host)

        val rnd = SecureRandom()
        val key = ByteArray(16).also(rnd::nextBytes)
        val iv = ByteArray(16).also(rnd::nextBytes)

        val rsa = Cipher.getInstance("RSA/ECB/OAEPWithSHA-1AndMGF1Padding")
        rsa.init(Cipher.ENCRYPT_MODE, cert.key)
        val protectedKey = Base64.getEncoder().encodeToString(rsa.doFinal(key))

        val envelope = JSONObject()
            .put("cipher", Base64.getEncoder().encodeToString(aesCtr(bodyJson(dev, patch).toByteArray(Charsets.UTF_8), key, iv, Cipher.ENCRYPT_MODE)))
            .put("iv", Base64.getEncoder().encodeToString(iv))
            .toString()
        val requestBody = JSONObject().put("params", envelope).toString()

        val cipherInfo = JSONObject().put(
            "ota",
            JSONObject()
                .put("protectedKey", protectedKey)
                .put("version", (System.currentTimeMillis() + 24L * 3600_000L) * 10_000L)
                .put("certVersion", cert.version),
        ).toString()

        val deviceId = "0".repeat(64)
        val b = Request.Builder().url("https://${region.host}$ENDPOINT_UPDATE")
            .post(requestBody.toRequestBody(JSON))
            .header("language", region.language).header("newLanguage", region.language)
            .header("romVersion", "unknown").header("androidVersion", "unknown").header("colorOSVersion", "unknown")
            .header("infVersion", "1").header("otaVersion", otaVersion).header("model", model)
            .header("mode", mode).header("nvCarrier", dev.nvId.trim().ifBlank { region.carrier })
            .header("pipelineKey", "ALLNET").header("operator", "ALLNET").header("companyId", "")
            .header("rsaVersion", "3").header("version", "3")
            .header("deviceId", deviceId).header("x-otci-deviceId", deviceId)
            .header("x-otci-cipherInfo", cipherInfo)

        val raw = http.newCall(b.build()).execute().use { it.body?.string().orEmpty() }
        val root = JSONObject(raw)
        val inner = when (val body = root.opt("body")) {
            is JSONObject -> body
            is String -> runCatching { JSONObject(body) }.getOrNull()
            else -> null
        }
        val cipher = inner?.optString("cipher").orEmpty()
        val respIv = inner?.optString("iv").orEmpty()
        // No cipher = the server only sent a status (responseCode / errMsg); describe() can show it.
        if (cipher.isEmpty() || respIv.isEmpty()) return root
        val plain = String(
            aesCtr(Base64.getDecoder().decode(cipher), key, Base64.getDecoder().decode(respIv), Cipher.DECRYPT_MODE),
            Charsets.UTF_8,
        )
        if (BuildConfig.DEBUG) Log.d("OplusV6", "$model $otaVersion [$mode]: ${plain.take(400)}")
        return JSONObject(plain).also { if (!it.has("responseCode")) it.put("responseCode", root.opt("responseCode")) }
    }

    private fun cert(host: String): Cert {
        val now = System.currentTimeMillis()
        certs[host]?.takeIf { now - it.fetchedAt < CERT_TTL_MS }?.let { return it }
        val req = Request.Builder().url("https://$host$ENDPOINT_CERT")
            .post("""{"biz":"ota"}""".toRequestBody(JSON)).build()
        val text = http.newCall(req).execute().use { it.body?.string().orEmpty() }
        val data = JSONObject(text).optJSONObject("data") ?: error("cert response has no data")
        val pem = data.optString("cert4Encrypt")
        if (pem.isBlank()) error("cert response has no cert4Encrypt")
        val version = data.optString("version").toLongOrNull() ?: error("cert response has no version")
        val der = Base64.getMimeDecoder().decode(
            pem.replace("-----BEGIN CERTIFICATE-----", "").replace("-----END CERTIFICATE-----", "")
                .replace("\r", "").replace("\n", "").trim(),
        )
        val key = CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(der)).publicKey
        return Cert(key, version, now).also { certs[host] = it }
    }

    private fun aesCtr(data: ByteArray, key: ByteArray, iv: ByteArray, mode: Int): ByteArray {
        val c = Cipher.getInstance("AES/CTR/NoPadding")
        c.init(mode, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return c.doFinal(data)
    }

    /** Empty components = ask for the full package. Patch levels are added only when the device has them. */
    private fun bodyJson(dev: DeviceInfo, patch: String = ""): String = JSONObject()
        .put("components", JSONArray()).put("mode", 0).put("time", System.currentTimeMillis())
        .put("isSuportPki", false).put("isRooted", "0").put("isLocked", false).put("type", "1")
        .put("registrationId", "")
        .put("strategyVersion", "9").put("customizeName", "").put("customizeType", "")
        .put("supportDLTaste", "1")
        .put("cota", JSONObject().put("cotaVersion", "").put("cotaVersionName", "").put("buildType", "user"))
        .put("opex", JSONObject().put("check", false))
        .put(
            "sota",
            JSONObject().put("sotaProtocolVersion", "2")
                .put("sotaProtocolVersionNew", JSONArray(listOf("apk", "opex", "rus", "apex")))
                .put("sotaVersion", "new").put("otaUpdateTime", -1).put("updateViaReboot", 2)
                .put("frameworkVer", "10").put("supportLightH", "1"),
        )
        .put("otaAppVersion", 0).put("deviceId", "0".repeat(64)).put("duid", "")
        .put("h5LinkVersion", 7).put("canUpgVer", "svt")
        .put(
            "cacheVersion",
            JSONObject().put("id", "").put("otaVersion", "").put("checkOtaVersionTime", -1)
                .put("sotaVersion", "").put("checkSotaVersionTime", -1).put("tasteSotaVersion", ""),
        )
        .apply {
            // The server rejects a request without a patch level ("304 security patch has problem").
            // An explicit [patch] (the asked build's own patch from the catalog) wins; otherwise the phone's own values.
            val sp = patch.ifBlank { dev.securityPatch }
            val spv = patch.ifBlank { dev.securityPatchVendor.ifBlank { dev.securityPatch } }
            if (sp.isNotBlank()) put("securityPatch", sp)
            if (spv.isNotBlank()) put("securityPatchVendor", spv)
        }
        .toString()

    companion object {
        private const val ENDPOINT_CERT = "/crypto/cert/upgrade"
        private const val ENDPOINT_UPDATE = "/update/v6"
        private const val CERT_TTL_MS = 30 * 60_000L
        private val JSON = "application/json; charset=utf-8".toMediaType()

        /** id: 0 = Global, 1 = China, 2 = India, 3 = Europe (same ids as OplusServers). */
        fun regionOf(id: Int): Region? = when (id) {
            1 -> Region("component-ota-cn.allawntech.com", "10010111", "zh-CN")
            2 -> Region("component-ota-in.allawnos.com", "00011011", "en-IN")
            3 -> Region("component-ota-eu.allawnos.com", "01000100", "en-GB")
            0 -> Region("component-ota-sg.allawnos.com", "10100111", "en-US")
            else -> null
        }
    }
}
