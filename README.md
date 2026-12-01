[![plugin](https://img.shields.io/badge/jetbrain-plugin-red)](https://plugins.jetbrains.com/plugin/15919-getx) [![stars](https://img.shields.io/github/stars/xdd666t/getx_template?logo=github)](https://github.com/CNAD666/getx_template) [![issues](https://img.shields.io/github/issues/xdd666t/getx_template?logo=github)](https://github.com/xdd666t/getx_template/issues) [![commit](https://img.shields.io/github/last-commit/xdd666t/getx_template?logo=github)](https://github.com/xdd666t/getx_template/commits) [![release](https://img.shields.io/github/v/release/xdd666t/getx_template)](https://github.com/xdd666t/getx_template/releases)

Language: English | [中文（详细讲解）](https://juejin.cn/post/7005003323753365517)
# Statement

- Part of fast code snippet prompt  come from [getx-snippets-intelliJ](https://github.com/cjamcu/getx-snippets-intelliJ/blob/master/src/main/resources/liveTemplates/getx.xml)

# Description

- install

![install](https://cdn.jsdelivr.net/gh/xdd666t/MyData@master/pic/flutter/blog/20220206120123.png)

- Plugin effect

  - Take a look at the effect diagram used by the plugin. The style refers to the fish_redux plugin style.
  - There are some optional functions, so make it into a multi-button style, you can operate according to your own needs

![useFolder](https://cdn.jsdelivr.net/gh/xdd666t/MyData@master/pic/flutter/blog/20210907092614.gif)

- Support to modify suffix

![image-20210926111944785](https://cdn.jsdelivr.net/gh/CNAD666/MyData@master/pic/flutter/blog/20210926112248.png)

- Alt + Enter ： GetBuilder、GetBuilder（Auto Dispose）、Obx、GetX

![GetBuilder](https://cdn.jsdelivr.net/gh/xdd666t/MyData@master/pic/flutter/blog/20210907092748.gif)

![image-20210802160603092](https://cdn.jsdelivr.net/gh/CNAD666/MyData@master/pic/flutter/blog/20210802162033.png)

![image-20210802160631405](https://cdn.jsdelivr.net/gh/CNAD666/MyData@master/pic/flutter/blog/20210802162043.png)

- Enter the **getx**  prefix

![getxroutepagemap](https://cdn.jsdelivr.net/gh/xdd666t/MyData@master/pic/flutter/blog/20210907092900.gif)

![image-20210922111700625](https://cdn.jsdelivr.net/gh/CNAD666/MyData@master/pic/flutter/blog/20210922111709.png)

# Features

- Model: Generate the GetX model
  - Default: Default mode, three files are generated: state, logic, view
  - Easy: Simple mode, two files are generated: logic, view

- Function: Function selection
  - useFolder: Use a file, a folder will be generated after selection, and the big hump name will be automatically converted to: lowercase + underscore

- usePrefix: Use the prefix, add the prefix before the generated file, the prefix is: Big Camel Name is automatically converted to: lowercase + underscore

- autoDispose: If you find that a page cannot automatically recycle GetxController, you can turn on this function, refer to How to automatically recycle GetXController; under normal circumstances, there is no need to turn on this function

- addLifecycle: Automatically add the life cycle callback method in GetXController, and enable it on demand

- addBinding: automatically add binding files
  - If you know what binding is, it is recommended to enable this function
  - If you don't understand the concept and function of binding, it is not recommended to turn it on; not using binding will not affect development

- Module Name: The name of the module, please use the big camel case as much as possible; capitalize the first letter

## 自动注册 GetX 命名路由

先在项目实际使用的路由表文件中添加三个标记。以下示例使用
`lib/app/routes/app_pages.dart`，已有项目可保留自己的类名和现有路由。

```dart
import 'package:get/get.dart';
// getx_template:imports

// getx_template:constants

class AppPages {
  static final routes = <GetPage>[
    // getx_template:pages
  ];
}
```

`imports` 放在主 Dart 文件的 import 区域，位于所有 `part` 指令之前。
`constants` 放在顶层声明区域（位于所有 `part` 指令之后），或直接放在命名类内部。
顶层生成 `const String`，类内生成 `static const String`，`GetPage.name` 自动使用类名限定引用。
方法体、闭包、列表或 Map 初始化器内的常量标记会在写入前报错。
`pages` 放在列表内，已有列表项需要以逗号结尾。若应用入口还未接入这份列表，
将其传给 `GetMaterialApp(getPages: AppPages.routes)`。

1. 在 Flutter 包的 `lib/` 下右键创建 GetX 模块，选择 **Page**。
2. 勾选 **Register named route**。**Route table** 填写相对于包内
   `pubspec.yaml` 的路径，插件会记住上次成功写入的路由表。
3. **Route path** 可填 `/orders/:orderId`，留空则从模块名生成，例如
   `OrderDetail` 生成 `/order-detail`。需要让路由创建控制器时勾选
   **Add Binding**，并按项目版本设置 **Use GetX5**。
4. 点击 **OK**。插件会创建模块文件，并在三个标记前插入 import、路由常量和
   `GetPage`。例如，默认 Page 后缀下会生成 `getxOrderDetailPage`。
   动态路径跳转示例为 `Get.toNamed('/orders/A123')`，页面可以用
   `Get.parameters['orderId']` 读取参数。

### 3.6.0-route.2：类内常量与无别名导入

例如把常量标记放入 `Routes` 类：

```dart
import 'package:get/get.dart';
// getx_template:imports

class Routes {
  // getx_template:constants
}

class AppPages {
  static final routes = <GetPage>[
    // getx_template:pages
  ];
}
```

创建 `OrderDetail` Page 后，插件保留原有命名规则，生成：

```dart
// imports 区域生成普通 import，不使用 as 别名。
// Routes 类内：
static const String getxOrderDetailPage = '/orders/:orderId';
// AppPages.routes 列表内：
GetPage(
  name: Routes.getxOrderDetailPage,
  page: () => OrderDetailPage(),
  binding: OrderDetailBinding(), // 仅在勾选 Add Binding 时生成
),
```

同名检查会在创建任何文件之前执行：检查路由表中的标识符、页面与 Binding
之间的名称冲突，以及可读取的相对路径和当前包 `package:` 导入里的类型声明。
递归检查 `export`，遵循 `show` / `hide`，跳过带 `as` 的已有导入，并检查条件导入的各分支。
这不是完整 Dart 语义分析：外部包、`part` 文件和导出的顶层函数/变量不在类型检查范围内；
应继续运行 Flutter/Dart analyzer。原文件已有别名不改写，新生成的导入不使用别名。

当前支持在指定列表中追加注册。使用独立的路由常量文件或 `part` 的项目，
可以保留原有常量，新增常量写在配置的主路由表文件中。重复检查只覆盖该文件
中的路径字面量、同结构动态路径和生成的标识符；类型名称检查范围见上文。跨文件常量、运行时拼接路径
和跨层级路由冲突仍需由项目检查。

构建本地安装包可运行 `./gradlew buildPlugin`，然后在 Android Studio 或
IntelliJ IDEA 的 Plugins 页面通过 **Install Plugin from Disk** 安装
`build/distributions/` 下的 ZIP。修改版沿用原插件 ID，作为原插件的替换版本安装。

# Development

- Build JDK: JDK 25
- Gradle: use the checked-in Gradle Wrapper (9.5.0)
- The plugin targets IntelliJ IDEA 2023.3 and produces Java 17-compatible bytecode.

Run the verification suite with:

    ./gradlew test buildPlugin verifyPlugin
