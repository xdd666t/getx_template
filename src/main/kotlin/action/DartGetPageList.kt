package action

internal class DartGetPageList(private val source: DartRouteSource, offset: Int) {
    private data class PageCall(val reference: String, val opening: Int)

    private val tokens = source.tokens
    private val scopes = source.enclosing(offset)
    private val opening = scopes.lastOrNull()
        ?.takeIf { tokens[it].text == "[" }
        ?: throw IllegalArgumentException("Place // getx_template:pages directly inside a GetPage list.")
    private val owner = scopes.getOrNull(scopes.lastIndex - 1)?.let(source.classBodies::get)
    private val references = getPageImports()
    private val calls = source.directTokens(opening + 1, source.closing(opening)).mapNotNull(::pageCall).toList()

    val reference: String

    init {
        require(scopes.size == 1 || scopes.size == 2 && owner != null) {
            "Place // getx_template:pages in a top-level or class route list."
        }
        val previous = source.tokenBefore(offset)
        require(previous == opening || tokens[previous].text == "," && !insideTypeArguments(offset)) {
            "Place // getx_template:pages after a list entry's trailing comma."
        }
        require(references.isNotEmpty()) {
            "Import GetPage from package:get/get.dart in the route table."
        }
        val listTypeStart = angleStartBefore(opening)
        val assignment = (listTypeStart ?: opening) - 1
        val declaration = source.declarationPrefix(assignment, scopes.getOrNull(scopes.lastIndex - 1))
        require(tokens.getOrNull(assignment)?.text == "=" &&
            declaration.lastOrNull()?.isIdentifier == true &&
            declaration.none { it.text == "const" } &&
            tokens.getOrNull(source.closing(opening) + 1)?.text == ";") {
            "Place // getx_template:pages in a non-const route list initializer."
        }
        val type = listTypeStart?.let { tokens.subList(it + 1, opening - 1) }
            ?: declaredListType(assignment - 1)
        reference = (if (type == null) calls.firstOrNull()?.reference else references.firstOrNull { matchesType(type, it) })
            ?: throw IllegalArgumentException("Use a GetPage list type or an existing GetPage entry at // getx_template:pages.")
    }

    fun registeredNames(constants: DartRouteConstants): Sequence<String> = calls.asSequence()
        .mapNotNull { constants.resolve(nameArgument(it.opening), owner) }

    private fun getPageImports(): List<String> = source.directives.mapNotNull { directive ->
        if (directive.keyword != "import" || directive.body.firstOrNull()?.stringValue != "package:get/get.dart") {
            return@mapNotNull null
        }
        val modifiers = directive.body.drop(1)
        val combinators = modifiers.indices.filter { modifiers[it].text == "show" || modifiers[it].text == "hide" }
        val visible = combinators.withIndex().all { (position, start) ->
            val end = combinators.getOrNull(position + 1) ?: modifiers.size
            val includesGetPage = modifiers.subList(start + 1, end).any { it.text == "GetPage" }
            if (modifiers[start].text == "show") includesGetPage else !includesGetPage
        }
        if (!visible) return@mapNotNull null
        val alias = modifiers.indexOfFirst { it.text == "as" }
        if (alias == -1) "GetPage" else modifiers.getOrNull(alias + 1)?.takeIf { it.isIdentifier }?.text?.plus(".GetPage")
    }.distinct()

    private fun declaredListType(variable: Int): List<DartRouteToken>? {
        val start = angleStartBefore(variable) ?: return null
        if (tokens.getOrNull(start - 1)?.text != "List") return null
        return tokens.subList(start + 1, variable - 1)
    }

    private fun matchesType(type: List<DartRouteToken>, reference: String): Boolean {
        val identifier = type.takeWhile { it.text != "<" }.joinToString("") { it.text }
        return identifier == reference
    }

    private fun pageCall(index: Int): PageCall? {
        if (tokens.getOrNull(index - 1)?.text == ".") return null
        for (reference in references) {
            val qualified = reference.contains('.')
            val after = index + if (qualified) 3 else 1
            if ((qualified && (tokens[index].text != reference.substringBefore('.') ||
                    tokens.getOrNull(index + 1)?.text != "." || tokens.getOrNull(index + 2)?.text != "GetPage")) ||
                (!qualified && tokens[index].text != "GetPage")) continue
            val args = if (tokens.getOrNull(after)?.text == "<") {
                angleEndAfter(after)?.plus(1) ?: continue
            } else {
                after
            }
            if (tokens.getOrNull(args)?.text == "(") return PageCall(reference, args)
        }
        return null
    }

    private fun nameArgument(opening: Int): List<DartRouteToken> {
        val end = source.closing(opening)
        val direct = source.directTokens(opening + 1, end).toList()
        val name = direct.indexOfFirst { index ->
            tokens[index].text == "name" && tokens[index + 1].text == ":" &&
                (index == opening + 1 || tokens[index - 1].text == ",")
        }
        if (name < 0) return emptyList()
        val value = direct[name] + 2
        val boundary = direct.asSequence().drop(name + 1).firstOrNull { tokens[it].text == "," } ?: end
        return tokens.subList(value, boundary)
    }

    private fun insideTypeArguments(offset: Int): Boolean =
        source.directTokens(opening + 1, source.closing(opening))
            .takeWhile { tokens[it].start < offset }
            .filter { tokens[it].text == "<" }
            .mapNotNull(::angleEndAfter)
            .any { tokens[it].start >= offset && tokens.getOrNull(it + 1)?.text in setOf("(", "[", "{") }

    private fun angleStartBefore(index: Int): Int? {
        if (tokens.getOrNull(index - 1)?.text != ">") return null
        return matchAngle(index - 1 downTo 0, ">", "<")
    }

    private fun angleEndAfter(index: Int): Int? = matchAngle(index until tokens.size, "<", ">")

    private fun matchAngle(indices: IntProgression, open: String, close: String): Int? {
        var depth = 0
        for (index in indices) {
            when (tokens[index].text) {
                open -> depth++
                close -> if (--depth == 0) return index
                ";", "{", "}" -> return null
            }
        }
        return null
    }
}
