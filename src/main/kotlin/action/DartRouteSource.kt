package action

internal class DartRouteSource(val text: String) {
    internal data class Marker(val offset: Int, val indent: String)
    internal data class Directive(
        val keyword: String,
        val start: Int,
        val end: Int,
        val body: List<DartRouteToken>,
    )

    private val lexer = DartRouteLexer(text)
    val tokens = lexer.tokenize()
    private val pairs = matchDelimiters()
    val classBodies = findClassBodies()
    val directives = readDirectives()
    val firstDeclarationOffset: Int
        get() = tokens.getOrNull((directives.lastOrNull()?.end ?: -1) + 1)?.start ?: text.length

    fun marker(name: String): Marker {
        val match = Regex("(?m)^([ \\t]*)// getx_template:$name[ \\t]*(?=\\r?$)")
            .findAll(text)
            .filter { it.range.first + it.groupValues[1].length in lexer.lineComments }
            .singleOrNull()
            ?: throw IllegalArgumentException("Add exactly one // getx_template:$name marker on its own line.")
        return Marker(match.range.first, match.groupValues[1])
    }

    fun closing(index: Int): Int = pairs[index]

    fun tokenBefore(offset: Int): Int = tokens.indexOfLast { it.end <= offset }

    fun enclosing(offset: Int): List<Int> = tokens.indices.filter { index ->
        val closing = pairs[index]
        closing > index && tokens[index].start < offset && tokens[closing].start >= offset
    }

    fun directTokens(first: Int, end: Int): Sequence<Int> = sequence {
        var index = first
        while (index < end) {
            yield(index)
            index = maxOf(index, pairs[index]) + 1
        }
    }

    fun constantOwner(offset: Int): String? {
        val scope = enclosing(offset)
        val owner = scope.singleOrNull()?.let(classBodies::get)
        require(scope.isEmpty() || owner != null) {
            "Place // getx_template:constants at file top level or directly inside a named class."
        }
        require(isDeclarationBoundary(offset, scope.singleOrNull())) {
            "Place // getx_template:constants between declarations."
        }
        return owner
    }

    private fun isDeclarationBoundary(offset: Int, scope: Int?): Boolean {
        val previous = tokenBefore(offset)
        if (previous < 0 || previous == scope || tokens[previous].text == ";") return true
        if (tokens[previous].text != "}") return false

        val opening = pairs[previous]
        if (opening in classBodies) return true
        val header = declarationPrefix(opening, scope)
        return header.none { it.text == "=" } &&
            (tokens.getOrNull(opening - 1)?.text == ")" || header.any { it.text == "get" })
    }

    fun declarationPrefix(before: Int, scope: Int?): List<DartRouteToken> {
        val direct = directTokens((scope ?: -1) + 1, before).toList()
        val boundary = direct.indexOfLast { tokens[it].text == ";" || tokens[it].text == "{" }
        return direct.drop(boundary + 1).map(tokens::get)
    }

    private fun readDirectives(): List<Directive> = buildList {
        var start = 0
        while (start < tokens.size) {
            val keywordIndex = skipMetadata(start)
            val keyword = tokens.getOrNull(keywordIndex)?.text
            if (keyword !in setOf("library", "import", "export", "part")) break
            val end = directTokens(keywordIndex + 1, tokens.size).firstOrNull { tokens[it].text == ";" }
                ?: throw IllegalArgumentException("Unterminated Dart directive in route table.")
            add(Directive(requireNotNull(keyword), start, end, tokens.subList(keywordIndex + 1, end)))
            start = end + 1
        }
    }

    private fun skipMetadata(start: Int): Int {
        var index = start
        while (tokens.getOrNull(index)?.text == "@") {
            index += 2
            while (tokens.getOrNull(index)?.text == ".") index += 2
            if (tokens.getOrNull(index)?.text == "(") index = closing(index) + 1
        }
        return index
    }

    private fun findClassBodies(): Map<Int, String> = buildMap {
        val topLevel = directTokens(0, tokens.size).toList()
        topLevel.forEachIndexed { position, index ->
            if (tokens[index].text != "class") return@forEachIndexed
            val name = tokens.getOrNull(index + 1)?.takeIf { it.isIdentifier } ?: return@forEachIndexed
            val body = topLevel.asSequence().drop(position + 2)
                .firstOrNull { tokens[it].text == "{" || tokens[it].text == ";" }
            if (body != null && tokens[body].text == "{") put(body, name.text)
        }
    }

    private fun matchDelimiters(): IntArray {
        val matching = mapOf(")" to "(", "]" to "[", "}" to "{")
        val stack = mutableListOf<Int>()
        val result = IntArray(tokens.size) { -1 }
        tokens.forEachIndexed { index, token ->
            when (token.text) {
                "(", "[", "{" -> stack.add(index)
                ")", "]", "}" -> {
                    val opening = stack.removeLastOrNull()
                    require(opening != null && tokens[opening].text == matching[token.text]) {
                        "Unbalanced Dart brackets in route table."
                    }
                    result[opening] = index
                    result[index] = opening
                }
            }
        }
        require(stack.isEmpty()) { "Unbalanced Dart brackets in route table." }
        return result
    }
}
