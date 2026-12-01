package com.wajahatnaeem.oneplusota.data

import com.wajahatnaeem.oneplusota.device.DeviceInfo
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
 * The newest OS generation is usually only served there; the build letter (A/C/F/H/J) picks the generation,
 * so a few letters are tried and the newest full package wins. Works for any model/region, nothing device specific.
 */
class OplusEarlySource(private val v6: OplusV6Client, private val parser: OplusClient) : OtaSource {
    override val type = SourceType.OPLUS_EARLY

    private class Probe(val json: JSONObject?, val pkg: OtaPackage?, val err: String?)

    override suspend fun fetch(dev: DeviceInfo, fullOnly: Boolean): SourceOutcome = withContext(Dispatchers.IO) {
        if (OplusV6Client.regionOf(dev.regionId) == null) {
            return@withContext SourceOutcome.Error("Early Access: region ${dev.regionId} not supported")
        }
        val model = RegionGuard.baseModel(dev.model)
        if (model.isBlank()) return@withContext SourceOutcome.Error("Early Access: unknown model")

        val letterRx = Regex("_11[._]([A-Z])\\.", RegexOption.IGNORE_CASE)
        val own = listOf(dev.otaVersion, dev.displayVersion, dev.fullOsVersion)
            .firstNotNullOfOrNull { letterRx.find(it)?.groupValues?.get(1)?.uppercase() }
        val letters = (listOfNotNull(own) + LETTERS).distinct()
        // The first digit of the 4-digit field follows the letter (A0 C1 F2 H3 J4) and is one higher on the newest generation
        // (Daniel's catalog: 17 builds exist as A1, C2, F3, H4). Both are asked, so the newest generation is reached.
        val asks = letters.flatMap { l ->
            val base = LETTERS.indexOf(l).takeIf { it >= 0 } ?: 0
            listOf(base, base + 1).map { d -> "$l$d" to "${model}_11.$l.01_${d}001_197001010000" }
        }
        val labels = asks.map { it.first }

        val probes = coroutineScope {
            val gate = Semaphore(3)
            asks.map { (_, otaVersion) ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        try {
                            val json = v6.query(dev, otaVersion, model, "taste")
                            Probe(json, parser.parse(json, type), null)
                        } catch (e: Exception) {
                            Probe(null, null, e.message ?: e.javaClass.simpleName)
                        }
                    }
                }
            }.awaitAll()
        }

        val best = probes.filter { it.pkg != null && (!fullOnly || it.pkg.isFull) }
            .reduceOrNull { x, y -> if (isNewerVersion(y.pkg!!.version, x.pkg!!.version)) y else x }
        if (best != null) {
            parser.lastRawJson = best.json.toString()
            return@withContext SourceOutcome.Found(best.pkg!!)
        }
        val answered = probes.any { it.err == null }
        // One short result per build letter, plus the first raw reply, so an unknown code can be read from the log.
        val perLetter = labels.zip(probes).joinToString("; ") { (l, p) ->
            "$l: " + (p.json?.let(parser::describe) ?: p.err ?: "no answer")
        }
        val raw = probes.firstNotNullOfOrNull { it.json }?.toString()?.take(400)
        val msg = if (raw == null) perLetter else "$perLetter | raw: $raw"
        if (answered) SourceOutcome.NoUpdate("Early Access: $msg") else SourceOutcome.Error("Early Access: $msg")
    }

    private companion object {
        val LETTERS = listOf('A', 'C', 'F', 'H', 'J').map { it.toString() }
    }
}
