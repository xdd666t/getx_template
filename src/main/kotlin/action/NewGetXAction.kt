package action

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.ide.util.PropertiesComponent
import com.intellij.openapi.editor.Document
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.vfs.VirtualFile
import helper.DataService
import helper.DartNameUtils
import helper.GenerationMode
import helper.GenerationOptions
import helper.GetXName
import helper.ModuleNameSuffix
import helper.TemplateInfo
import helper.TemplateKind
import java.net.URI
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Path

class NewGetXAction : AnAction() {
    private val data: DataService
        get() = DataService.instance

    private val templateGenerator = GetXTemplateGenerator()

    private data class RouteEdit(val document: Document, val before: String, val after: String)

    private val routeTableKey = "getx_template.routeTable"

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(event: AnActionEvent) {
        event.presentation.isEnabledAndVisible =
            event.project != null && resolveTargetDirectory(event) != null
    }

    override fun actionPerformed(event: AnActionEvent) {
        val project = event.project ?: return
        val targetDirectory = resolveTargetDirectory(event)
        if (targetDirectory == null) {
            Messages.showErrorDialog(
                project,
                "Please select a project directory before creating a GetX module.",
                "GetX",
            )
            return
        }

        val routeTable = PropertiesComponent.getInstance(project)
            .getValue(routeTableKey, "lib/app/routes/app_pages.dart")
        NewGetXView(routeTable, object : GetXListener {
            override fun onSave(view: NewGetXView): Boolean {
                return save(project, targetDirectory, view)
            }
        })
    }

    private fun save(
        project: Project,
        targetDirectory: VirtualFile,
        view: NewGetXView,
    ): Boolean {
        val moduleName = DartNameUtils.normalizeModuleName(view.nameTextField.text)
        if (moduleName == null) {
            Messages.showErrorDialog(
                project,
                "Module name must start with a letter and contain only letters, numbers, spaces, '_' or '-'.",
                "Invalid Module Name",
            )
            return false
        }

        val options = createOptions(view)
        val generatedFiles = try {
            templateGenerator.generate(moduleName, options)
        } catch (exception: IllegalArgumentException) {
            Messages.showErrorDialog(project, exception.message ?: "Invalid GetX configuration.", "GetX")
            return false
        } catch (exception: IllegalStateException) {
            Messages.showErrorDialog(project, exception.message ?: "Unable to load GetX templates.", "GetX")
            return false
        }

        val routeEdit = try {
            if (options.templateKind == TemplateKind.PAGE && view.registerRouteBox.isSelected) {
                prepareRouteEdit(targetDirectory, moduleName, view, generatedFiles)
            } else {
                null
            }
        } catch (exception: IllegalArgumentException) {
            Messages.showErrorDialog(project, exception.message ?: "Invalid route configuration.", "GetX")
            return false
        } catch (exception: IOException) {
            Messages.showErrorDialog(project, "Unable to inspect route imports: ${exception.message}", "GetX")
            return false
        }

        if (!writeGeneratedFiles(project, targetDirectory, generatedFiles, routeEdit)) {
            return false
        }

        if (routeEdit != null) {
            PropertiesComponent.getInstance(project).setValue(routeTableKey, view.routeTableField.text.trim())
        }
        persistOptions(options)
        return true
    }

    private fun createOptions(view: NewGetXView): GenerationOptions {
        val mode = if (view.modeGroup.selection?.actionCommand == GetXName.ModeEasy) {
            GenerationMode.EASY
        } else {
            GenerationMode.DEFAULT
        }
        val templateKind = when (view.templateGroup.selection?.actionCommand) {
            GetXName.templateComponent -> TemplateKind.COMPONENT
            GetXName.templateCustom -> TemplateKind.CUSTOM
            else -> TemplateKind.PAGE
        }
        val template = templateFor(templateKind)

        val function = data.function.copy(
            useGetX5 = view.getX5Box.isSelected,
            useFolder = view.folderBox.isSelected,
            usePrefix = view.prefixBox.isSelected,
            isPageView = view.pageViewBox.isSelected,
            autoDispose = view.disposeBox.isSelected,
            addLifecycle = view.lifecycleBox.isSelected,
            addBinding = view.bindingBox.isSelected,
            funTabIndex = view.selectedFunctionTabIndex,
            logicInBuild = view.logicInBuildBox.isSelected,
            useScaffold = view.useScaffoldBox.isSelected,
        )
        val module = ModuleNameSuffix(
            logicName = template.logic,
            viewName = template.view,
            viewFileName = template.viewFile,
            stateName = template.state,
        )

        return GenerationOptions(
            mode = mode,
            function = function,
            module = module,
            setting = data.setting.copy(),
            templateKind = templateKind,
        )
    }

