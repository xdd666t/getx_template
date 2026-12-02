package action

import com.intellij.ui.JBColor
import com.intellij.ui.components.JBTabbedPane
import helper.DataService
import helper.GetXName
import java.awt.Container
import java.awt.FlowLayout
import java.awt.GridLayout
import java.awt.event.ActionListener
import java.awt.event.KeyEvent
import java.awt.event.KeyListener
import javax.swing.*


open class NewGetXView(routeTable: String, private val getXListener: GetXListener) {
    private val data = DataService.instance

    /**
     * Overall popup entity
     */
    private var jDialog: JDialog = JDialog(
        null as java.awt.Frame?,
        "GetX Template Code Produce",
        true,
    )
    lateinit var nameTextField: JTextField
    lateinit var modeGroup: ButtonGroup
    val registerRouteBox = JCheckBox("Register named route")
    val routePathField = JTextField(26)
    val routeTableField = JTextField(routeTable, 26)

    /**
     * select Function：main Function
     */
    lateinit var getX5Box: JCheckBox
    lateinit var folderBox: JCheckBox
    lateinit var prefixBox: JCheckBox
    lateinit var pageViewBox: JCheckBox

    /**
     * select Function：minor Function
     */
    lateinit var disposeBox: JCheckBox
    lateinit var lifecycleBox: JCheckBox
    lateinit var bindingBox: JCheckBox
    lateinit var logicInBuildBox: JCheckBox
    lateinit var useScaffoldBox: JCheckBox

    /**
     * select Template：Template Function
     */
    lateinit var templateGroup: ButtonGroup

    private var functionTabIndex = 0
    val selectedFunctionTabIndex: Int
        get() = functionTabIndex


    private val keyListener: KeyListener = object : KeyListener {
        override fun keyTyped(e: KeyEvent) {}

        override fun keyPressed(e: KeyEvent) {
            if (e.keyCode == KeyEvent.VK_ENTER) confirm()
            if (e.keyCode == KeyEvent.VK_ESCAPE) dispose()
        }

        override fun keyReleased(e: KeyEvent) {}
    }

    private val actionChangeListener = ActionListener {
        when (it.actionCommand) {
            "Cancel" -> dispose()
            "OK" -> confirm()
        }
    }

    init {
        //Set function button
        val container = jDialog.contentPane
        container.layout = BoxLayout(container, BoxLayout.Y_AXIS)

        //Set the main module style: mode, function
        //deal default value
        setMode(container)

        //deal main function, minor function, template function
        val main = getMainFunction()
        val minor = getMinorFunction()
        val template = getTemplateFunction()
        setFunctionTab(main = main, minor = minor, template = template, container = container)

        //Generate module name and ok cancel button
        setModuleAndConfirm(container)

        //Choose a pop-up style
        setJDialog()
    }

    /**
     * Main module
     */
    private fun setMode(container: Container) {
        //Two rows and two columns
        val template = JPanel()
        template.layout = GridLayout(1, 2)
        //Set the main module style：mode, function
        template.border = BorderFactory.createTitledBorder("Select Mode")

        //default model
        val defaultBtn = JRadioButton(GetXName.ModeDefault, !data.modeEasy || data.modeDefault)
        defaultBtn.actionCommand = GetXName.ModeDefault
        defaultBtn.addActionListener(actionChangeListener)
        defaultBtn.border = BorderFactory.createEmptyBorder(5, 10, 10, 100)
        template.add(defaultBtn)

        //easy model
        val easyBtn = JRadioButton(GetXName.ModeEasy, data.modeEasy && !data.modeDefault)
        easyBtn.actionCommand = GetXName.ModeEasy
        easyBtn.addActionListener(actionChangeListener)
        easyBtn.border = BorderFactory.createEmptyBorder(5, 10, 10, 100)
        template.add(easyBtn)

        modeGroup = ButtonGroup()
        modeGroup.add(defaultBtn)
        modeGroup.add(easyBtn)

        container.add(template)
        setSpacing(container)
    }

