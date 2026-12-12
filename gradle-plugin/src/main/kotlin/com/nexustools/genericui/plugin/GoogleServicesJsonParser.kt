package com.nexustools.genericui.plugin

import org.gradle.api.GradleException
import java.io.File

/**
 * Pure-Kotlin parser for Firebase `google-services.json` files producing Android
 * `values/genericui_google_services.xml` resource entries without external JSON dependencies.
 */
object GoogleServicesJsonParser {

    /**
     * Parses [googleServicesFile] for Android [packageName] and returns the rendered
     * `values/genericui_google_services.xml` content, throwing [GradleException] on missing
     * files, malformed JSON, missing matching client entries, or missing required fields.
     */
    fun parseAndRenderValuesXml(googleServicesFile: File, packageName: String): String {
        if (!googleServicesFile.exists() || !googleServicesFile.isFile) {
            throw GradleException(
                "Firebase google-services.json file does not exist: ${googleServicesFile.absolutePath}"
            )
        }
        val cleanPackage = packageName.trim()
        if (cleanPackage.isEmpty()) {
            throw GradleException(
                "Cannot resolve Firebase google-services.json (${googleServicesFile.absolutePath}) " +
                    "because Android packageName / appId is blank."
            )
        }
        val rawJson = try {
            googleServicesFile.readText(Charsets.UTF_8)
        } catch (t: Throwable) {
            throw GradleException(
                "Failed to read Firebase google-services.json (${googleServicesFile.absolutePath}): ${t.message}",
                t
            )
        }
        if (rawJson.isBlank()) {
            throw GradleException(
                "Malformed Firebase google-services.json (${googleServicesFile.absolutePath}): file is empty."
            )
        }

        val root = try {
            StrictJsonParser(rawJson).parseRootObject()
        } catch (ex: IllegalArgumentException) {
            throw GradleException(
                "Malformed Firebase google-services.json (${googleServicesFile.absolutePath}): ${ex.message}",
                ex
            )
        }

        val projectInfo = root["project_info"] as? Map<*, *>
            ?: throw GradleException(
                "Malformed Firebase google-services.json (${googleServicesFile.absolutePath}): missing 'project_info' object."
            )
        val projectId = (projectInfo["project_id"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw GradleException(
                "Missing required 'project_info.project_id' in Firebase google-services.json (${googleServicesFile.absolutePath})."
            )
        val projectNumber = (projectInfo["project_number"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw GradleException(
                "Missing required 'project_info.project_number' in Firebase google-services.json (${googleServicesFile.absolutePath})."
            )
        val storageBucket = (projectInfo["storage_bucket"] as? String)?.trim()?.takeIf { it.isNotEmpty() }

        val clients = root["client"] as? List<*>
            ?: throw GradleException(
                "Malformed Firebase google-services.json (${googleServicesFile.absolutePath}): missing 'client' array."
            )
        if (clients.isEmpty()) {
            throw GradleException(
                "Firebase google-services.json (${googleServicesFile.absolutePath}) contains no entries in 'client' array."
            )
        }

        val availablePackages = mutableListOf<String>()
        var matchedClient: Map<*, *>? = null
        for (entry in clients) {
            val clientMap = entry as? Map<*, *> ?: continue
            val clientInfo = clientMap["client_info"] as? Map<*, *> ?: continue
            val androidInfo = clientInfo["android_client_info"] as? Map<*, *> ?: continue
            val pkg = (androidInfo["package_name"] as? String)?.trim().orEmpty()
            if (pkg.isNotEmpty()) {
                availablePackages.add(pkg)
                if (pkg == cleanPackage && matchedClient == null) {
                    matchedClient = clientMap
                }
            }
        }
        if (matchedClient == null) {
            val availableStr = if (availablePackages.isEmpty()) {
                "<none>"
            } else {
                availablePackages.joinToString(", ")
            }
            throw GradleException(
                "No matching client for Android package '$cleanPackage' found in Firebase google-services.json " +
                    "(${googleServicesFile.absolutePath}). Available packages: $availableStr."
            )
        }

        val matchedClientInfo = matchedClient["client_info"] as? Map<*, *>
            ?: throw GradleException(
                "Missing 'client_info' for package '$cleanPackage' in Firebase google-services.json (${googleServicesFile.absolutePath})."
            )
        val googleAppId = (matchedClientInfo["mobilesdk_app_id"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw GradleException(
                "Missing required 'client_info.mobilesdk_app_id' for package '$cleanPackage' in Firebase google-services.json (${googleServicesFile.absolutePath})."
            )

        val apiKeys = matchedClient["api_key"] as? List<*>
        val googleApiKey = apiKeys
            ?.asSequence()
            ?.mapNotNull { (it as? Map<*, *>)?.get("current_key") as? String }
            ?.map { it.trim() }
            ?.firstOrNull { it.isNotEmpty() }
            ?: throw GradleException(
                "Missing required 'api_key[0].current_key' for package '$cleanPackage' in Firebase google-services.json (${googleServicesFile.absolutePath})."
            )

        val defaultWebClientId = findWebClientId(matchedClient["oauth_client"] as? List<*>)
            ?: ((matchedClient["services"] as? Map<*, *>)
                ?.get("appinvite_service") as? Map<*, *>)
                ?.let { findWebClientId(it["other_platform_oauth_client"] as? List<*>) }

        return buildString {
            appendLine("""<?xml version="1.0" encoding="utf-8"?>""")
            appendLine("""<resources>""")
            appendStringEntry("google_app_id", googleAppId)
            appendStringEntry("gcm_defaultSenderId", projectNumber)
            appendStringEntry("google_api_key", googleApiKey)
            appendStringEntry("project_id", projectId)
            if (storageBucket != null) {
                appendStringEntry("google_storage_bucket", storageBucket)
            }
            if (defaultWebClientId != null) {
                appendStringEntry("default_web_client_id", defaultWebClientId)
            }
            appendLine("""</resources>""")
        }
    }

    private fun findWebClientId(oauthClients: List<*>?): String? {
        if (oauthClients == null) return null
        for (entry in oauthClients) {
            val map = entry as? Map<*, *> ?: continue
            val typeNum = when (val rawType = map["client_type"]) {
                is Number -> rawType.toInt()
                is String -> rawType.trim().toIntOrNull()
                else -> null
            }
            if (typeNum == 3) {
                val clientId = (map["client_id"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                if (clientId != null) return clientId
            }
        }
        return null
    }

    private fun StringBuilder.appendStringEntry(name: String, value: String) {
        appendLine("""    <string name="${escapeXml(name)}" translatable="false">${escapeXml(value)}</string>""")
    }

    private fun escapeXml(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private class StrictJsonParser(private val src: String) {
        private var pos: Int = 0
        private val len: Int = src.length

        fun parseRootObject(): Map<String, Any?> {
            skipWhitespace()
            if (pos >= len || src[pos] != '{') {
                throw IllegalArgumentException("Expected top-level JSON object '{' at offset $pos.")
            }
            val result = parseObject()
            skipWhitespace()
            if (pos < len) {
                throw IllegalArgumentException("Unexpected trailing character '${src[pos]}' at offset $pos.")
            }
            return result
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= len) {
                throw IllegalArgumentException("Unexpected end of JSON input at offset $pos.")
            }
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected token '${src[pos]}' at offset $pos.")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expectChar('{')
            skipWhitespace()
            val map = linkedMapOf<String, Any?>()
            if (pos < len && src[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                if (pos >= len || src[pos] != '"') {
                    throw IllegalArgumentException("Expected string object key at offset $pos.")
                }
                val key = parseString()
                skipWhitespace()
                expectChar(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos >= len) {
                    throw IllegalArgumentException("Unterminated JSON object at offset $pos.")
                }
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' in object at offset $pos.")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expectChar('[')
            skipWhitespace()
            val list = mutableListOf<Any?>()
            if (pos < len && src[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                if (pos >= len) {
                    throw IllegalArgumentException("Unterminated JSON array at offset $pos.")
                }
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' in array at offset $pos.")
                }
            }
        }

        private fun parseString(): String {
            expectChar('"')
            val sb = StringBuilder()
            while (pos < len) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= len) {
                            throw IllegalArgumentException("Unterminated escape sequence in string at offset $pos.")
                        }
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > len) {
                                    throw IllegalArgumentException("Incomplete unicode escape at offset $pos.")
                                }
                                val hex = src.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw IllegalArgumentException("Invalid unicode escape '\\u$hex' at offset $pos.")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape '\\$esc' at offset ${pos - 1}.")
                        }
                    }
                    else -> {
                        if (ch.code < 0x20) {
                            throw IllegalArgumentException("Unescaped control character in JSON string at offset ${pos - 1}.")
                        }
                        sb.append(ch)
                    }
                }
            }
            throw IllegalArgumentException("Unterminated JSON string.")
        }

        private fun parseLiteral(expected: String, value: Any?): Any? {
            if (!src.startsWith(expected, startIndex = pos)) {
                throw IllegalArgumentException("Invalid literal at offset $pos (expected '$expected').")
            }
            pos += expected.length
            return value
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            if (pos >= len || !src[pos].isDigit()) {
                throw IllegalArgumentException("Invalid JSON number at offset $start.")
            }
            if (src[pos] == '0') {
                pos++
            } else {
                while (pos < len && src[pos].isDigit()) pos++
            }
            var isFloat = false
            if (pos < len && src[pos] == '.') {
                isFloat = true
                pos++
                if (pos >= len || !src[pos].isDigit()) {
                    throw IllegalArgumentException("Invalid fractional JSON number at offset $start.")
                }
                while (pos < len && src[pos].isDigit()) pos++
            }
            if (pos < len && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < len && (src[pos] == '+' || src[pos] == '-')) pos++
                if (pos >= len || !src[pos].isDigit()) {
                    throw IllegalArgumentException("Invalid exponent in JSON number at offset $start.")
                }
                while (pos < len && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) {
                token.toDoubleOrNull()
                    ?: throw IllegalArgumentException("Invalid floating-point number '$token' at offset $start.")
            } else {
                token.toLongOrNull()
                    ?: token.toDoubleOrNull()
                    ?: throw IllegalArgumentException("Invalid integer number '$token' at offset $start.")
            }
        }

        private fun skipWhitespace() {
            while (pos < len && src[pos].isWhitespace()) {
                pos++
            }
        }

        private fun expectChar(expected: Char) {
            if (pos >= len || src[pos] != expected) {
                val actual = if (pos < len) "'${src[pos]}'" else "EOF"
                throw IllegalArgumentException("Expected '$expected' at offset $pos, found $actual.")
            }
            pos++
        }
    }
}
