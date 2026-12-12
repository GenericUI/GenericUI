package com.nexustools.genericui.apple

import com.nexustools.genericui.component.dialog.FileTypeFilter
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val appleSocketsAndHttpSuite: JestSuiteNode = jestSuite("AppleSocketsAndHttpTest") {

    it("uniformTypeHelperResolvesExtensionsMimeTypesAndFilters") {

        expect(AppleUniformTypeHelper.mimeTypeForExtension("png")).toEqual("image/png")
        expect(AppleUniformTypeHelper.mimeTypeForPath("/tmp/icon.PNG")).toEqual("image/png")
        expect(AppleUniformTypeHelper.mimeTypeForExtension(".svg")).toEqual("image/svg+xml")
        expect(AppleUniformTypeHelper.identifierForExtension("png")).toEqual("public.png")
        expect(AppleUniformTypeHelper.conformsTo("png", "public.image")).toBe(true)
        expect(AppleUniformTypeHelper.extensionForMimeType("application/json")).toBeNotNull()

        val utTypes = AppleUniformTypeHelper.utTypesForFilters(
            listOf(FileTypeFilter("Images", extensions = listOf("png", "*.jpg"), mimeTypes = listOf("image/webp")))
        )
        expect(utTypes.any { it.identifier == "public.png" }).toBe(true)
        expect(utTypes.any { it.identifier == "public.jpeg" }).toBe(true)

    }
}
