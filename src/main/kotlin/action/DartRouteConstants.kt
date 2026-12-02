package action

internal class DartRouteConstants(sources: List<DartRouteSource>) {
    private data class Constant(val owner: String?, val expression: List<DartRouteToken>)

    private val values = buildMap {
        for (source in sources) {
            collect(source, 0, source.tokens.size, null)
            for ((opening, owner) in source.classBodies) {
                collect(source, opening + 1, source.closing(opening), owner)
            }
        }
    }

    fun resolve(expression: List<DartRouteToken>, owner: String?): String? {
        val visited = mutableSetOf<Constant>()
        var value = expression
        var scope = owner
        while (value.isNotEmpty()) {
            if (value.all { it.isString }) {
                if (value.any { it.stringValue == null }) return null
                return value.joinToString("") { requireNotNull(it.stringValue) }
            }
            val constant = when {
                value.size == 1 && value.single().isIdentifier -> {
                    val name = value.single().text
                    values["$scope.$name"] ?: values[name]
                }
                value.size == 3 && value[1].text == "." && value[0].isIdentifier && value[2].isIdentifier ->
                    values[value.joinToString("") { it.text }]
                value.first().text == "(" && value.last().text == ")" -> {
                    value = value.subList(1, value.lastIndex)
                    continue
                }
                else -> null
            } ?: return null
            if (!visited.add(constant)) return null
            value = constant.expression
            scope = constant.owner
        }
        return null
    }

    private fun MutableMap<String, Constant>.collect(
        source: DartRouteSource,
        first: Int,
        end: Int,
        owner: String?,
    ) {
        val tokens = source.tokens
        val indices = source.directTokens(first, end).toList()
        indices.forEachIndexed { position, index ->
            if (tokens[index].text != "const") return@forEachIndexed
            val identifier = index + if (tokens.getOrNull(index + 1)?.text == "String") 2 else 1
            val name = tokens.getOrNull(identifier)?.takeIf { it.isIdentifier }?.text ?: return@forEachIndexed
            if (tokens.getOrNull(identifier + 1)?.text != "=") return@forEachIndexed

            val boundary = indices.asSequence().drop(position + 1)
                .firstOrNull { tokens[it].text == "," || tokens[it].text == ";" } ?: return@forEachIndexed
            val key = if (owner == null) name else "$owner.$name"
            put(key, Constant(owner, tokens.subList(identifier + 2, boundary)))
        }
    }
}
