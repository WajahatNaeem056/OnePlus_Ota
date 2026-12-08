package com.oneplus13rgroup.oneplusupdater.data

import com.oneplus13rgroup.oneplusupdater.device.DeviceInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Early Access: asks the OnePlus server (v6) on the "taste" channel for the device's model.
 * The newest OS generation is usually only served there, and only to a request that names a real current build
 * (with that build's patch level). So the phone's own build and the newest real builds from Daniel's catalog are
 * asked one by one, and the newest full package wins. Works for any model/region, nothing device specific.
 */
class OplusEarlySource(
    private val v6: OplusV6Client,
    private val parser: OplusClient,
    private val daniel: DanielCatalog,
) : OtaSource {
    override val type = SourceType.OPLUS_EARLY

    private class Probe(val json: JSONObject?, val pkg: OtaPackage?, val err: String?)

    /** One question to the server: "my phone is on [otaVersion] with patch [patch], what is newer?" */
    private class Ask(val label: String, val otaVersion: String, val patch: String)

    override suspend fun fetch(dev: DeviceInfo, fullOnly: Boolean): SourceOutcome = withContext(Dispatchers.IO) {
        if (OplusV6Client.regionOf(dev.regionId) == null) {
            return@withContext SourceOutcome.Error("Early Access: region ${dev.regionId} not supported")
        }
        val model = RegionGuard.baseModel(dev.model)
        if (model.isBlank()) return@withContext SourceOutcome.Error("Early Access: unknown model")

        val asks = buildAsks(dev, model)
        if (asks.isEmpty()) return@withContext SourceOutcome.Error("Early Access: no real build to ask from for $model")

        val wanted = dev.androidRelease.toIntOrNull()
        val probes = coroutineScope {
            val gate = Semaphore(3)
            asks.map { ask ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        try {
                            val json = v6.query(dev, ask.otaVersion, model, "taste", ask.patch)
                            Probe(json, parser.parse(json, type), null)
                        } catch (e: Exception) {
                            Probe(null, null, e.message ?: e.javaClass.simpleName)
                        }
                    }
                }
            }.awaitAll()
        }

        val best = probes
            .filter { it.pkg != null && (!fullOnly || it.pkg.isFull) }
            .filter { p -> wanted == null || androidOf(p.pkg!!.version).let { it == null || it == wanted } }
            .reduceOrNull { x, y -> if (isNewerVersion(y.pkg!!.version, x.pkg!!.version)) y else x }
        if (best != null) {
            parser.lastRawJson = best.json.toString()
            return@withContext SourceOutcome.Found(best.pkg!!)
        }
        val answered = probes.any { it.err == null }
        // "{}" for the newest asked build just means "nothing newer than this"; the log shows each ask.
        val perAsk = asks.zip(probes).joinToString("; ") { (a, p) ->
            "${a.label}: " + (p.json?.let(parser::describe) ?: p.err ?: "no answer")
        }
        val raw = probes.firstNotNullOfOrNull { it.json }?.toString()?.take(400)
        val msg = if (raw == null) perAsk else "$perAsk | raw: $raw"
        if (answered) SourceOutcome.NoUpdate("Early Access: $msg") else SourceOutcome.Error("Early Access: $msg")
    }

    /**
     * The server only answers "what is newer than the build I am on", and it only knows real builds.
     * So we ask from the phone's own build (if it has one) and from the newest real builds of this model/region
     * in Daniel's catalog, each with that build's own patch level. Nothing here is specific to one model.
     */
    private suspend fun buildAsks(dev: DeviceInfo, model: String): List<Ask> {
        val out = LinkedHashMap<String, Ask>()
        if (dev.otaVersion.isNotBlank() && dev.otaVersion.startsWith(model, ignoreCase = true)) {
            out[dev.otaVersion] = Ask("own", dev.otaVersion, dev.securityPatch)
        }
        // One model number can be sold in several regions: never ask from another region's build.
        // (forRegion would fall back to the whole list when no label matches, so the mixed case is cut here.)
        val all = daniel.releases(model).getOrNull().orEmpty()
        val mixed = all.mapNotNull { it.region?.uppercase() }.distinct().size > 1
        val mine = if (mixed) all.forRegion(dev.regionId).filter { it.region.equals(regionLabel(dev.regionId), ignoreCase = true) } else all
        mine
            .filter { !it.otaVersion.isNullOrBlank() && it.otaVersion.startsWith(model, ignoreCase = true) }
            .take(RECENT_BUILDS) // the catalog is sorted newest first
            .forEach { r ->
                val ota = r.otaVersion!!
                if (ota !in out) out[ota] = Ask(r.version.substringAfter('_'), ota, r.securityPatch.orEmpty())
            }
        return out.values.toList()
    }

    private fun regionLabel(regionId: Int) = when (regionId) { 1 -> "CN"; 2 -> "IN"; 3 -> "EU"; else -> "GLO" }

    private fun androidOf(version: String) =
        Regex("_(\\d+)\\.").find(version)?.groupValues?.get(1)?.toIntOrNull()

    private companion object {
        const val RECENT_BUILDS = 5
    }
}
