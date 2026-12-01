package action

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class GetXRouteRegistrationTest {
    private val table = """
        import 'package:get/get.dart';
        // getx_template:imports

        const home = '/home';
        // getx_template:constants

        final routes = <GetPage>[
          GetPage(name: home, page: () => HomePage()),
          // getx_template:pages
        ];
    """.trimIndent()
    private val view = GeneratedFile("order detail/order_view.dart", "", "OrderDetailView")
    private val binding = GeneratedFile("order detail/binding.dart", "", "OrderDetailBinding")

    @Test
    fun insertsRelativeImportsPathConstantAndBinding() {
        val rendered = GetXRouteRegistration.insert(table, "/orders/:orderId", view, binding) {
            "../modules/${it.relativePath}"
        }
        assertContains(rendered, "import '../modules/order%20detail/order_view.dart';")
        assertContains(rendered, "const String getxOrderDetailView = '/orders/:orderId';")
        assertContains(rendered, "    page: () => OrderDetailView(),")
        assertContains(rendered, "    binding: OrderDetailBinding(),")
        assertContains(rendered, "  GetPage(name: home, page: () => HomePage()),")
        assertContains(rendered, "  // getx_template:pages")
    }

    @Test
    fun handlesNoBindingAndCrLf() {
        val rendered = GetXRouteRegistration.insert(table.replace("\n", "\r\n"), "/orders", view, null) {
            it.relativePath
        }
        assertFalse(rendered.contains("binding:"))
        assertEquals(0, Regex("(?<!\\r)\\n").findAll(rendered).count())
    }

    @Test
    fun rejectsConflictingPathsAndMissingMarkers() {
        assertFailsWith<IllegalArgumentException> {
            GetXRouteRegistration.insert(table, "/home", view, null) { it.relativePath }
        }
        assertFailsWith<IllegalArgumentException> {
            val existing = table.replace("/home", "/orders/:id")
            GetXRouteRegistration.insert(existing, "/orders/:orderId", view, null) { it.relativePath }
        }
        assertFailsWith<IllegalArgumentException> {
            GetXRouteRegistration.insert(
                table.replace("// getx_template:pages", ""), "/orders", view, null,
            ) { it.relativePath }
        }
    }

    @Test
    fun retainsMarkersForSubsequentPagesAndRejectsRepeatedConstants() {
        val orders = GetXRouteRegistration.insert(table, "/orders", view, null) { it.relativePath }
        val second = GeneratedFile("history.dart", "", "HistoryPage")
        val rendered = GetXRouteRegistration.insert(orders, "/history", second, null) { it.relativePath }
        assertContains(rendered, "const String getxHistoryPage = '/history';")
        assertContains(rendered, "const String getxOrderDetailView = '/orders';")
        assertFailsWith<IllegalArgumentException> {
            GetXRouteRegistration.insert(orders, "/another", view, null) { it.relativePath }
        }
    }
    @Test
    fun classConstantsUseStaticAndQualifiedReference() {
        val nested = table.replace("const home = '/home';\n// getx_template:constants",
            "abstract class Routes {\n  static const home = '/home';\n  // getx_template:constants\n}")
        val result = GetXRouteRegistration.insert(nested, "/orders", view, binding) { it.relativePath }
        assertContains(result, "  static const String getxOrderDetailView = '/orders';")
        assertContains(result, "name: Routes.getxOrderDetailView,")
        assertFalse(Regex("import[^;]+ as ").containsMatchIn(result))
    }

    @Test
    fun ignoresCommentsStringsAndNestedInterpolationWhenFindingScope() {
        val noise = "/* outer { /* inner } */ } */\n" +
            "const example = r\"{ class Fake { }\";\n" +
            "final message = \"\${foo({'key': '} which is a string'})}\";\n"
        val result = GetXRouteRegistration.insert(noise + table, "/orders", view, null) { it.relativePath }
        assertContains(result, "name: getxOrderDetailView,")
        assertFalse(result.contains("static const String getxOrderDetailView"))
    }

    @Test
    fun rejectsMethodInitializerAndDuplicateOrFakeMarkers() {
        val marker = "// getx_template:constants"
        for (replacement in listOf(
            "void f() {\n$marker\n}",
            "final values = [\n$marker\n];",
            "class Routes { void f() {\n$marker\n} }",
            "$marker\n$marker",
            "/*\n$marker\n*/",
            "const sample = \"\"\"\n$marker\n\"\"\";",
        )) {
            assertFailsWith<IllegalArgumentException>(replacement) {
                GetXRouteRegistration.insert(table.replace(marker, replacement), "/orders", view, null) { it.relativePath }
            }
        }
    }

    @Test
    fun rejectsLocalImportedAndBindingNameConflictsBeforeReturningEdits() {
        assertFailsWith<IllegalArgumentException> {
            GetXRouteRegistration.insert("class OrderDetailView {}\n$table", "/orders", view, null) { it.relativePath }
        }
        assertFailsWith<IllegalArgumentException> {
            GetXRouteRegistration.insert(table, "/orders", view, binding, setOf("OrderDetailBinding")) { it.relativePath }
        }
        assertFailsWith<IllegalArgumentException> {
            GetXRouteRegistration.insert(table, "/orders", view, binding.copy(dartClassName = view.dartClassName)) { it.relativePath }
        }
    }

    @Test
    fun classScopeSupportsGenericsAndRepeatedRegistration() {
        val nested = table.replace("// getx_template:constants",
            "final class Routes<T> {\n  // getx_template:constants\n}")
        val first = GetXRouteRegistration.insert(nested, "/orders", view, null) { it.relativePath }
        val result = GetXRouteRegistration.insert(first, "/history", GeneratedFile("history.dart", "", "HistoryPage"), null) { it.relativePath }
        assertContains(result, "static const String getxHistoryPage = '/history';")
        assertContains(result, "name: Routes.getxHistoryPage,")
    }

    @Test
    fun annotatedClassAndBracesInStringsDoNotConfuseScope() {
        val nested = table.replace("// getx_template:constants",
            "@immutable\nclass Routes {\n  static const message = '}';\n  // getx_template:constants\n}")
        val result = GetXRouteRegistration.insert(nested, "/orders", view, null) { it.relativePath }
        assertContains(result, "name: Routes.getxOrderDetailView,")
    }

    @Test
    fun fakeMarkersInsideMultilineStringsAreNotInsertionPoints() {
        val fake = "const example = r\"\"\"\n// getx_template:constants\n\"\"\";\n"
        val result = GetXRouteRegistration.insert(fake + table, "/orders", view, null) { it.relativePath }
        assertContains(result, fake)
        assertEquals(1, Regex("const String getxOrderDetailView").findAll(result).count())
    }

}
