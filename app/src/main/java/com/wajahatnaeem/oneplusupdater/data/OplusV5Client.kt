package com.wajahatnaeem.oneplusupdater.data

import android.util.Log
import com.wajahatnaeem.oneplusupdater.BuildConfig
import com.wajahatnaeem.oneplusupdater.device.DeviceInfo
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher

/**
 * Oplus OTA protocol /update/v5 on the phone gateways (component-ota-*), same as Houvven's OplusUpdater.
 * Crypto is the v3 one (OplusCrypto + the RSA keys in OplusServers); only host, path, headers and body differ:
 *  - headers: language, androidVersion, colorOSVersion, nvCarrier, deviceId, otaVersion, mode, version=2, model, protectedKey
 *  - protectedKey.version = (now + 1 day) in nanoseconds
 *  - body: {deviceId, isLocked, isRooted, mode, time, type}
 * [mode] is the request mode header: "manual" (stable) or "taste" (Early Access).
 */
class OplusV5Client(private val http: OkHttpClient) {
    class Region(val host: String, val carrier: String, val language: String)

    /** [patch] is kept so callers stay the same as before; v5 does not send a patch level. */
    @Suppress("UNUSED_PARAMETER")
    fun query(dev: DeviceInfo, otaVersion: String, model: String, mode: String, patch: String = ""): JSONObject {
        val region = regionOf(dev.regionId) ?: error("Region ${dev.regionId} not supported on v5")
        val server = OplusServers.byId(dev.regionId) ?: error("No key for region ${dev.regionId}")
        val now = System.currentTimeMillis()
        val deviceId = "0".repeat(64)

        val body = JSONObject()
            .put("deviceId", deviceId).put("isLocked", true).put("isRooted", "0")
            .put("mode", 0).put("time", now).put("type", "1")

        val session = OplusCrypto.newSession()
        val req = Request.Builder().url("https://${region.host}$ENDPOINT_UPDATE")
            .post(OplusCrypto.encryptBody(body.toString(), session).toRequestBody(JSON))
            .header("Accept", "application/json; charset=utf-8")
            .header("language", region.language)
            .header("androidVersion", "unknown").header("colorOSVersion", "unknown")
            .header("nvCarrier", dev.nvId.trim().ifBlank { region.carrier })
            .header("deviceId", deviceId)
            .header("otaVersion", normalize(otaVersion))
            .header("mode", mode).header("version", "2").header("model", model)
            .header("protectedKey", protectedKey(session, server, now))
            .build()

        val text = http.newCall(req).execute().use { it.body?.string().orEmpty() }
        val root = runCatching { JSONObject(text) }.getOrElse { error("v5: non-JSON reply: ${text.take(120)}") }
        val inner = when (val b = root.opt("body")) {
            is JSONObject -> b
            is String -> runCatching { JSONObject(b) }.getOrNull()
            else -> null
        }
        val cipher = inner?.optString("cipher").orEmpty()
        val iv = inner?.optString("iv").orEmpty()
        // No cipher = the server only sent a status (responseCode / errMsg); describe() can show it.
        if (cipher.isEmpty() || iv.isEmpty()) return root
        val plain = OplusCrypto.decrypt(cipher, iv, session)
        if (BuildConfig.DEBUG) Log.d("OplusV5", "$model $otaVersion [$mode]: ${plain.take(400)}")
        return JSONObject(plain).also { if (!it.has("responseCode")) it.put("responseCode", root.opt("responseCode")) }
    }

    /** Same wrap as OplusCrypto.protectedKeyHeader, but the version is in nanoseconds like the v5 tool sends. */
    private fun protectedKey(s: OplusCrypto.Session, server: OplusServers.Server, nowMs: Long): String {
        val pub = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(server.pubKeyB64)))
        val rsa = Cipher.getInstance("RSA/ECB/OAEPWithSHA-1AndMGF1Padding")
        rsa.init(Cipher.ENCRYPT_MODE, pub)
        val wrapped = Base64.getEncoder().encodeToString(rsa.doFinal(s.keyB64.toByteArray(Charsets.UTF_8)))
        val scene = JSONObject()
            .put("protectedKey", wrapped)
            .put("version", ((nowMs + 86_400_000L) * 1_000_000L).toString())
            .put("negotiationVersion", server.negotiationVersion)
        return JSONObject().put("SCENE_1", scene).toString()
    }

    /** Short form (CPH2653_15.0.0.800(EX01)) gets the tool's default tail; a full otaVersion is sent as is. */
    private fun normalize(v: String) = if (v.count { it == '_' } >= 3) v else "$v.01_0001_197001010000"

    companion object {
        private const val ENDPOINT_UPDATE = "/update/v5"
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
