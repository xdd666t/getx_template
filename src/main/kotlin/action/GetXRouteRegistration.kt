package action

import java.net.URI

internal object GetXRouteRegistration {
    private val routePattern = Regex("/(?:[A-Za-z0-9_~-]+|:[A-Za-z_][A-Za-z0-9_]*)(?:/(?:[A-Za-z0-9_~-]+|:[A-Za-z_][A-Za-z0-9_]*))*")

    fun insert(
        source: String,
        route: String,
        view: GeneratedFile,
        binding: GeneratedFile?,
        importedNames: Set<String> = emptySet(),
        importPath: (GeneratedFile) -> String,
    ): String {
        require(route == "/" || routePattern.matches(route)) {
            "Enter a route such as /orders or /orders/:orderId."
        }
        val parameters = route.split('/').filter { it.startsWith(':') }
        require(parameters.distinct().size == parameters.size) { "Route parameter names must be unique." }

        val lexical = DartRouteSource(source)
        val markers = listOf("imports", "constants", "pages").associateWith { name ->
            Regex("(?m)^([ \t]*)// getx_template:$name[ \t]*(?=\r?$)")
                .findAll(source).filter { it.range.first + it.groupValues[1].length in lexical.lineComments }
                .toList().singleOrNull()
                ?: throw IllegalArgumentException("Add exactly one // getx_template:$name marker on its own line.")
        }
        require(markers.values.map { it.range.first }.zipWithNext().all { (a, b) -> a < b }) {
            "Route markers must be ordered: imports, constants, pages."
        }
        require(lexical.constantOwner(markers.getValue("imports").range.first) == null) {
            "Place // getx_template:imports at file top level."
        }
        val owner = lexical.constantOwner(markers.getValue("constants").range.first)

        fun shape(path: String) = path.split('/').joinToString("/") {
            if (it.startsWith(':')) ":" else it
        }
        require(lexical.literals.none { shape(it) == shape(route) }) {
            "Route path or matching pattern already exists in the route table: $route"
        }

        val viewClass = requireNotNull(view.dartClassName)
        val constant = "getx" + viewClass
        require(!Regex("(?<![\\w$])${Regex.escape(constant)}(?![\\w$])").containsMatchIn(lexical.code)) {
            "Route constant already exists: $constant"
        }

        val files = listOfNotNull(view, binding)
        val classNames = files.map { requireNotNull(it.dartClassName) }
        require(classNames.distinct().size == classNames.size) {
            "Page and Binding classes must have different names."
        }
        for (name in classNames) {
            require(name !in importedNames) {
                "An imported library already exposes class $name. Rename the generated class before registering it."
            }
            require(!Regex("(?<![\\w$])${Regex.escape(name)}(?![\\w$])").containsMatchIn(lexical.code)) {
                "Class name already appears in route table: $name. Rename the generated class before registering it."
            }
        }
        val imports = files.map { file ->
            val uri = URI(null, null, importPath(file), null).toASCIIString()
                .replace("'", "%27").replace("$", "%24")
            "import '$uri';"
        }.distinct()
        val reference = if (owner == null) constant else "$owner.$constant"
        val declaration = if (owner == null) "const" else "static const"

        val pages = buildList {
            add("GetPage(")
            add("  name: $reference,")
            add("  page: () => $viewClass(),")
            if (binding != null) add("  binding: ${requireNotNull(binding.dartClassName)}(),")
            add("),")
        }

        var result = source
        val lineEnding = if (source.contains("\r\n")) "\r\n" else "\n"
        // Apply from the end so the validated offsets remain stable.
        for ((name, lines) in listOf(
            "imports" to imports,
            "constants" to listOf("$declaration String $constant = '$route';"),
            "pages" to pages,
        ).asReversed()) {
            val match = markers.getValue(name)
            val indent = match.groupValues[1]
            val entry = lines.joinToString(separator = lineEnding, postfix = lineEnding) { indent + it }
            result = result.replaceRange(match.range.first, match.range.first, entry)
        }
        return result
    }
}