    /**
     * Generate file
     */
    private fun getMainFunction(): JPanel {
        //Main Function
        val main = JPanel()
        main.layout = GridLayout(2, 2)

        //use getX5
        getX5Box = JCheckBox(GetXName.mainUseGetX5, data.function.useGetX5)
        getX5Box.addActionListener(actionChangeListener)
        setMargin(getX5Box)
        main.add(getX5Box)

        //use folder
        folderBox = JCheckBox(GetXName.mainUseFolder, data.function.useFolder)
        folderBox.addActionListener(actionChangeListener)
        setMargin(folderBox)
        main.add(folderBox)

        //use prefix
        prefixBox = JCheckBox(GetXName.mainUsePrefix, data.function.usePrefix)
        prefixBox.addActionListener(actionChangeListener)
        setMargin(prefixBox)
        main.add(prefixBox)

        //pageView
        pageViewBox = JCheckBox(GetXName.mainIsPageView, data.function.isPageView)
        pageViewBox.addActionListener(actionChangeListener)
        setBottomMargin(pageViewBox)
        main.add(pageViewBox)

        return main
    }


    private fun getMinorFunction(): JPanel {
        //Minor Function
        val minor = JPanel()
        minor.layout = GridLayout(3, 2)

        //add binding
        bindingBox = JCheckBox(GetXName.mainAddBinding, data.function.addBinding)
        bindingBox.addActionListener(actionChangeListener)
        setBottomMargin(bindingBox)
        minor.add(bindingBox)

        //add lifecycle
        lifecycleBox = JCheckBox(GetXName.minorAddLifecycle, data.function.addLifecycle)
        lifecycleBox.addActionListener(actionChangeListener)
        setMargin(lifecycleBox)
        minor.add(lifecycleBox)

        //auto dispose
        disposeBox = JCheckBox(
            GetXName.minorAutoDispose,
            data.function.autoDispose && !data.function.isPageView,
        )
        disposeBox.addActionListener(actionChangeListener)
        setBottomMargin(disposeBox)
        minor.add(disposeBox)

        //logic in build
        logicInBuildBox = JCheckBox(GetXName.minorLogicInBuild, data.function.logicInBuild)
        logicInBuildBox.addActionListener(actionChangeListener)
        setMargin(logicInBuildBox)
        minor.add(logicInBuildBox)

        //use scaffold
        useScaffoldBox = JCheckBox(GetXName.minorUseScaffold, data.function.useScaffold)
        useScaffoldBox.addActionListener(actionChangeListener)
        setBottomMargin(useScaffoldBox)
        minor.add(useScaffoldBox)

        return minor
    }

    private fun getTemplateFunction(): JPanel {
        //Minor Function
        val template = JPanel()
        template.layout = GridLayout(2, 2)

        //add page
        val pageBtn = JRadioButton(
            GetXName.templatePage,
            !data.templateComponent.selected && !data.templateCustom.selected,
        )
        pageBtn.actionCommand = GetXName.templatePage
        pageBtn.addActionListener(actionChangeListener)
        setPadding(pageBtn)
        template.add(pageBtn)

        //add component
        val componentBtn = JRadioButton(
            GetXName.templateComponent,
            data.templateComponent.selected,
        )
        componentBtn.actionCommand = GetXName.templateComponent
        componentBtn.addActionListener(actionChangeListener)
        setPadding(componentBtn)
        template.add(componentBtn)

        //add custom
        val customBtn = JRadioButton(
            GetXName.templateCustom,
            data.templateCustom.selected && !data.templateComponent.selected,
        )
        customBtn.actionCommand = GetXName.templateCustom
        customBtn.addActionListener(actionChangeListener)
        setBottomPadding(customBtn)
        template.add(customBtn)

        templateGroup = ButtonGroup()
        templateGroup.add(pageBtn)
        templateGroup.add(componentBtn)
        templateGroup.add(customBtn)

        //empty placeholder
        template.add(JPanel())

        return template
    }

    private fun setFunctionTab(main: JPanel, minor: JPanel, template: JPanel, container: Container) {
        val function = JPanel()
        function.border = BorderFactory.createTitledBorder("Select Function")

        //add tab
        val tab = JBTabbedPane()
        tab.addTab("Main", main)
        tab.addTab("Minor", minor)
        tab.addTab("Template", template)
        functionTabIndex = data.function.funTabIndex.coerceIn(0, tab.tabCount - 1)
        tab.addChangeListener {
            functionTabIndex = tab.selectedIndex
        }
        tab.selectedIndex = functionTabIndex

        function.add(tab)
        container.add(function)
        setSpacing(container)

        /// deal listener
        pageViewBox.addActionListener {
            if (disposeBox.isSelected && pageViewBox.isSelected) {
                disposeBox.isSelected = false
            }
        }
        disposeBox.addActionListener {
            if (disposeBox.isSelected && pageViewBox.isSelected) {
                pageViewBox.isSelected = false
            }
        }

    }

