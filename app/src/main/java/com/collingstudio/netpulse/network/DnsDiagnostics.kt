package com.collingstudio.netpulse.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetAddress
import java.net.UnknownHostException

enum class DnsVerdict { OK, DOMAIN_PROBLEM, DNS_UNAVAILABLE, NO_CONNECTION }
enum class DnsErrorKind { NOT_FOUND, TIMEOUT, OTHER }

data class DnsLookup(
    val domain: String,
    val addresses: List<String>,
    val firstMs: Double?,
    val repeatMs: Double?,
    val errorKind: DnsErrorKind?,
    val errorMessage: String?,
) {
    val ok: Boolean get() = errorKind == null
}

data class DnsReport(
    val target: DnsLookup,
    val control: DnsLookup?,
    val dnsServers: List<String>,
    val verdict: DnsVerdict,
)

/**
 * Uses the device resolver (the same one every app uses). The second lookup of a name is usually
 * answered from the OS cache, which is why it is reported separately as "repeat".
 */
class DnsDiagnostics(private val provider: NetworkInfoProvider, private val pinger: PingTester) {
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private sealed interface Res {
        data class Ok(val addresses: List<String>) : Res
        data class Fail(val kind: DnsErrorKind, val message: String?) : Res
    }

    suspend fun run(domain: String): DnsReport {
        val target = lookup(domain)
        val control = if (domain.equals(CONTROL_DOMAIN, ignoreCase = true)) null else lookup(CONTROL_DOMAIN)
        val verdict = when {
            target.ok -> DnsVerdict.OK
            control?.ok == true -> DnsVerdict.DOMAIN_PROBLEM
            else -> {
                // IP literal: reachable without DNS
                if (pinger.probeHost("1.1.1.1", 443, 2000) != null) DnsVerdict.DNS_UNAVAILABLE else DnsVerdict.NO_CONNECTION
            }
        }
        return DnsReport(target, control, provider.snapshot().dnsServers, verdict)
    }

    suspend fun lookup(domain: String): DnsLookup = withContext(Dispatchers.IO) {
        val t0 = System.nanoTime()
        val first = resolve(domain)
        val firstMs = (System.nanoTime() - t0) / 1e6
        when (first) {
            is Res.Ok -> {
                val t1 = System.nanoTime()
                resolve(domain)
                val repeatMs = (System.nanoTime() - t1) / 1e6
                DnsLookup(domain, first.addresses, firstMs, repeatMs, null, null)
            }
            is Res.Fail -> DnsLookup(domain, emptyList(), null, null, first.kind, first.message)
        }
    }

    private suspend fun resolve(domain: String): Res {
        val job = ioScope.async {
            try {
                Res.Ok(InetAddress.getAllByName(domain).mapNotNull { it.hostAddress }.distinct())
            } catch (e: UnknownHostException) {
                Res.Fail(DnsErrorKind.NOT_FOUND, e.message)
            } catch (e: Exception) {
                Res.Fail(DnsErrorKind.OTHER, e.message)
            }
        }
        return withTimeoutOrNull(6000) { job.await() } ?: Res.Fail(DnsErrorKind.TIMEOUT, null)
    }

    companion object {
        const val CONTROL_DOMAIN = "example.com"
    }
}
