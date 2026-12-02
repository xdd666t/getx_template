package action

import helper.DartNameUtils
import java.net.URI

internal object GetXRouteRegistration {
    private const val parameter = ":[A-Za-z_][A-Za-z0-9_]*"
    private val parameterPattern = Regex(parameter)
    private val segment = "(?:[A-Za-z0-9_~-]+|$parameter)"
    private val routePattern = Regex("/$segment(?:/$segment)*")

    fun insert(
        source: String,
        route: String,
        view: GeneratedFile,
        binding: GeneratedFile?,
        readPart: (uri: String) -> String? = { null },
        importPath: (GeneratedFile) -> String,
    ): String {
        validateRoute(route)
        val dart = DartRouteSource(source)
        val imports = dart.marker("imports")
        val constants = dart.marker("constants")
        val pages = dart.marker("pages")

        validateImportLocation(dart, imports.offset)
        val lastDirective = dart.directives.lastOrNull()?.let { dart.tokens[it.end].end } ?: 0
        require(constants.offset >= lastDirective) {
            "Place // getx_template:constants after the Dart directives."
        }
        val owner = dart.constantOwner(constants.offset)
        val routeList = DartGetPageList(dart, pages.offset)
        val library = listOf(dart) + readParts(dart, readPart)
        val routeShape = shape(route)
        require(routeList.registeredNames(DartRouteConstants(library)).none { shape(it) == routeShape }) {
            "Route path or matching pattern already exists in the route list: $route"
        }

        val viewClass = requireNotNull(view.dartClassName)
        val names = library.asSequence().flatMap { it.tokens.asSequence() }
            .filter { it.isIdentifier }.map { it.text }.toMutableSet()
        val constant = uniqueName("getx$viewClass", names)
        val aliasStem = "getx_template_" + DartNameUtils.toSnakeCase(viewClass)
        val pageAlias = uniqueName(aliasStem, names)
        val bindingAlias = binding?.let { uniqueName(aliasStem + "_binding", names) }
        val importLines = buildList {
            add(importStatement(importPath(view), pageAlias))
            if (binding != null && bindingAlias != null) add(importStatement(importPath(binding), bindingAlias))
        }
        val reference = if (owner == null) constant else "$owner.$constant"
        val declaration = if (owner == null) "const" else "static const"
        val pageLines = buildList {
            add(routeList.reference + "(")
            add("  name: $reference,")
            add("  page: () => $pageAlias.$viewClass(),")
            if (binding != null && bindingAlias != null) {
                add("  binding: $bindingAlias." + requireNotNull(binding.dartClassName) + "(),")
            }
            add("),")
        }

        val lineEnding = if (source.contains("\r\n")) "\r\n" else "\n"
        val edits = listOf(
            imports to importLines,
            constants to listOf("$declaration String $constant = '$route';"),
            pages to pageLines,
        ).sortedByDescending { (marker, _) -> marker.offset }
        return edits.fold(source) { text, (marker, lines) ->
            val entry = lines.joinToString(separator = lineEnding, postfix = lineEnding) { marker.indent + it }
            text.replaceRange(marker.offset, marker.offset, entry)
        }
    }

    private fun validateRoute(route: String) {
        require(route == "/" || routePattern.matches(route)) {
            "Enter a route such as /orders or /orders/:orderId."
        }
        val parameters = route.split('/').filter(parameterPattern::matches)
        require(parameters.distinct().size == parameters.size) { "Route parameter names must be unique." }
    }

    private fun validateImportLocation(dart: DartRouteSource, offset: Int) {
        require(dart.directives.none { it.keyword == "part" && it.body.firstOrNull()?.text == "of" }) {
            "Select the main Dart library for the route table."
        }
        val library = dart.directives.firstOrNull { it.keyword == "library" }
        val part = dart.directives.firstOrNull { it.keyword == "part" }
        val lowerBound = library?.let { dart.tokens[it.end].end } ?: 0
        val upperBound = part?.let { dart.tokens[it.start].start } ?: dart.firstDeclarationOffset
        require(offset in lowerBound..upperBound && dart.directives.none {
            offset > dart.tokens[it.start].start && offset < dart.tokens[it.end].end
        }) {
            "Place // getx_template:imports between directives, after library and before part or declarations."
        }
    }

    private fun readParts(dart: DartRouteSource, readPart: (String) -> String?): List<DartRouteSource> =
        dart.directives.asSequence()
            .filter { it.keyword == "part" }
            .mapNotNull { it.body.firstOrNull()?.stringValue }
            .distinct()
            .mapNotNull(readPart)
            .map(::DartRouteSource)
            .toList()

    private fun shape(path: String): String = path.trimEnd('/').split('/').joinToString("/") {
        if (parameterPattern.matches(it)) ":" else it
    }

    private fun uniqueName(base: String, used: MutableSet<String>): String {
        if (used.add(base)) return base
        return generateSequence(2) { it + 1 }.map { "$base$it" }.first(used::add)
    }

    private fun importStatement(path: String, alias: String): String {
        val uri = URI(null, null, path, null).toASCIIString().replace("'", "%27").replace("$", "%24")
        return "import '$uri' as $alias;"
    }
}
