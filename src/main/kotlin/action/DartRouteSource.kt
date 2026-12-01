package action

/** Small lexical view, not a Dart parser. Offsets and newlines match the original source. */
internal class DartRouteSource(private val source: String) {
    private val masked = source.toCharArray()
    val lineComments = mutableSetOf<Int>()
    val literals = mutableListOf<String>()
    val code: String

    init {
        scan(0, false)
        code = String(masked)
    }

    private fun blank(start: Int, end: Int) {
        for (i in start until end) if (source[i] != '\n' && source[i] != '\r') masked[i] = ' '
    }

    private fun scan(start: Int, interpolation: Boolean): Int {
        var i = start
        var depth = 0
        while (i < source.length) {
            when {
                source.startsWith("//", i) -> {
                    val end = source.indexOf('\n', i).let { if (it < 0) source.length else it }
                    lineComments.add(i)
                    blank(i, end)
                    i = end
                }
                source.startsWith("/*", i) -> {
                    val begin = i
                    i += 2
                    var nesting = 1
                    while (i < source.length && nesting > 0) {
                        when {
                            source.startsWith("/*", i) -> { nesting++; i += 2 }
                            source.startsWith("*/", i) -> { nesting--; i += 2 }
                            else -> i++
                        }
                    }
                    require(nesting == 0) { "Unterminated Dart comment in route table." }
                    blank(begin, i)
                }
                source[i] == '\'' || source[i] == '"' ||
                    (source[i] == 'r' && source.getOrNull(i + 1) in listOf('\'', '"')) -> {
                    i = stringEnd(i)
                }
                interpolation && source[i] == '}' && depth == 0 -> return i + 1
                else -> {
                    if (source[i] == '{') depth++
                    if (source[i] == '}') depth--
                    i++
                }
            }
        }
        require(!interpolation) { "Unterminated Dart interpolation in route table." }
        return i
    }

    private fun stringEnd(start: Int): Int {
        val raw = source[start] == 'r'
        val quote = start + if (raw) 1 else 0
        val delimiter = if (source.startsWith(source[quote].toString().repeat(3), quote))
            source[quote].toString().repeat(3) else source[quote].toString()
        val contentStart = quote + delimiter.length
        var i = contentStart
        var interpolated = false
        while (i < source.length) {
            when {
                source.startsWith(delimiter, i) -> {
                    if (!interpolated) literals.add(source.substring(contentStart, i))
                    val end = i + delimiter.length
                    lineComments.removeAll { it in start until end }
                    blank(start, end)
                    return end
                }
                !raw && source[i] == '\\' -> i += 2
                !raw && source.startsWith("\${", i) -> {
                    interpolated = true
                    i = scan(i + 2, true)
                }
                !raw && source[i] == '$' -> { interpolated = true; i++ }
                else -> i++
            }
        }
        throw IllegalArgumentException("Unterminated Dart string in route table.")
    }

    /** Only top level and a direct member of a named class are safe insertion sites. */
    fun constantOwner(offset: Int): String? {
        data class Scope(val delimiter: Char, val owner: String?)
        val stack = mutableListOf<Scope>()
        var boundary = 0
        for (i in 0 until offset) {
            when (val ch = code[i]) {
                '{', '[', '(' -> {
                    val header = code.substring(boundary, i).trim()
                        .replace(Regex("""@[A-Za-z_$][\w$.]*\s*"""), "")
                    val owner = if (ch == '{' && stack.isEmpty()) {
                        Regex("""(?s)(?:(?:abstract|base|final|interface|sealed|mixin)\s+)*class\s+([A-Za-z_$][\w$]*)(?:\s[^=;{}]*)?""")
                            .matchEntire(header)?.groupValues?.get(1)
                            ?: Regex("""(?s)(?:(?:abstract|base|final|interface|sealed|mixin)\s+)*class\s+([A-Za-z_$][\w$]*)<[^=;{}]*""")
                                .matchEntire(header)?.groupValues?.get(1)
                    } else null
                    stack.add(Scope(ch, owner))
                    boundary = i + 1
                }
                '}', ']', ')' -> {
                    val expected = when (ch) { '}' -> '{'; ']' -> '['; else -> '(' }
                    require(stack.lastOrNull()?.delimiter == expected) { "Unbalanced Dart scope before route marker." }
                    stack.removeAt(stack.lastIndex)
                    boundary = i + 1
                }
                ';' -> boundary = i + 1
            }
        }
        if (stack.isEmpty()) return null
        require(stack.size == 1 && stack.single().owner != null) {
            "Place // getx_template:constants at file top level or directly inside a named class, not a method or initializer."
        }
        return stack.single().owner
    }
}
