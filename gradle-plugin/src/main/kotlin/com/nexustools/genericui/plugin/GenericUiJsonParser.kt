package com.nexustools.genericui.plugin

import org.gradle.api.GradleException

/**
 * Pure-Kotlin RFC-8259 JSON parser, deterministic sorted JSON writer, and typed extraction helpers
 * shared across manifest serialization and declarative extension descriptor loading.
 */
object GenericUiJsonParser {

    fun parseRootObject(src: String, sourceLabel: String = "JSON"): Map<String, Any?> {
        val parser = RecursiveParser(src, sourceLabel)
        return parser.parseRootObject()
    }

    fun parseValue(src: String, sourceLabel: String = "JSON"): Any? {
        val parser = RecursiveParser(src, sourceLabel)
        return parser.parseRootValue()
    }

    fun writeJsonValue(value: Any?, out: StringBuilder) {
        when (value) {
            null -> out.append("null")
            is Boolean -> out.append(if (value) "true" else "false")
            is Number -> out.append(value.toString())
            is String -> writeJsonString(value, out)
            is Map<*, *> -> {
                out.append('{')
                val sortedKeys = value.keys.mapNotNull { it?.toString() }.sorted()
                sortedKeys.forEachIndexed { idx, key ->
                    if (idx > 0) out.append(',')
                    writeJsonString(key, out)
                    out.append(':')
                    writeJsonValue(value[key], out)
                }
                out.append('}')
            }
            is Iterable<*> -> {
                out.append('[')
                var first = true
                for (elem in value) {
                    if (!first) out.append(',')
                    first = false
                    writeJsonValue(elem, out)
                }
                out.append(']')
            }
            else -> writeJsonString(value.toString(), out)
        }
    }

    fun writeJsonString(text: String, out: StringBuilder) {
        out.append('"')
        for (ch in text) {
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> if (ch.code < 0x20) {
                    out.append("\\u")
                    out.append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    out.append(ch)
                }
            }
        }
        out.append('"')
    }

    @Suppress("UNCHECKED_CAST")
    fun asObject(raw: Any?): Map<String, Any?>? = raw as? Map<String, Any?>

    fun Map<String, Any?>.obj(key: String): Map<String, Any?>? = asObject(this[key])

    fun Map<String, Any?>.str(key: String): String? = this[key] as? String

    fun Map<String, Any?>.bool(key: String): Boolean? = this[key] as? Boolean

    fun Map<String, Any?>.int(key: String): Int? = (this[key] as? Number)?.toInt()

    fun Map<String, Any?>.long(key: String): Long? = (this[key] as? Number)?.toLong()

    fun Map<String, Any?>.stringList(key: String): List<String> =
        (this[key] as? List<*>)?.mapNotNull { it as? String }.orEmpty()

    fun Map<String, Any?>.objList(key: String): List<Map<String, Any?>> =
        (this[key] as? List<*>)?.mapNotNull { asObject(it) }.orEmpty()

    fun Map<String, Any?>.stringMap(key: String): Map<String, String> {
        val m = obj(key) ?: return emptyMap()
        val result = linkedMapOf<String, String>()
        for (k in m.keys.sorted()) {
            val v = m[k] as? String ?: continue
            result[k] = v
        }
        return result
    }

    fun Map<String, Any?>.stringListMap(key: String): Map<String, List<String>> {
        val m = obj(key) ?: return emptyMap()
        val result = linkedMapOf<String, List<String>>()
        for (k in m.keys.sorted()) {
            val arr = (m[k] as? List<*>)?.mapNotNull { it as? String } ?: continue
            result[k] = arr
        }
        return result
    }

    private class RecursiveParser(
        private val src: String,
        private val sourceLabel: String
    ) {
        private var pos: Int = 0

        fun parseRootObject(): Map<String, Any?> {
            skipWhitespace()
            val value = parseObject()
            skipWhitespace()
            if (pos < src.length) {
                throw GradleException("Unexpected trailing JSON content at index $pos in $sourceLabel.")
            }
            return value
        }

        fun parseRootValue(): Any? {
            skipWhitespace()
            val value = parseValue()
            skipWhitespace()
            if (pos < src.length) {
                throw GradleException("Unexpected trailing JSON content at index $pos in $sourceLabel.")
            }
            return value
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) {
                throw GradleException("Unexpected end of $sourceLabel.")
            }
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> throw GradleException("Unexpected JSON token '${src[pos]}' at index $pos in $sourceLabel.")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            skipWhitespace()
            val result = linkedMapOf<String, Any?>()
            if (peek('}')) {
                pos++
                return result
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                result[key] = value
                skipWhitespace()
                if (peek(',')) {
                    pos++
                } else if (peek('}')) {
                    pos++
                    return result
                } else {
                    throw GradleException("Expected ',' or '}' in JSON object at index $pos in $sourceLabel.")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            skipWhitespace()
            val result = mutableListOf<Any?>()
            if (peek(']')) {
                pos++
                return result
            }
            while (true) {
                result.add(parseValue())
                skipWhitespace()
                if (peek(',')) {
                    pos++
                } else if (peek(']')) {
                    pos++
                    return result
                } else {
                    throw GradleException("Expected ',' or ']' in JSON array at index $pos in $sourceLabel.")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) {
                            throw GradleException("Unterminated escape sequence in JSON string in $sourceLabel.")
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
                                if (pos + 4 > src.length) {
                                    throw GradleException("Invalid \\u escape in JSON string in $sourceLabel.")
                                }
                                val hex = src.substring(pos, pos + 4)
                                val codeUnit = if (hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                                    hex.toIntOrNull(16)
                                } else {
                                    null
                                } ?: throw GradleException("Invalid \\u escape '\\u$hex' in JSON string in $sourceLabel.")
                                pos += 4
                                sb.append(codeUnit.toChar())
                            }
                            else -> throw GradleException("Invalid JSON escape '\\$esc' at index ${pos - 1} in $sourceLabel.")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw GradleException("Unterminated JSON string in $sourceLabel.")
        }

        private fun parseBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else if (src.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                throw GradleException("Invalid JSON boolean at index $pos in $sourceLabel.")
            }
        }

        private fun parseNull(): Any? {
            if (src.startsWith("null", pos)) {
                pos += 4
                return null
            }
            throw GradleException("Invalid JSON null literal at index $pos in $sourceLabel.")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val raw = src.substring(start, pos)
            return if (isFloat) {
                raw.toDoubleOrNull() ?: throw GradleException("Invalid JSON number '$raw' at index $start in $sourceLabel.")
            } else {
                raw.toLongOrNull() ?: throw GradleException("Invalid JSON number '$raw' at index $start in $sourceLabel.")
            }
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(expected: Char): Boolean = pos < src.length && src[pos] == expected

        private fun expect(expected: Char) {
            if (pos >= src.length || src[pos] != expected) {
                throw GradleException("Expected '$expected' at index $pos in $sourceLabel.")
            }
            pos++
        }
    }
}
