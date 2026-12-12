package com.collingstudio.netpulse.data

/** Conservative validation for host names / IP literals typed by the user. */
object HostValidator {
    private val regex = Regex("^[A-Za-z0-9]([A-Za-z0-9._:-]{0,251}[A-Za-z0-9])?$")
    fun isValid(host: String): Boolean = regex.matches(host.trim())
}
