package com.nexustools.genericui.component.htmlcompat

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.ButtonGroup
import com.nexustools.genericui.component.action.DropdownButton
import com.nexustools.genericui.component.action.FloatingActionButton
import com.nexustools.genericui.component.action.IconButton
import com.nexustools.genericui.component.action.SplitDropdownButton
import com.nexustools.genericui.component.action.ToggleButton
import com.nexustools.genericui.component.action.Toolbar
import com.nexustools.genericui.component.content.Avatar
import com.nexustools.genericui.component.content.HorizontalCarouselSelector
import com.nexustools.genericui.component.content.Icon
import com.nexustools.genericui.component.content.ImageView
import com.nexustools.genericui.component.content.MasterDetailStepSelect
import com.nexustools.genericui.component.content.Table
import com.nexustools.genericui.component.content.TableCell
import com.nexustools.genericui.component.content.TableColumn
import com.nexustools.genericui.component.content.TableRow
import com.nexustools.genericui.component.content.VectorGraphicView
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.dock.CategorizedTreeView
import com.nexustools.genericui.component.dock.ColorSwatchBox
import com.nexustools.genericui.component.dock.DockArea
import com.nexustools.genericui.component.dock.DockGroup
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.DockWorkspace
import com.nexustools.genericui.component.dock.PanelWindow
import com.nexustools.genericui.component.dock.ToolPalette
import com.nexustools.genericui.component.dock.ToolPaletteItem
import com.nexustools.genericui.component.feedback.Alert
import com.nexustools.genericui.component.feedback.Banner
import com.nexustools.genericui.component.feedback.ProgressBar
import com.nexustools.genericui.component.feedback.SkeletonPlaceholder
import com.nexustools.genericui.component.feedback.Spinner
import com.nexustools.genericui.component.feedback.Toast
import com.nexustools.genericui.component.feedback.ToastContainer
import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.form.ColorPicker
import com.nexustools.genericui.component.form.ComboBox
import com.nexustools.genericui.component.form.CompoundUnitInput
import com.nexustools.genericui.component.form.DatePicker
import com.nexustools.genericui.component.form.FileDropZone
import com.nexustools.genericui.component.form.FormGroup
import com.nexustools.genericui.component.form.InputGroup
import com.nexustools.genericui.component.form.NumberField
import com.nexustools.genericui.component.form.PasswordField
import com.nexustools.genericui.component.form.RadioButton
import com.nexustools.genericui.component.form.RadioGroup
import com.nexustools.genericui.component.form.RangeSlider
import com.nexustools.genericui.component.form.SearchField
import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.component.form.Slider
import com.nexustools.genericui.component.form.Switch
import com.nexustools.genericui.component.form.TextArea
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.form.TimePicker
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.layout.Box
import com.nexustools.genericui.component.layout.Column
import com.nexustools.genericui.component.layout.ColumnContainer
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.Divider
import com.nexustools.genericui.component.layout.FlexBox
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.ScrollView
import com.nexustools.genericui.component.layout.Spacer
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.lazy.LazyColumn
import com.nexustools.genericui.component.lazy.LazyGrid
import com.nexustools.genericui.component.lazy.LazyList
import com.nexustools.genericui.component.lazy.LazyRow
import com.nexustools.genericui.component.lazy.TreeView
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Breadcrumb
import com.nexustools.genericui.component.navigation.BreadcrumbItem
import com.nexustools.genericui.component.navigation.Nav
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.navigation.Pagination
import com.nexustools.genericui.component.navigation.SideNav
import com.nexustools.genericui.component.navigation.StepScrollView
import com.nexustools.genericui.component.navigation.Stepper
import com.nexustools.genericui.component.overlay.Backdrop
import com.nexustools.genericui.component.overlay.BottomSheet
import com.nexustools.genericui.component.overlay.Drawer
import com.nexustools.genericui.component.overlay.Modal
import com.nexustools.genericui.component.overlay.Popover
import com.nexustools.genericui.component.overlay.Tooltip
import com.nexustools.genericui.component.shell.CheckMenuItem
import com.nexustools.genericui.component.shell.ContextMenu
import com.nexustools.genericui.component.shell.MdiContainer
import com.nexustools.genericui.component.shell.MdiWindow
import com.nexustools.genericui.component.shell.MdiWindowState
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.MenuSeparator
import com.nexustools.genericui.component.shell.RadioMenuItem
import com.nexustools.genericui.component.shell.SplitPane
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.surface.Accordion
import com.nexustools.genericui.component.surface.AccordionItem
import com.nexustools.genericui.component.surface.Card
import com.nexustools.genericui.component.surface.CollapsiblePanel
import com.nexustools.genericui.component.surface.Jumbotron
import com.nexustools.genericui.component.surface.ListGroup
import com.nexustools.genericui.component.surface.ListGroupItem
import com.nexustools.genericui.component.surface.Well
import com.nexustools.genericui.component.system.StatusBar
import com.nexustools.genericui.component.tabs.BadgeTab
import com.nexustools.genericui.component.tabs.CloseableTab
import com.nexustools.genericui.component.tabs.EditableTab
import com.nexustools.genericui.component.tabs.FragmentTabContainer
import com.nexustools.genericui.component.tabs.PinnedTab
import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.component.typography.Badge
import com.nexustools.genericui.component.typography.Blockquote
import com.nexustools.genericui.component.typography.CodeBlock
import com.nexustools.genericui.component.typography.Heading
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.component.typography.MarkdownView
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.sass.LiveScssStyleEngine
import com.nexustools.genericui.style.sass.SassCompiler
import com.nexustools.genericui.window.TitleBar
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val htmlTagAndCompatSuite: JestSuiteNode = jestSuite("HtmlTagAndCompatTest") {

    it("testButtonAndSubclassesHaveButtonHtmlTag") {

        expect(Button("Save").htmlTag).toEqual("button")
        expect(IconButton("bi-gear").htmlTag).toEqual("button")
        expect(ToggleButton("Mute").htmlTag).toEqual("button")
        expect(SplitDropdownButton("Run").htmlTag).toEqual("button")
        expect(FloatingActionButton("+").htmlTag).toEqual("button")

    }


    it("testStandardHtmlTagComponentsAnd42HtmlCompatClasses") {

        // Heading levels & H1..H6 subclasses
        for (lvl in 1..6) {
            expect(Heading("Title", level = lvl).htmlTag).toEqual("h$lvl")
        }
        val h1 = H1("H1")
        val h2 = H2("H2")
        val h3 = H3("H3")
        val h4 = H4("H4")
        val h5 = H5("H5")
        val h6 = H6("H6")
        expect(h1 is Heading && h1.htmlTag == "h1" && h1.level == 1).toBe(true)
        expect(h2 is Heading && h2.htmlTag == "h2" && h2.level == 2).toBe(true)
        expect(h3 is Heading && h3.htmlTag == "h3" && h3.level == 3).toBe(true)
        expect(h4 is Heading && h4.htmlTag == "h4" && h4.level == 4).toBe(true)
        expect(h5 is Heading && h5.htmlTag == "h5" && h5.level == 5).toBe(true)
        expect(h6 is Heading && h6.htmlTag == "h6" && h6.level == 6).toBe(true)

        // Semantic container htmlcompat classes
        expect(Div().htmlTag).toEqual("div")
        expect(Header().htmlTag).toEqual("header")
        expect(Footer().htmlTag).toEqual("footer")
        expect(Main().htmlTag).toEqual("main")
        expect(Section().htmlTag).toEqual("section")
        expect(Article().htmlTag).toEqual("article")
        expect(Aside().htmlTag).toEqual("aside")
        expect(Form().htmlTag).toEqual("form")
        expect(Fieldset().htmlTag).toEqual("fieldset")
        expect(Figure().htmlTag).toEqual("figure")
        expect(Details().htmlTag).toEqual("details")

        // Inline / block text & typography htmlcompat classes
        expect(Text("inline", paragraph = false).htmlTag).toEqual("span")
        expect(Text("para", paragraph = true).htmlTag).toEqual("p")
        expect(Span("inline").htmlTag).toEqual("span")
        expect(P("para").htmlTag).toEqual("p")
        expect(Label("lbl").htmlTag).toEqual("label")
        expect(A("link", href = "https://example.com").htmlTag).toEqual("a")
        expect(Strong("bold").htmlTag).toEqual("strong")
        expect(B("bold").htmlTag).toEqual("b")
        expect(Em("italic").htmlTag).toEqual("em")
        expect(I("icon").htmlTag).toEqual("i")
        expect(Small("fine").htmlTag).toEqual("small")
        expect(Sup("2").htmlTag).toEqual("sup")
        expect(Sub("0").htmlTag).toEqual("sub")
        expect(Figcaption("cap").htmlTag).toEqual("figcaption")
        expect(Summary("sum").htmlTag).toEqual("summary")
        expect(Pre("code").htmlTag).toEqual("pre")
        expect(Code("val x = 1").htmlTag).toEqual("code")
        expect(Badge("New").htmlTag).toEqual("span")
        expect(Blockquote("Quote").htmlTag).toEqual("blockquote")
        expect(CodeBlock("code").htmlTag).toEqual("pre")

        // Lists, tables, dividers, media, forms
        expect(Ul().htmlTag).toEqual("ul")
        expect(Ol().htmlTag).toEqual("ol")
        expect(Li().htmlTag).toEqual("li")
        expect(Thead().htmlTag).toEqual("thead")
        expect(Tbody().htmlTag).toEqual("tbody")
        expect(Tfoot().htmlTag).toEqual("tfoot")
        expect(Tr().htmlTag).toEqual("tr")
        expect(Th().htmlTag).toEqual("th")
        expect(Td().htmlTag).toEqual("td")
        expect(Hr().htmlTag).toEqual("hr")
        expect(Br().htmlTag).toEqual("br")
        expect(Divider().htmlTag).toEqual("hr")
        expect(Spacer().htmlTag).toEqual("genericui:spacer")
        expect(ImageView().htmlTag).toEqual("img")
        expect(Icon("bi-check").htmlTag).toEqual("i")
        expect(VectorGraphicView().htmlTag).toEqual("svg")
        expect(Table().htmlTag).toEqual("table")
        expect(TableRow("r1", listOf(TableCell("cell"))).htmlTag).toEqual("tr")
        expect(TableCell("cell").htmlTag).toEqual("td")
        expect(TableColumn("id", "ID").htmlTag).toEqual("th")

        expect(TextField().htmlTag).toEqual("input")
        expect(PasswordField().htmlTag).toEqual("input")
        expect(NumberField().htmlTag).toEqual("input")
        expect(SearchField().htmlTag).toEqual("input")
        expect(CheckBox().htmlTag).toEqual("input")
        expect(RadioButton("opt1", "Option 1").htmlTag).toEqual("input")
        expect(Switch().htmlTag).toEqual("input")
        expect(RangeSlider().htmlTag).toEqual("input")
        expect(Slider().htmlTag).toEqual("input")
        expect(ColorPicker().htmlTag).toEqual("input")
        expect(DatePicker().htmlTag).toEqual("input")
        expect(TimePicker().htmlTag).toEqual("input")
        expect(TextArea().htmlTag).toEqual("textarea")
        expect(Select().htmlTag).toEqual("select")
        expect(ComboBox().htmlTag).toEqual("select")

    }


    it("testCustomGenericUiNamespacedTags") {

        expect(Container().htmlTag).toEqual("genericui:container")
        expect(Box().htmlTag).toEqual("genericui:box")
        expect(ColumnContainer().htmlTag).toEqual("genericui:row")
        expect(Column().htmlTag).toEqual("genericui:col")
        expect(FlexBox().htmlTag).toEqual("genericui:flexbox")
        expect(HStack().htmlTag).toEqual("genericui:hstack")
        expect(VStack().htmlTag).toEqual("genericui:vstack")
        expect(ScrollView().htmlTag).toEqual("genericui:scrollview")
        expect(StepScrollView().htmlTag).toEqual("genericui:stepscrollview")
        expect(MenuBar().htmlTag).toEqual("genericui:menubar")
        expect(Menu("File").htmlTag).toEqual("genericui:menu")
        expect(MenuItem("Open").htmlTag).toEqual("genericui:menuitem")
        expect(CheckMenuItem("Grid").htmlTag).toEqual("genericui:checkmenuitem")
        expect(RadioMenuItem("Dark", checked = true).htmlTag).toEqual("genericui:radiomenuitem")
        expect(MenuSeparator().htmlTag).toEqual("genericui:menuseparator")
        expect(ContextMenu().htmlTag).toEqual("genericui:contextmenu")
        expect(SplitPane().htmlTag).toEqual("genericui:splitpane")
        expect(MdiContainer().htmlTag).toEqual("genericui:mdicontainer")
        expect(MdiWindow("w1", "Doc 1").htmlTag).toEqual("genericui:mdiwindow")
        expect(Window("App").htmlTag).toEqual("genericui:window")
        expect(TitleBar().htmlTag).toEqual("genericui:titlebar")
        expect(StatusBar().htmlTag).toEqual("genericui:statusbar")
        expect(DockWorkspace().htmlTag).toEqual("genericui:dockworkspace")
        expect(DockArea(DockPosition.LEFT).htmlTag).toEqual("genericui:dockarea")
        expect(DockGroup().htmlTag).toEqual("genericui:dockgroup")
        expect(DockPanel("p1", "Tools").htmlTag).toEqual("genericui:dockpanel")
        expect(PanelWindow("Inspector").htmlTag).toEqual("genericui:panelwindow")
        expect(ToolPalette().htmlTag).toEqual("genericui:toolpalette")
        expect(ToolPaletteItem("brush", "Brush", "bi-brush").htmlTag).toEqual("genericui:toolpaletteitem")
        expect(CategorizedTreeView().htmlTag).toEqual("genericui:categorizedtreeview")
        expect(ColorSwatchBox().htmlTag).toEqual("genericui:colorswatchbox")
        expect(LazyList().htmlTag).toEqual("genericui:lazylist")
        expect(LazyColumn().htmlTag).toEqual("genericui:lazycolumn")
        expect(LazyRow().htmlTag).toEqual("genericui:lazyrow")
        expect(LazyGrid().htmlTag).toEqual("genericui:lazygrid")
        expect(TreeView<String>().htmlTag).toEqual("genericui:treeview")
        expect(Card().htmlTag).toEqual("genericui:card")
        expect(CollapsiblePanel().htmlTag).toEqual("genericui:collapsiblepanel")
        expect(Accordion().htmlTag).toEqual("genericui:accordion")
        expect(AccordionItem("sec1", "Sec").htmlTag).toEqual("genericui:accordionitem")
        expect(Jumbotron().htmlTag).toEqual("genericui:jumbotron")
        expect(Well().htmlTag).toEqual("genericui:well")
        expect(ListGroup().htmlTag).toEqual("genericui:listgroup")
        expect(ListGroupItem().htmlTag).toEqual("genericui:listgroupitem")
        expect(TabContainer().htmlTag).toEqual("genericui:tabcontainer")
        expect(FragmentTabContainer().htmlTag).toEqual("genericui:fragmenttabcontainer")
        expect(Tab("t1", "Tab").htmlTag).toEqual("genericui:tab")
        expect(CloseableTab("t2", "Close").htmlTag).toEqual("genericui:closeabletab")
        expect(PinnedTab("t3", "Pin").htmlTag).toEqual("genericui:pinnedtab")
        expect(BadgeTab("t4", "Badge").htmlTag).toEqual("genericui:badgetab")
        expect(EditableTab("t5", "Edit").htmlTag).toEqual("genericui:editabletab")
        expect(Navbar().htmlTag).toEqual("genericui:navbar")
        expect(Nav().htmlTag).toEqual("genericui:nav")
        expect(SideNav().htmlTag).toEqual("genericui:sidenav")
        expect(BottomNavigationBar().htmlTag).toEqual("genericui:bottomnavigationbar")
        expect(Breadcrumb().htmlTag).toEqual("genericui:breadcrumb")
        expect(BreadcrumbItem("home", "Home").htmlTag).toEqual("genericui:breadcrumbitem")
        expect(Pagination().htmlTag).toEqual("genericui:pagination")
        expect(Stepper().htmlTag).toEqual("genericui:stepper")
        expect(DropdownButton("More").htmlTag).toEqual("genericui:dropdownbutton")
        expect(ButtonGroup().htmlTag).toEqual("genericui:buttongroup")
        expect(Toolbar().htmlTag).toEqual("genericui:toolbar")
        expect(FormGroup().htmlTag).toEqual("genericui:formgroup")
        expect(InputGroup().htmlTag).toEqual("genericui:inputgroup")
        expect(RadioGroup().htmlTag).toEqual("genericui:radiogroup")
        expect(CompoundUnitInput().htmlTag).toEqual("genericui:compoundunitinput")
        expect(FileDropZone().htmlTag).toEqual("genericui:filedropzone")
        expect(MarkdownView().htmlTag).toEqual("genericui:markdownview")
        expect(Avatar().htmlTag).toEqual("genericui:avatar")
        expect(MasterDetailStepSelect().htmlTag).toEqual("genericui:masterdetailstepselect")
        expect(HorizontalCarouselSelector().htmlTag).toEqual("genericui:horizontalcarouselselector")
        expect(Alert().htmlTag).toEqual("genericui:alert")
        expect(Banner().htmlTag).toEqual("genericui:banner")
        expect(Toast().htmlTag).toEqual("genericui:toast")
        expect(ToastContainer().htmlTag).toEqual("genericui:toastcontainer")
        expect(ProgressBar().htmlTag).toEqual("genericui:progressbar")
        expect(Spinner().htmlTag).toEqual("genericui:spinner")
        expect(SkeletonPlaceholder().htmlTag).toEqual("genericui:skeletonplaceholder")
        expect(Modal().htmlTag).toEqual("genericui:modal")
        expect(Drawer().htmlTag).toEqual("genericui:drawer")
        expect(BottomSheet().htmlTag).toEqual("genericui:bottomsheet")
        expect(Popover().htmlTag).toEqual("genericui:popover")
        expect(Tooltip("Tip").htmlTag).toEqual("genericui:tooltip")
        expect(Backdrop().htmlTag).toEqual("genericui:backdrop")
        expect(DialogWindow("Dialog").htmlTag).toEqual("genericui:dialogwindow")

    }


    it("testCssSelectorMatchingForStandardHtmlTagsAndGenericUiCustomTags") {

        val css = """
            header h1 {
                font-size: 28px;
            }
            ul > li {
                border-width: 6px;
            }
            button.btn {
                border-radius: 9px;
            }
            genericui:mdicontainer genericui:mdiwindow {
                border-radius: 10px;
            }
            genericui\:mdicontainer > .mdi-desktop-surface > genericui\:mdiwindow.active {
                border-width: 3px;
            }
        """.trimIndent()
        val sheet = CssStyleSheet.parse(css)

        val header = Header()
        val h1 = H1("App Header")
        header.addChild(h1)

        val ul = Ul()
        val li = Li()
        ul.addChild(li)

        val btn = Button("Click")

        val mdi = MdiContainer()
        val win1 = mdi.createWindow("w1", "Window 1")

        val h1Style = sheet.resolveStyleForComponent(h1)
        expect(h1Style.fontSize?.resolvePx()).toEqual(28f)

        val liStyle = sheet.resolveStyleForComponent(li)
        expect(liStyle.borderWidth?.top?.resolvePx()).toEqual(6f)

        val btnStyle = sheet.resolveStyleForComponent(btn)
        expect(btnStyle.borderRadius?.topLeft?.resolvePx()).toEqual(9f)

        val winStyle = sheet.resolveStyleForComponent(win1)
        expect(winStyle.borderRadius?.topLeft?.resolvePx()).toEqual(10f)
        expect(winStyle.borderWidth?.top?.resolvePx()).toEqual(3f)

    }


    it("testMdiContainerAndMdiWindowOperations") {

        val mdi = MdiContainer(showTaskbar = true)
        val w1 = mdi.createWindow("w1", "Scene 1", bounds = Rect(10, 10, 300, 200))
        val frag = object : Fragment() {}
        val w2 = mdi.createFragmentWindow("w2", "Inspector", frag, bounds = Rect(40, 40, 320, 220))

        expect(mdi.windows.size).toEqual(2)
        expect(mdi.activeWindow).toEqual(w2)
        expect(w2.isActiveWindow).toBe(true)

        mdi.activateWindow(w1)
        expect(mdi.activeWindow).toEqual(w1)
        expect(w1.isActiveWindow).toBe(true)

        mdi.minimizeWindow(w1)
        expect(w1.windowState).toEqual(MdiWindowState.MINIMIZED)
        expect(!w1.isVisible).toBe(true)

        mdi.restoreWindow(w1)
        expect(w1.windowState).toEqual(MdiWindowState.NORMAL)
        expect(w1.isVisible).toBe(true)

        mdi.maximizeWindow(w1)
        expect(w1.windowState).toEqual(MdiWindowState.MAXIMIZED)

        mdi.cascadeWindows(startX = 20, startY = 20, stepX = 30, stepY = 30)
        expect(w1.windowState).toEqual(MdiWindowState.NORMAL)
        expect(w1.windowBounds.x).toEqual(20)
        expect(w2.windowBounds.x).toEqual(50)

        mdi.tileWindows(columns = 2, viewportWidth = 800, viewportHeight = 600, gapPx = 0)
        expect(w1.windowBounds.width).toEqual(400)
        expect(w2.windowBounds.width).toEqual(400)

        mdi.removeWindow(w2)
        expect(mdi.windows.size).toEqual(1)
        expect(mdi.findWindow("w2")).toBeNull()

    }


    it("testLiveScssStyleEngineAndSassCompiler") {

        val root = Div()
        val mdi = MdiContainer()
        val win = mdi.createWindow("editor", "Live SCSS")
        root.addChild(mdi)

        val engine = LiveScssStyleEngine(
            initialScss = """
                ${'$'}win-radius: 12px;
                @mixin elevated(${'$'}bw: 2px) {
                    border-width: ${'$'}bw;
                }
                genericui:mdicontainer {
                    genericui:mdiwindow {
                        border-radius: ${'$'}win-radius;
                        @include elevated();
                    }
                }
            """.trimIndent()
        )
        engine.bindRootComponent(root)

        expect(engine.lastCompileResult.isSuccess).toBe(true)
        expect(win.computedStyle?.borderRadius?.topLeft?.resolvePx()).toEqual(12f)
        expect(win.computedStyle?.borderWidth?.top?.resolvePx()).toEqual(2f)

        // Mutate variable live at runtime
        val varResult = engine.setVariable("win-radius", "18px")
        expect(varResult.isSuccess).toBe(true)
        expect(win.computedStyle?.borderRadius?.topLeft?.resolvePx()).toEqual(18f)

        // Verify syntax error detection keeps previous valid stylesheet
        val badResult = engine.updateScss("genericui:mdiwindow { border-radius: 4px; ")
        expect(!badResult.isSuccess).toBe(true)
        expect(engine.errors.isNotEmpty()).toBe(true)
        expect(win.computedStyle?.borderRadius?.topLeft?.resolvePx()).toEqual(18f)
        expect(SassCompiler.validateScss("div { color: #fff; }").isEmpty()).toBe(true)

    }
}
