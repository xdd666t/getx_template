package action

/** Best-effort conflict detection for readable imports and their exports. No Dart SDK dependency. */
internal object DartImportNames {
    fun collect(source: String, resolve: (from: String?, uri: String) -> Pair<String, String>?): Set<String> {
        fun visit(text: String, from: String?, imports: Boolean, active: Set<String>): Set<String> {
            val lexical = DartRouteSource(text)
            val names = mutableSetOf<String>()
            if (!imports) {
                Regex("""\b(?:class|mixin|enum|typedef|extension\s+type)\s+([A-Za-z_$][\w$]*)""")
                    .findAll(lexical.code).forEach { names.add(it.groupValues[1]) }
            }
            val directive = if (imports) "import" else "export"
            Regex("""\b$directive\s+[^;]+;""").findAll(text).forEach { match ->
                if (!lexical.code.startsWith(directive, match.range.first)) return@forEach
                val syntax = lexical.code.substring(match.range)
                if (Regex("""\bas\s+""").containsMatchIn(syntax)) return@forEach
                val visible = mutableSetOf<String>()
                // Include all conditional branches; each may be active on a target platform.
                Regex("""(['"])([^'"\r\n]+)\1""").findAll(match.value).forEach uriLoop@{ literal ->
                    val resolved = resolve(from, literal.groupValues[2]) ?: return@uriLoop
                    if (resolved.first !in active) {
                        visible.addAll(visit(resolved.second, resolved.first, false, active + resolved.first))
                    }
                }
                Regex("""\b(show|hide)\s+([\w$,\s]+?)(?=\bshow\b|\bhide\b|;|$)""")
                    .findAll(syntax).forEach { filter ->
                        val selected = Regex("""[A-Za-z_$][\w$]*""").findAll(filter.groupValues[2])
                            .map { it.value }.toSet()
                        if (filter.groupValues[1] == "show") visible.retainAll(selected)
                        else visible.removeAll(selected)
                    }
                names.addAll(visible.filterNot { it.startsWith('_') })
            }
            return names
        }
        return visit(source, null, true, emptySet())
    }
}
