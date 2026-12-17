package com.abk.extension.fido

import java.security.MessageDigest
import java.util.Base64
import org.json.JSONObject

internal fun androidOrigin(certificate: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(certificate)
    return "android:apk-key-hash:" + Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
}

internal class PasskeyFilter(val rpId: String, private val allowed: List<ByteArray>) {
    fun accepts(id: ByteArray) = allowed.isEmpty() || allowed.any { it.contentEquals(id) }

    fun matches(record: FidoCredentialRecord) = record.rpId == rpId &&
        (if (allowed.isEmpty()) record.resident else accepts(record.credId))

    companion object {
        fun parse(json: JSONObject): PasskeyFilter {
            val rp = json.getString("rpId")
            require(rp.isNotBlank())
            val list = if (json.has("allowCredentials")) json.getJSONArray("allowCredentials") else null
            // An explicit list with no supported IDs must never become discovery.
            val ids = List(list?.length() ?: 0) { i ->
                val descriptor = requireNotNull(list).getJSONObject(i)
                require(descriptor.getString("type") == "public-key")
                Base64.getUrlDecoder().decode(descriptor.getString("id"))
            }
            return PasskeyFilter(rp, ids)
        }
    }
}