    private fun templateFor(kind: TemplateKind): TemplateInfo {
        return when (kind) {
            TemplateKind.PAGE -> data.templatePage
            TemplateKind.COMPONENT -> data.templateComponent
            TemplateKind.CUSTOM -> data.templateCustom
        }
    }

    private fun persistOptions(options: GenerationOptions) {
        data.modeDefault = options.mode == GenerationMode.DEFAULT
        data.modeEasy = options.mode == GenerationMode.EASY
        data.function = options.function.copy()
        data.module = options.module.copy()
        data.templatePage.selected = options.templateKind == TemplateKind.PAGE
        data.templateComponent.selected = options.templateKind == TemplateKind.COMPONENT
        data.templateCustom.selected = options.templateKind == TemplateKind.CUSTOM
    }

    private fun prepareRouteEdit(
        targetDirectory: VirtualFile,
        moduleName: String,
        view: NewGetXView,
        generatedFiles: List<GeneratedFile>,
    ): RouteEdit {
        val packageRoot = generateSequence(targetDirectory) { it.parent }
            .firstOrNull { it.findChild("pubspec.yaml")?.isDirectory == false }
        requireNotNull(packageRoot) { "Select a directory inside a Flutter package." }

        val routeTable = view.routeTableField.text.trim().replace('\\', '/')
        require(routeTable.startsWith("lib/") && routeTable.endsWith(".dart") &&
            routeTable.split('/').none { it.isEmpty() || it == "." || it == ".." }) {
            "Enter a Dart route table path under lib/, relative to pubspec.yaml."
        }
        val file = packageRoot.findFileByRelativePath(routeTable)
        require(file != null && !file.isDirectory && file.isWritable) {
            "Route table does not exist or is read-only: $routeTable"
        }
        val document = FileDocumentManager.getInstance().getDocument(file)
        require(document != null && document.isWritable) { "Cannot edit route table: $routeTable" }

        val (page, binding) = generatedFiles.filter { it.dartClassName != null }
            .let { it.first() to it.getOrNull(1) }
        val route = view.routePathField.text.trim().ifEmpty {
            "/${DartNameUtils.toSnakeCase(moduleName).replace('_', '-')}"
        }
        val before = document.text
        val routeDirectory = Path.of(file.parent.path)
        val targetPath = Path.of(targetDirectory.path)
        val libPath = Path.of(packageRoot.path).resolve("lib")
        require(targetPath.startsWith(libPath)) { "Generate the page inside the same package's lib/ directory." }
        val packageName = packageRoot.findChild("pubspec.yaml")?.let {
            String(it.contentsToByteArray(), StandardCharsets.UTF_8)
        }?.let { Regex("(?m)^name:[ \t]*['\"]?([A-Za-z0-9_]+)").find(it)?.groupValues?.get(1) }
        val importedNames = DartImportNames.collect(before) { from, uri ->
            val path = runCatching { URI(uri).path }.getOrNull()
            val imported = when {
                packageName != null && uri.startsWith("package:$packageName/") ->
                    packageRoot.findFileByRelativePath("lib/" + uri.removePrefix("package:$packageName/"))
                !uri.contains(':') && path != null -> {
                    val parent = if (from == null) file.parent else
                        packageRoot.fileSystem.findFileByPath(from)?.parent
                    parent?.findFileByRelativePath(path)
                }
                else -> null
            }
            if (imported == null || imported.isDirectory) null else {
                val text = FileDocumentManager.getInstance().getDocument(imported)?.text
                    ?: String(imported.contentsToByteArray(), StandardCharsets.UTF_8)
                imported.path to text
            }
        }
        val after = GetXRouteRegistration.insert(before, route, page, binding, importedNames) { generated ->
            routeDirectory.relativize(targetPath.resolve(generated.relativePath))
                .joinToString("/") { it.toString() }
        }
        return RouteEdit(document, before, after)
    }