    /**
     * Generate file name and button
     */
    private fun setModuleAndConfirm(container: Container) {
        //input module name
        //Row：Box.createHorizontalBox() | Column：Box.createVerticalBox()
        //add Module Name
        val nameField = JPanel()
        val padding = JPanel()
        padding.border = BorderFactory.createEmptyBorder(0, 0, 5, 0)
        nameField.border = BorderFactory.createTitledBorder("Module Name")
        nameTextField = JTextField(33)
        nameTextField.addKeyListener(keyListener)
        padding.add(nameTextField)
        nameField.add(padding)
        container.add(nameField)

        val routeOptions = JPanel(GridLayout(3, 1))
        routeOptions.border = BorderFactory.createTitledBorder("GetX Route")
        routeOptions.add(registerRouteBox)
        routeOptions.add(JPanel(FlowLayout(FlowLayout.LEFT)).apply {
            add(JLabel("Route path"))
            add(routePathField)
        })
        routeOptions.add(JPanel(FlowLayout(FlowLayout.LEFT)).apply {
            add(JLabel("Route table"))
            add(routeTableField)
        })
        routePathField.toolTipText = "Leave blank to use the module name as the route path"
        routeTableField.toolTipText = "Dart file path relative to the nearest Flutter package"
        fun updateRouteOptions() {
            registerRouteBox.isEnabled = templateGroup.selection?.actionCommand == GetXName.templatePage
            val editing = registerRouteBox.isEnabled && registerRouteBox.isSelected
            routePathField.isEnabled = editing
            routeTableField.isEnabled = editing
        }
        registerRouteBox.addActionListener { updateRouteOptions() }
        templateGroup.elements.toList().forEach { button ->
            button.addActionListener { updateRouteOptions() }
        }
        updateRouteOptions()
        container.add(routeOptions)

        //OK cancel button
        val cancel = JButton("Cancel")
        cancel.foreground = JBColor.RED
        cancel.addActionListener(actionChangeListener)
        val ok = JButton("OK")
        ok.foreground = JBColor.BLUE
        ok.addActionListener(actionChangeListener)
        val menu = JPanel()
        menu.layout = FlowLayout()
        menu.add(cancel)
        menu.add(ok)
        menu.border = BorderFactory.createEmptyBorder(10, 0, 10, 0)

        container.add(menu)
    }

    /**
     * Set the overall pop-up style
     */
    private fun setJDialog() {
        //The focus is on the current pop-up window,
        // and the focus will not shift even if you click on other areas
        jDialog.isModal = true
        //Set padding
        (jDialog.contentPane as JPanel).border = BorderFactory.createEmptyBorder(10, 10, 10, 10)
        //auto layout
        jDialog.pack()
        jDialog.setLocationRelativeTo(null)
        jDialog.isVisible = true
    }

    private fun setPadding(template: JRadioButton = JRadioButton()) {
        template.border = BorderFactory.createEmptyBorder(10, 0, 5, 100)
    }

    private fun setBottomPadding(template: JRadioButton) {
        template.border = BorderFactory.createEmptyBorder(5, 0, 0, 100)
    }

    private fun setMargin(box: JCheckBox) {
        box.border = BorderFactory.createEmptyBorder(10, 0, 5, 100)
    }

    private fun setBottomMargin(box: JCheckBox) {
        box.border = BorderFactory.createEmptyBorder(5, 0, 0, 100)
    }

    private fun setSpacing(container: Container) {
        val jPanel = JPanel()
        jPanel.border = BorderFactory.createEmptyBorder(0, 0, 3, 0)
        container.add(jPanel)
    }

    private fun confirm() {
        if (getXListener.onSave(this)) {
            dispose()
        }
    }

    private fun dispose() {
        jDialog.dispose()
    }
}

interface GetXListener {
    fun onSave(view: NewGetXView): Boolean
}
