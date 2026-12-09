package com.wajahatnaeem.oneplusupdater.data

import com.wajahatnaeem.oneplusupdater.device.DeviceInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withTimeoutOrNull

interface OtaSource {
    val type: SourceType
    suspend fun fetch(dev: DeviceInfo, fullOnly: Boolean): SourceOutcome
}

/** Asks the first group of sources together and keeps the newest package; later groups only run when the earlier ones found nothing. */
class SourceChain(private val groups: List<List<OtaSource>>, private val links: LinkResolver) {
    /** [only] limits the check to one source, used to refresh a link from the same server that gave the package. */
    suspend fun check(dev: DeviceInfo, fullOnly: Boolean, only: SourceType? = null): CheckResult {
        val support = dev.otaSupport
        if (!support.supported) return CheckResult.Failed(listOf(support.message)) // no OTA source for this device: nothing is sent
        val notes = mutableListOf<String>()
        var sawNoUpdate = false
        for (group in groups) {
            // China devices: the OnePlus server only. The backup source is never asked (regionId 1 = China).
            val active = (if (dev.regionId == 1) group.filter { it.type != SourceType.OXYGEN_UPDATER } else group)
                .filter { only == null || it.type == only }
            val took = java.util.concurrent.ConcurrentHashMap<SourceType, Long>()
            suspend fun ask(s: OtaSource): Pair<OtaSource, SourceOutcome> {
                val t0 = System.nanoTime()
                // A stalled server only loses its own answer; the others still count.
                return s to (withTimeoutOrNull(SOURCE_TIMEOUT_MS) {
                    runCatching { s.fetch(dev, fullOnly) }
                        .getOrElse { SourceOutcome.Error("${it.javaClass.simpleName}: ${it.message}") }
                } ?: SourceOutcome.Error("timed out")).also { took[s.type] = (System.nanoTime() - t0) / 1_000_000 }
            }
            // Own Job, so an early answer can be returned without waiting for requests still running.
            val scope = CoroutineScope(currentCoroutineContext() + Job())
            val outs = try {
                val jobs = active.map { s -> s to scope.async { ask(s) } }
                // China: a usable Early Access package is shown at once; otherwise every answer is awaited.
                val early = if (dev.regionId == 1) jobs.firstOrNull { it.first.type == SourceType.OPLUS_EARLY }?.second?.await() else null
                val found = early?.second as? SourceOutcome.Found
                if (early != null && found != null && RegionGuard.verify(dev, found.pkg) !is RegionGuard.Verdict.Mismatch) listOf(early)
                else jobs.map { it.second }.awaitAll()
            } finally {
                scope.cancel()
            }
            var best: OtaPackage? = null
            val found = mutableListOf<OtaPackage>()
            for ((s, _) in outs) { notes += "${s.type.label}: took ${took[s.type] ?: 0} ms" }
            for ((s, out) in outs) when (out) {
                is SourceOutcome.Found -> when (val v = RegionGuard.verify(dev, out.pkg)) {
                    is RegionGuard.Verdict.Mismatch -> {
                        // The source answered, but with a package for another model/region build: never show it.
                        sawNoUpdate = true
                        notes += "${s.type.label}: rejected a package for ${v.found}, this device is ${v.expected}"
                    }
                    else -> {
                        if (v is RegionGuard.Verdict.Unverifiable) notes += "${s.type.label}: package model couldn't be verified"
                        found += out.pkg
                        val b = best
                        // Newest version wins. Same version on both servers: the OnePlus server wins, the backup only fills in when it is newer.
                        val newer = b != null && isNewerVersion(out.pkg.cmpVersion(), b.cmpVersion())
                        val sameButOfficial = b != null && !newer && !isNewerVersion(b.cmpVersion(), out.pkg.cmpVersion()) &&
                            out.pkg.source == SourceType.OPLUS_DIRECT && b.source != SourceType.OPLUS_DIRECT
                        if (b == null || newer || sameButOfficial) best = out.pkg
                    }
                }
                is SourceOutcome.NoUpdate -> { sawNoUpdate = true; notes += "${s.type.label}: ${out.message}" }
                is SourceOutcome.Error -> notes += "${s.type.label}: ${out.message}"
            }
            best?.let { b ->
                val same = found.filter { it !== b && !isNewerVersion(it.cmpVersion(), b.cmpVersion()) && !isNewerVersion(b.cmpVersion(), it.cmpVersion()) }
                val merged = b.copy(
                    changelog = b.changelog ?: same.firstNotNullOfOrNull { it.changelog },
                    securityPatch = b.securityPatch ?: same.firstNotNullOfOrNull { it.securityPatch },
                    changelogUrl = b.changelogUrl ?: same.firstNotNullOfOrNull { it.changelogUrl },
                )
                return CheckResult.Found(withRealName(merged), notes)
            }
        }
        return if (sawNoUpdate) CheckResult.NoPackage(notes) else CheckResult.Failed(notes)
    }

    private suspend fun withRealName(pkg: OtaPackage): OtaPackage {
        if (!pkg.url.contains("/downloadCheck", ignoreCase = true)) return pkg
        val name = links.fileName(pkg.url) ?: return pkg
        return pkg.copy(fileName = name)
    }
}

private fun OtaPackage.cmpVersion() = version.takeIf { it.any(Char::isDigit) } ?: otaVersion.orEmpty()

private const val SOURCE_TIMEOUT_MS = 70_000L // above the worst case of the per-request limits (ServiceLocator.apiHttp)
