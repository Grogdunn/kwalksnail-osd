package dev.grogdunn.kwalksnailosd

/**
 * Reads a string field from the top-level object of a JSON document.
 * Nested objects (GitHub author, assets, …) are skipped so `html_url` is the release page.
 */
internal fun jsonTopLevelString(json: String, key: String): String? {
    var index = skipJsonWhitespace(json, 0)
    if (index >= json.length || json[index] != '{') return null
    index++
    while (index < json.length) {
        index = skipJsonWhitespace(json, index)
        if (index >= json.length) return null
        if (json[index] == '}') return null
        if (json[index] != '"') return null
        val parsedKey = readJsonString(json, index) ?: return null
        index = skipJsonWhitespace(json, parsedKey.nextIndex)
        if (index >= json.length || json[index] != ':') return null
        index = skipJsonWhitespace(json, index + 1)
        if (parsedKey.value == key) {
            if (index < json.length && json[index] == '"') {
                return readJsonString(json, index)?.value
            }
            return null
        }
        index = skipJsonValue(json, index) ?: return null
        index = skipJsonWhitespace(json, index)
        when {
            index < json.length && json[index] == ',' -> index++
            index < json.length && json[index] == '}' -> return null
            else -> return null
        }
    }
    return null
}

private data class JsonString(val value: String, val nextIndex: Int)

private fun skipJsonWhitespace(json: String, start: Int): Int {
    var index = start
    while (index < json.length && json[index].isWhitespace()) index++
    return index
}

private fun readJsonString(json: String, start: Int): JsonString? {
    if (start >= json.length || json[start] != '"') return null
    val value = StringBuilder()
    var index = start + 1
    while (index < json.length) {
        when (val character = json[index]) {
            '"' -> return JsonString(value.toString(), index + 1)
            '\\' -> {
                if (index + 1 >= json.length) return null
                when (val escaped = json[index + 1]) {
                    '"', '\\', '/' -> value.append(escaped)
                    'b' -> value.append('\b')
                    'f' -> value.append('\u000C')
                    'n' -> value.append('\n')
                    'r' -> value.append('\r')
                    't' -> value.append('\t')
                    'u' -> {
                        if (index + 5 >= json.length) return null
                        val hex = json.substring(index + 2, index + 6)
                        val code = hex.toIntOrNull(16) ?: return null
                        value.append(code.toChar())
                        index += 4
                    }
                    else -> return null
                }
                index += 2
            }
            else -> {
                if (character.code < 0x20) return null
                value.append(character)
                index++
            }
        }
    }
    return null
}

private fun skipJsonValue(json: String, start: Int): Int? {
    val index = skipJsonWhitespace(json, start)
    if (index >= json.length) return null
    return when (json[index]) {
        '"' -> readJsonString(json, index)?.nextIndex
        '{' -> skipJsonContainer(json, index, '{', '}')
        '[' -> skipJsonContainer(json, index, '[', ']')
        't' -> skipJsonLiteral(json, index, "true")
        'f' -> skipJsonLiteral(json, index, "false")
        'n' -> skipJsonLiteral(json, index, "null")
        '-', in '0'..'9' -> skipJsonNumber(json, index)
        else -> null
    }
}

private fun skipJsonLiteral(json: String, start: Int, literal: String): Int? {
    if (!json.startsWith(literal, start)) return null
    return start + literal.length
}

private fun skipJsonNumber(json: String, start: Int): Int? {
    var index = start
    if (index < json.length && json[index] == '-') index++
    if (index >= json.length || json[index] !in '0'..'9') return null
    while (index < json.length && json[index] in '0'..'9') index++
    if (index < json.length && json[index] == '.') {
        index++
        if (index >= json.length || json[index] !in '0'..'9') return null
        while (index < json.length && json[index] in '0'..'9') index++
    }
    if (index < json.length && (json[index] == 'e' || json[index] == 'E')) {
        index++
        if (index < json.length && (json[index] == '+' || json[index] == '-')) index++
        if (index >= json.length || json[index] !in '0'..'9') return null
        while (index < json.length && json[index] in '0'..'9') index++
    }
    return index
}

private fun skipJsonContainer(json: String, start: Int, open: Char, close: Char): Int? {
    var depth = 0
    var index = start
    while (index < json.length) {
        when (json[index]) {
            '"' -> {
                val parsed = readJsonString(json, index) ?: return null
                index = parsed.nextIndex
                continue
            }
            open -> depth++
            close -> {
                depth--
                if (depth == 0) return index + 1
            }
        }
        index++
    }
    return null
}
