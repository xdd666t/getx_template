package action

internal data class DartRouteToken(
    val text: String,
    val start: Int,
    val end: Int,
    val isString: Boolean = false,
    val stringValue: String? = null,
) {
    val isIdentifier: Boolean
        get() = !isString && text.first().isDartIdentifierStart()
}

internal class DartRouteLexer(private val source: String) {
    val lineComments = mutableSetOf<Int>()

    fun tokenize(): List<DartRouteToken> = buildList {
        var offset = 0
        while (offset < source.length) {
            when {
                source[offset].isWhitespace() -> offset++
                source.startsWith("//", offset) -> {
                    lineComments += offset
                    offset = lineEnd(offset)
                }
                source.startsWith("/*", offset) -> offset = blockCommentEnd(offset)
                isStringStart(offset) -> {
                    val token = readString(offset)
                    add(token)
                    offset = token.end
                }
                source[offset].isDartIdentifierStart() -> {
                    var end = offset + 1
                    while (source.getOrNull(end)?.isDartIdentifierPart() == true) end++
                    add(DartRouteToken(source.substring(offset, end), offset, end))
                    offset = end
                }
                else -> {
                    add(DartRouteToken(source[offset].toString(), offset, offset + 1))
                    offset++
                }
            }
        }
    }

    private fun isStringStart(offset: Int): Boolean {
        val character = source[offset]
        return character == '\'' || character == '"' ||
            (character == 'r' && (source.getOrNull(offset + 1) == '\'' || source.getOrNull(offset + 1) == '"'))
    }

    private fun readString(start: Int): DartRouteToken {
        val raw = source[start] == 'r'
        val quote = source[start + if (raw) 1 else 0].toString()
        val opening = start + if (raw) 1 else 0
        val multiline = source.startsWith(quote.repeat(3), opening)
        val delimiter = if (multiline) quote.repeat(3) else quote
        val value = StringBuilder()
        var interpolated = false
        var offset = opening + delimiter.length
        if (multiline) {
            val firstLineBreak = source.indexOfAny(charArrayOf('\r', '\n'), offset)
            if (firstLineBreak >= 0 && source.substring(offset, firstLineBreak).all { it == ' ' || it == '\t' }) {
                offset = firstLineBreak + if (source.startsWith("\r\n", firstLineBreak)) 2 else 1
            }
        }
        while (offset < source.length) {
            when {
                source.startsWith(delimiter, offset) -> {
                    val end = offset + delimiter.length
                    return DartRouteToken(source.substring(start, end), start, end, true, value.toString().takeUnless { interpolated })
                }
                !raw && source[offset] == '\\' -> offset = readEscape(offset, value)
                !raw && source[offset] == '$' -> {
                    interpolated = true
                    offset = if (source.getOrNull(offset + 1) == '{') interpolationEnd(offset + 2) else offset + 1
                }
                else -> value.append(source[offset++])
            }
        }
        throw IllegalArgumentException("Unterminated Dart string in route table.")
    }

    private fun readEscape(start: Int, value: StringBuilder): Int {
        val escape = source.getOrNull(start + 1)
            ?: throw IllegalArgumentException("Unterminated Dart escape in route table.")
        val content = start + 2
        if (escape == 'x' || escape == 'u') {
            val braced = escape == 'u' && source.getOrNull(content) == '{'
            val first = content + if (braced) 1 else 0
            val end = if (braced) source.indexOf('}', first) else first + if (escape == 'x') 2 else 4
            require(end in (first + 1)..source.length) { "Invalid Dart escape in route table." }
            val point = source.substring(first, end).toIntOrNull(16)
            require(point != null && Character.isValidCodePoint(point)) { "Invalid Dart escape in route table." }
            value.appendCodePoint(point)
            return end + if (braced) 1 else 0
        }
        value.append(
            when (escape) {
                'b' -> '\b'
                'f' -> '\u000c'
                'n' -> '\n'
                'r' -> '\r'
                't' -> '\t'
                'v' -> '\u000b'
                else -> escape
            },
        )
        return content
    }

    private fun interpolationEnd(start: Int): Int {
        var depth = 1
        var offset = start
        while (offset < source.length) {
            when {
                source.startsWith("//", offset) -> offset = lineEnd(offset)
                source.startsWith("/*", offset) -> offset = blockCommentEnd(offset)
                isStringStart(offset) -> offset = readString(offset).end
                else -> {
                    when (source[offset++]) {
                        '{' -> depth++
                        '}' -> if (--depth == 0) return offset
                    }
                }
            }
        }
        throw IllegalArgumentException("Unterminated Dart interpolation in route table.")
    }

    private fun blockCommentEnd(start: Int): Int {
        var offset = start + 2
        var depth = 1
        while (offset < source.length) {
            when {
                source.startsWith("/*", offset) -> {
                    depth++
                    offset += 2
                }
                source.startsWith("*/", offset) -> {
                    offset += 2
                    if (--depth == 0) return offset
                }
                else -> offset++
            }
        }
        throw IllegalArgumentException("Unterminated Dart comment in route table.")
    }

    private fun lineEnd(start: Int): Int =
        source.indexOfAny(charArrayOf('\r', '\n'), start).let { if (it < 0) source.length else it }
}

private fun Char.isDartIdentifierStart(): Boolean = isLetter() || this == '_' || this == '$'

private fun Char.isDartIdentifierPart(): Boolean = isDartIdentifierStart() || isDigit()
