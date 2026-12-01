## 3.6.0-route.2

- Generate `static const` inside named classes and qualify route references with the class name; retain top-level `const` behavior.
- Generate direct page and Binding imports without `as` aliases.
- Reject detectable name conflicts before writing; inspect readable local imports and re-exports.
- Ignore comments and strings during scope detection; reject unsupported constant-marker scopes.
- Preserve menu ActionUpdateThread compatibility and transactional file generation.

# 3.6.0
- Upgrade the Gradle and Kotlin toolchain for JDK 25 builds
- Migrate to IntelliJ Platform Gradle Plugin 2.x and IntelliJ IDEA 2023.3
- Raise minimum supported IDE build to 233 for IntelliJ Platform 2023.3 compatibility
- Fix missing intention description resources for "Wrap with Observer"
- Fix service access during intention snippet initialization on newer IDE versions
- Add logic-in-build option for generated GetX views
- Add Scaffold generation option, enabled by default for new templates
- Optimize wrap intention order for common GetX actions
- Disable unused instrumentation and searchable options tasks to keep plugin verification stable

# 3.5.x
- Compatible with getX5
- Add "Observer" wrap
- Optimize binding content
- Optimize lint

# 3.3.x
- Adjust StatefulWidget template
- Optimize wrap feature
- LintNorm: the default value is changed to true
- Fix some bug

# 3.2.x
- Add template switch function
- Refactor setting layout
- Support flutter_lints
- Separate lintNorm：lint and flutter_lints
- Fix template title is missing
- Add useFolderSuffix function in the setting

# 3.1.x
- Significantly optimize the layout
- Support lint norm
- Optimize the prompt function：“get" ---prefix adjustment---> "getx" 
- Add an article about how to use the plugin

# 3.0.x
- migrate kotlin
- capitalize the first letter of the module name
- add some snippets code
- view and logic separate
- GetBuilder adds automatic dispose Wrap Widget
- Add PageView solution
- Fix bug

# 2.1.x
- Major update!!!
- add wrap snippet：Obx，GetBuilder，GetX
- add fast snippet prompt
- fast snippet come from getx-snippets-intelliJ
- optimized layout
- add prefect lifecycle function
- add binding

# 1.5.x
- add memory function
- support to modify Logic name
- add GetxController auto dispose
- support to modify View,State name
- adjust some message
- fix bug

# 1.3.x
- compatible with multiple versions of ideas
- comment adjustment
- add getx english use article
- improve description
- add plugin logo

# 1.2
- improve description content

# 1.1
- Fix the problem of selecting prefix and reporting errors in import packages

# 1.0
- You can generate a large number of GetX template codes
- Improve development efficiency
- If you have any questions, please give feedback
