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
          GetPage(name: home, page: () => throw UnimplementedError()),
          // getx_template:pages
        ];
    """.trimIndent()
    private val view = GeneratedFile("order detail/order_view.dart", "", "OrderDetailView")
    private val binding = GeneratedFile("order detail/binding.dart", "", "OrderDetailBinding")

    private fun insert(
        source: String = table,
        route: String = "/orders",
        selectedBinding: GeneratedFile? = null,
        readPart: (String) -> String? = { null },
    ): String = GetXRouteRegistration.insert(source, route, view, selectedBinding, readPart) {
        "../modules/" + it.relativePath
    }

    @Test
    fun insertsRelativeImportsPathConstantAndBinding() {
        val result = insert(route = "/orders/:orderId", selectedBinding = binding)
        assertContains(result, "import '../modules/order%20detail/order_view.dart' as getx_template_order_detail_view;")
        assertContains(result, "const String getxOrderDetailView = '/orders/:orderId';")
        assertContains(result, "page: () => getx_template_order_detail_view.OrderDetailView(),")
        assertContains(result, "binding: getx_template_order_detail_view_binding.OrderDetailBinding(),")
        assertContains(result, "GetPage(name: home, page: () => throw UnimplementedError()),")
        assertContains(result, "// getx_template:pages")
    }

    @Test
    fun emitsTheSameGetPagePrefixAsTheTypedList() {
        val source = table
            .replace(
                "import 'package:get/get.dart';",
                "import 'package:get/get.dart' hide GetPage;\n" +
                    "import 'package:get/get.dart' as getx show GetPage;",
            )
            .replace("<GetPage>", "<getx.GetPage<dynamic>>")
            .replace("GetPage(name:", "getx.GetPage(name:")
        assertContains(insert(source), "  getx.GetPage(\n")

        val eagerType = source.replace("final routes = <getx.GetPage<dynamic>>[", "final List<getx.GetPage> routes = [")
        assertContains(insert(eagerType), "  getx.GetPage(\n")
        val inferred = source.replace("<getx.GetPage<dynamic>>[", "[")
        assertContains(insert(inferred), "  getx.GetPage(\n")
    }

    @Test
    fun handlesNoBindingAndCrLf() {
        val result = insert(table.replace("\n", "\r\n"))
        assertFalse(result.contains("binding:"))
        assertEquals(0, Regex("(?<!\\r)\\n").findAll(result).count())
    }

    @Test
    fun rejectsInvalidOrMissingPagesMarkerBeforeReturningAnEdit() {
        val marker = "// getx_template:pages"
        val misplaced = table.replace("  $marker", "") + "\n$marker"
        val noComma = table.replace("UnimplementedError()),", "UnimplementedError())")
        val wrongList = table.replace(
            "final routes = <GetPage>[\n  GetPage(name: home, page: () => throw UnimplementedError()),",
            "final routes = <String>[",
        )
        val constList = wrongList.replace("<String>", "const <GetPage>")
        val nestedList = table.replace(
            "  GetPage(name: home, page: () => throw UnimplementedError()),\n  $marker",
            "  GetPage(name: home, page: () => throw UnimplementedError(), children: <GetPage>[\n    $marker\n  ]),",
        )
        for (source in listOf(misplaced, noComma, wrongList, constList, nestedList, table.replace(marker, ""))) {
            assertFailsWith<IllegalArgumentException>(source) { insert(source) }
        }
        val typeArguments = table.replace(
            "  $marker",
            "  ...buildRoutes<String,\n  $marker\n  int>(),",
        )
        assertFailsWith<IllegalArgumentException> { insert(typeArguments) }
    }

    @Test
    fun rejectsImportsMarkerAfterDeclarationsBeforeLibraryOrAfterPart() {
        val marker = "// getx_template:imports"
        val late = table.replace("$marker\n\nconst home", "\nconst home")
            .replace("const home = '/home';", "const home = '/home';\n$marker")
        val beforeLibrary = "$marker\nlibrary app;\n" + table.replace(marker, "")
        val afterPart = table.replace(marker, "part 'app_routes.dart';\n$marker")
        for (source in listOf(late, beforeLibrary, afterPart)) {
            assertFailsWith<IllegalArgumentException>(source) { insert(source) }
        }
    }

    @Test
    fun usesClassConstantsAfterTheListAndSupportsAnnotatedGenericClasses() {
        val source = table.replace("// getx_template:constants", "") + """

            @Deprecated('test')
            final class Routes<T> {
              static const message = '}';
              // getx_template:constants
            }
        """.trimIndent().let { "\n\n$it" }
        val result = insert(source)
        assertContains(result, "  static const String getxOrderDetailView = '/orders';")
        assertContains(result, "name: Routes.getxOrderDetailView,")
    }

    @Test
    fun rejectsMarkersInExpressionsAndIgnoresMarkersInCommentsAndStrings() {
        val marker = "// getx_template:constants"
        for (replacement in listOf(
            "void f() {\n$marker\n}",
            "final values = [\n$marker\n];",
            "const value =\n$marker\n'/value';",
            "const value = {'path': '/value'}\n$marker\n;",
            "$marker\n$marker",
            "/*\n$marker\n*/",
            "const sample = \"\"\"\n$marker\n\"\"\";",
        )) {
            assertFailsWith<IllegalArgumentException>(replacement) { insert(table.replace(marker, replacement)) }
        }
        val fake = "const example = r\"\"\"\n$marker\n\"\"\";\n"
        val source = table.replace("const home", fake + "const home")
        assertContains(insert(source), fake)
    }

    @Test
    fun ignoresUnregisteredPathsEvenWhenUsedForNavigation() {
        val source = table.replace("const home", "String redirectAfterLogin() => '/orders';\nconst home")
        assertContains(insert(source), "const String getxOrderDetailView = '/orders';")
    }

    @Test
    fun rejectsActualDuplicatesIncludingEscapesAndDynamicPaths() {
        assertFailsWith<IllegalArgumentException> { insert(route = "/home") }
        assertFailsWith<IllegalArgumentException> {
            insert(table.replace("'/home'", "'/orders/:id/'"), "/orders/:orderId")
        }
        assertFailsWith<IllegalArgumentException> {
            insert(table.replace("name: home", "name: '/order\\u0073'"))
        }
        assertFailsWith<IllegalArgumentException> {
            insert(table.replace("name: home", "name: ('/ord' r'ers')"))
        }
    }

    @Test
    fun resolvesStaticConstantsInPartsAndConstantAliases() {
        val source = table
            .replace("// getx_template:imports", "// getx_template:imports\npart 'app_routes.dart';")
            .replace("GetPage(name: home", "GetPage(name: Routes.home")
        val dartPart = """
            part of 'app_pages.dart';
            class Routes {
              static const home = _Paths.home;
            }
            class _Paths {
              static const String home = '/home';
            }
        """.trimIndent()
        val readPart: (String) -> String? = { if (it == "app_routes.dart") dartPart else null }
        assertFailsWith<IllegalArgumentException> { insert(source, "/home", readPart = readPart) }
        assertContains(insert(source, readPart = readPart), "name: getxOrderDetailView,")
    }

    @Test
    fun retainsMarkersAndAvoidsExistingDartNames() {
        val generated = insert()
        val second = GeneratedFile("history.dart", "", "HistoryPage")
        val result = GetXRouteRegistration.insert(generated, "/history", second, null) { it.relativePath }
        assertContains(result, "const String getxHistoryPage = '/history';")
        assertContains(result, "const String getxOrderDetailView = '/orders';")
        assertFailsWith<IllegalArgumentException> { insert(generated) }

        val occupied = table.replace(
            "const home",
            "class OrderDetailView {}\nconst getxOrderDetailView = 0;\n" +
                "const getx_template_order_detail_view = 0;\nconst home",
        )
        val collision = insert(occupied)
        assertContains(collision, "const String getxOrderDetailView2 = '/orders';")
        assertContains(collision, "page: () => getx_template_order_detail_view2.OrderDetailView(),")
    }
}
