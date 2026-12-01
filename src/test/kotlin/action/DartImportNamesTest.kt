package action

import kotlin.test.Test
import kotlin.test.assertEquals

class DartImportNamesTest {
    private val libraries = mapOf(
        "pages.dart" to "export 'order.dart'; export 'cycle.dart'; class HomePage {}",
        "order.dart" to "class OrderDetailView {} class OrderDetailBinding {} class _Private {}",
        "cycle.dart" to "export 'pages.dart';",
    )

    private fun names(source: String) = DartImportNames.collect(source) { _, uri ->
        libraries[uri]?.let { uri to it }
    }

    @Test
    fun resolvesExportsAndStopsCycles() {
        assertEquals(setOf("OrderDetailView", "OrderDetailBinding", "HomePage"), names("import 'pages.dart';"))
    }

    @Test
    fun respectsShowHideAliasesAndComments() {
        assertEquals(setOf("OrderDetailView"), names("import 'pages.dart' show OrderDetailView, HomePage hide HomePage;"))
        assertEquals(emptySet(), names("import 'pages.dart' as pages; // import 'order.dart';"))
        assertEquals(emptySet(), names("/* import 'pages.dart'; */"))
    }

    @Test
    fun conditionalImportsCheckEveryBranchAndUnknownImportsRemainUsable() {
        assertEquals(setOf("OrderDetailView", "OrderDetailBinding"),
            names("import 'unknown.dart' if (dart.library.io) 'order.dart';"))
    }
}
