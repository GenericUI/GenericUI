package com.nexustools.genericui.component.document

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.content.ImageView
import com.nexustools.genericui.component.content.Table
import com.nexustools.genericui.component.content.TableCell
import com.nexustools.genericui.component.content.TableColumn
import com.nexustools.genericui.component.content.TableRow
import com.nexustools.genericui.component.layout.Column
import com.nexustools.genericui.component.layout.ColumnContainer
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.surface.Card
import com.nexustools.genericui.component.typography.Heading
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.enums.document.PrintPageOrientation
import com.nexustools.genericui.enums.document.PrintPageSize
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val bookContainerSuite: JestSuiteNode = jestSuite("BookContainerTest") {

    it("testDefaultA4PageSizeAndStandardPaperSizes") {

        val book = BookContainer(documentTitle = "Adventurer Compendium")
        expect(book.pageSize).toEqual(PrintPageSize.A4)
        expect(book.orientation).toEqual(PrintPageOrientation.PORTRAIT)
        expect(book.htmlTag).toEqual("iframe")
        expect(book.getAttribute("data-page-size")).toEqual("A4")
        expect(book.getAttribute("data-page-orientation")).toEqual("portrait")

        val page1 = book.addPage(title = "Cover & Summary")
        expect(page1.pageNumber).toEqual(1)
        expect(page1.htmlTag).toEqual("section")
        expect(page1.widthMm).toEqual(210f)
        expect(page1.heightMm).toEqual(297f)
        expect(page1.widthPt).toEqual(595)
        expect(page1.heightPt).toEqual(842)

        // Switch orientation to LANDSCAPE and verify propagation to existing pages
        book.orientation = PrintPageOrientation.LANDSCAPE
        expect(page1.widthMm).toEqual(297f)
        expect(page1.heightMm).toEqual(210f)
        expect(page1.getAttribute("data-page-orientation")).toEqual("landscape")

        // Switch paper size to LETTER portrait
        book.orientation = PrintPageOrientation.PORTRAIT
        book.pageSize = PrintPageSize.LETTER
        expect(page1.widthMm).toEqual(215.9f)
        expect(page1.heightMm).toEqual(279.4f)
        expect(page1.getAttribute("data-page-size")).toEqual("letter")

    }


    it("testBookPageSupportsAnyGenericUiComponentsAndNativePrint") {

        val book = BookContainer(
            pageSize = PrintPageSize.A4,
            orientation = PrintPageOrientation.PORTRAIT,
            marginMm = 12f,
            documentTitle = "Multi-Component Book"
        )

        val page1 = book.addPage(title = "Page 1 - Layout & Typography") {
            header {
                addChild(Heading("Chapter 1: Hero Overview", level = 2))
                addChild(Text("Composed using standard GenericUI components.", paragraph = true))
            }
            content {
                val row = ColumnContainer()
                val leftCol = Column(span = 6)
                val card = Card(title = "Attributes")
                val table = Table()
                    .setColumns(
                        listOf(
                            TableColumn("stat", "Stat"),
                            TableColumn("val", "Value")
                        )
                    )
                    .setRows(
                        listOf(
                            TableRow("str", listOf(TableCell("STR"), TableCell("18"))),
                            TableRow("dex", listOf(TableCell("DEX"), TableCell("14")))
                        )
                    )
                card.addChild(table)
                leftCol.addChild(card)

                val rightCol = Column(span = 6)
                val vstack = VStack()
                vstack.addChild(Label("Portrait Preview"))
                vstack.addChild(ImageView(sourceUrl = "https://example.com/portrait.png"))
                val hstack = HStack()
                hstack.addChild(Button("Action 1"))
                hstack.addChild(Button("Action 2"))
                vstack.addChild(hstack)
                rightCol.addChild(vstack)

                row.addChild(leftCol)
                row.addChild(rightCol)
                addChild(row)
            }
            footer {
                addChild(Label("Page 1 Footer"))
            }
        }

        val page2 = book.addPage(title = "Page 2 - Inventory") {
            addChild(Heading("Equipment List", level = 3))
            addChild(Text("Longsword, Shield, Backpack", paragraph = true))
        }

        expect(book.pageCount()).toEqual(2)
        expect(book.getPage(0)).toEqual(page1)
        expect(book.getPage(1)).toEqual(page2)

        val lines1 = page1.collectPrintableLines()
        expect(lines1.any { it.contains("Chapter 1: Hero Overview") }).toBe(true)
        expect(lines1.any { it.contains("Attributes") }).toBe(true)
        expect(lines1.any { it.contains("STR | 18") }).toBe(true)
        expect(lines1.any { it.contains("Page 1 Footer") }).toBe(true)

        expect(book.print()).toBe(true)
        expect(book.printCount).toEqual(1)
        expect(book.getAttribute("data-print-count")).toEqual("1")

    }
}
