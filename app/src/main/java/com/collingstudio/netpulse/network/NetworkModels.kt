package com.collingstudio.netpulse.network

enum class ConnType(val key: String) {
    WIFI("wifi"), MOBILE("mobile"), ETHERNET("ethernet"), VPN("vpn"), OTHER("other"), NONE("none");

    companion object {
        fun fromKey(key: String): ConnType = entries.firstOrNull { it.key == key } ?: OTHER
    }
}

data class Capability(val name: String, val enabled: Boolean)

data class NetworkSnapshot(
    val connected: Boolean,
    val validated: Boolean,
    val type: ConnType,
    val localAddresses: List<String> = emptyList(),
    val dnsServers: List<String> = emptyList(),
    val interfaceName: String? = null,
    val domains: String? = null,
    val downKbps: Int? = null,
    val upKbps: Int? = null,
    val capabilities: List<Capability> = emptyList(),
) {
    companion object {
        val NONE = NetworkSnapshot(connected = false, validated = false, type = ConnType.NONE)
    }
}