    private fun writeGeneratedFiles(
        project: Project,
        targetDirectory: VirtualFile,
        generatedFiles: List<GeneratedFile>,
        routeEdit: RouteEdit?,
    ): Boolean {
        val conflicts = generatedFiles
            .mapNotNull { file ->
                findChild(targetDirectory, file.relativePath)?.let { file.relativePath }
            }
            .distinct()

        if (conflicts.isNotEmpty()) {
            Messages.showErrorDialog(
                project,
                "The following files already exist and were not overwritten:\n${conflicts.joinToString("\n")}",
                "GetX Files Already Exist",
            )
            return false
        }

        var failure: Exception? = null
        WriteCommandAction.runWriteCommandAction(project) {
            val created = mutableListOf<VirtualFile>()
            var applyingRoute = false
            try {
                if (routeEdit != null && routeEdit.document.text != routeEdit.before) {
                    throw IOException("The route table changed. Retry after reviewing the updated table.")
                }
                generatedFiles.forEach { file ->
                    writeFile(targetDirectory, file, created)
                }
                if (routeEdit != null) {
                    applyingRoute = true
                    routeEdit.document.setText(routeEdit.after)
                }
            } catch (exception: Exception) {
                if (applyingRoute && routeEdit != null && routeEdit.document.text != routeEdit.before) {
                    runCatching { routeEdit.document.setText(routeEdit.before) }
                        .onFailure { exception.addSuppressed(it) }
                }
                created.asReversed().forEach { file ->
                    runCatching { file.delete(this) }.onFailure { exception.addSuppressed(it) }
                }
                failure = exception
            }
        }

        val writeFailure = failure
        if (writeFailure != null) {
            Messages.showErrorDialog(
                project,
                "Unable to create GetX files: ${writeFailure.message ?: "unknown error"}" +
                    writeFailure.suppressed.joinToString("") { "\nRollback failed: ${it.message}" },
                "GetX",
            )
            return false
        }

        targetDirectory.refresh(false, true)
        return true
    }

    private fun writeFile(
        targetDirectory: VirtualFile,
        generatedFile: GeneratedFile,
        created: MutableList<VirtualFile>,
    ) {
        val parts = generatedFile.relativePath.split('/')
        val fileName = parts.last()
        var directory = targetDirectory

        parts.dropLast(1).forEach { part ->
            val existing = directory.findChild(part)
            directory = when {
                existing == null -> directory.createChildDirectory(this, part).also { created.add(it) }
                existing.isDirectory -> existing
                else -> throw IOException("Path component is not a directory: $part")
            }
        }

        if (directory.findChild(fileName) != null) {
            throw IOException("File was created while generation was in progress: $fileName")
        }

        directory.createChildData(this, fileName).also { created.add(it) }
            .setBinaryContent(generatedFile.content.toByteArray(StandardCharsets.UTF_8))
    }

    private fun findChild(targetDirectory: VirtualFile, relativePath: String): VirtualFile? {
        var current = targetDirectory
        relativePath.split('/').forEach { part ->
            if (!current.isDirectory) {
                return current
            }
            current = current.findChild(part) ?: return null
        }
        return current
    }

    private fun resolveTargetDirectory(event: AnActionEvent): VirtualFile? {
        val selectedFile = event.getData(CommonDataKeys.VIRTUAL_FILE) ?: return null
        return if (selectedFile.isDirectory) selectedFile else selectedFile.parent
    }
}
