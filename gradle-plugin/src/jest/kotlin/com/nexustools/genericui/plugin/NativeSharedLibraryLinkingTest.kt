package com.nexustools.genericui.plugin

import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLClassLoader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Paths
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private fun buildMinimalElf64SharedObject(symbolNames: List<String>): ByteArray {
    val dynstr = ByteArrayOutputStream().apply { write(0) }
    val symOffsets = symbolNames.map { name ->
        val off = dynstr.size()
        dynstr.write(name.toByteArray(Charsets.UTF_8))
        dynstr.write(0)
        off
    }
    val dynstrBytes = dynstr.toByteArray()

    val symEntrySize = 24
    val dynsymBytes = ByteArray((1 + symbolNames.size) * symEntrySize)
    val symBuf = ByteBuffer.wrap(dynsymBytes).order(ByteOrder.LITTLE_ENDIAN)
    for ((index, strOff) in symOffsets.withIndex()) {
        val base = (index + 1) * symEntrySize
        symBuf.putInt(base, strOff)
        dynsymBytes[base + 4] = 0x12 // STB_GLOBAL | STT_FUNC
        symBuf.putShort(base + 6, 1) // defined in section 1
    }

    val ehdrSize = 64
    val dynstrOffset = ehdrSize
    val dynsymOffset = dynstrOffset + dynstrBytes.size
    val shOff = dynsymOffset + dynsymBytes.size
    val shEntSize = 64
    val shNum = 3
    val totalSize = shOff + shNum * shEntSize

    val out = ByteArray(totalSize)
    out[0] = 0x7f.toByte()
    out[1] = 'E'.code.toByte()
    out[2] = 'L'.code.toByte()
    out[3] = 'F'.code.toByte()
    out[4] = 2 // ELFCLASS64
    out[5] = 1 // ELFDATA2LSB
    out[6] = 1 // EV_CURRENT

    val buf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
    buf.putShort(16, 3) // ET_DYN
    buf.putShort(18, 62) // EM_X86_64
    buf.putInt(20, 1) // EV_CURRENT
    buf.putLong(40, shOff.toLong())
    buf.putShort(52, ehdrSize.toShort())
    buf.putShort(58, shEntSize.toShort())
    buf.putShort(60, shNum.toShort())

    System.arraycopy(dynstrBytes, 0, out, dynstrOffset, dynstrBytes.size)
    System.arraycopy(dynsymBytes, 0, out, dynsymOffset, dynsymBytes.size)

    // Section 1: SHT_STRTAB (3)
    val sec1 = shOff + shEntSize
    buf.putInt(sec1 + 4, 3)
    buf.putLong(sec1 + 24, dynstrOffset.toLong())
    buf.putLong(sec1 + 32, dynstrBytes.size.toLong())

    // Section 2: SHT_DYNSYM (11)
    val sec2 = shOff + 2 * shEntSize
    buf.putInt(sec2 + 4, 11)
    buf.putLong(sec2 + 24, dynsymOffset.toLong())
    buf.putLong(sec2 + 32, dynsymBytes.size.toLong())
    buf.putInt(sec2 + 40, 1) // sh_link -> .dynstr
    buf.putLong(sec2 + 56, symEntrySize.toLong())

    return out
}
private fun writeFakeKlibDir(
    rootDir: File,
    folderName: String,
    escapedUniqueName: String,
    depends: List<String>
): File {
    val dir = File(rootDir, folderName)
    val manifest = File(dir, "default/manifest")
    manifest.parentFile.mkdirs()
    manifest.writeText(
        buildString {
            appendLine("unique_name=$escapedUniqueName")
            if (depends.isNotEmpty()) {
                appendLine("depends=${depends.joinToString(" ")}")
            }
            appendLine("native_targets=macos_arm64 linux_x64 linux_arm64 mingw_x64")
        },
        Charsets.UTF_8
    )
    val zipOut = File(rootDir, "$folderName.klib")
    ZipOutputStream(zipOut.outputStream()).use { zos ->
        zos.putNextEntry(ZipEntry("default/manifest"))
        zos.write(manifest.readBytes())
        zos.closeEntry()
    }
    return dir
}
private fun createSyntheticKonanHomeFixture(rootDir: File): File {
    val konanHome = File(rootDir, "synthetic-konan-home")
    val embeddableJar = File(konanHome, "konan/lib/kotlin-native-compiler-embeddable.jar")
    embeddableJar.parentFile.mkdirs()

    fun buildClassBytes(
        thisName: String,
        superName: String = "java/lang/Object",
        isInterface: Boolean = false,
        interfaces: List<String> = emptyList(),
        fields: List<Triple<Int, String, String>> = emptyList(),
        methodsBuilder: (ClassPoolBuilder) -> List<ByteArray>
    ): ByteArray {
        val cp = ClassPoolBuilder()
        val thisCls = cp.cls(thisName)
        val superCls = cp.cls(superName)
        val ifaceIndices = interfaces.map { cp.cls(it) }
        val methods = methodsBuilder(cp)
        val out = ByteArrayOutputStream()
        fun u2(v: Int) {
            out.write((v ushr 8) and 0xFF)
            out.write(v and 0xFF)
        }
        fun u4(v: Int) {
            out.write((v ushr 24) and 0xFF)
            out.write((v ushr 16) and 0xFF)
            out.write((v ushr 8) and 0xFF)
            out.write(v and 0xFF)
        }
        u4(0xCAFEBABE.toInt())
        u2(0)
        u2(49) // Java 5 (no StackMapTable required)
        val cpBytes = cp.toByteArray()
        u2(cp.size)
        out.write(cpBytes)
        u2(if (isInterface) 0x0601 else 0x0021)
        u2(thisCls)
        u2(superCls)
        u2(ifaceIndices.size)
        for (ifaceIdx in ifaceIndices) {
            u2(ifaceIdx)
        }
        u2(fields.size)
        for ((flags, fName, fDesc) in fields) {
            u2(flags)
            u2(cp.utf8(fName))
            u2(cp.utf8(fDesc))
            u2(0) // attributes
        }
        u2(methods.size)
        for (mBytes in methods) {
            out.write(mBytes)
        }
        u2(0) // class attributes
        return out.toByteArray()
    }

    fun methodBytes(
        cp: ClassPoolBuilder,
        access: Int,
        name: String,
        desc: String,
        maxStack: Int,
        maxLocals: Int,
        code: ByteArray
    ): ByteArray {
        val out = ByteArrayOutputStream()
        fun u2(v: Int) {
            out.write((v ushr 8) and 0xFF)
            out.write(v and 0xFF)
        }
        fun u4(v: Int) {
            out.write((v ushr 24) and 0xFF)
            out.write((v ushr 16) and 0xFF)
            out.write((v ushr 8) and 0xFF)
            out.write(v and 0xFF)
        }
        u2(access)
        u2(cp.utf8(name))
        u2(cp.utf8(desc))
        u2(1) // Code attribute
        u2(cp.utf8("Code"))
        u4(12 + code.size)
        u2(maxStack)
        u2(maxLocals)
        u4(code.size)
        out.write(code)
        u2(0) // exception table
        u2(0) // code attributes
        return out.toByteArray()
    }

    val entries = linkedMapOf<String, ByteArray>()

    entries["org/jetbrains/kotlin/konan/target/KonanTarget.class"] = buildClassBytes(
        thisName = "org/jetbrains/kotlin/konan/target/KonanTarget"
    ) { cp ->
        val objInit = cp.methodRef("java/lang/Object", "<init>", "()V")
        listOf(
            methodBytes(cp, 0x0001, "<init>", "()V", 1, 1, byteArrayOf(
                0x2A, 0xB7.toByte(), (objInit ushr 8).toByte(), objInit.toByte(), 0xB1.toByte()
            ))
        )
    }
    entries["org/jetbrains/kotlin/konan/target/KonanTarget\$MINGW_X64.class"] = buildClassBytes(
        thisName = "org/jetbrains/kotlin/konan/target/KonanTarget\$MINGW_X64",
        superName = "org/jetbrains/kotlin/konan/target/KonanTarget",
        fields = listOf(Triple(0x0019, "INSTANCE", "Lorg/jetbrains/kotlin/konan/target/KonanTarget\$MINGW_X64;"))
    ) { cp ->
        val superInit = cp.methodRef("org/jetbrains/kotlin/konan/target/KonanTarget", "<init>", "()V")
        val selfCls = cp.cls("org/jetbrains/kotlin/konan/target/KonanTarget\$MINGW_X64")
        val selfInit = cp.methodRef("org/jetbrains/kotlin/konan/target/KonanTarget\$MINGW_X64", "<init>", "()V")
        val instField = cp.fieldRef("org/jetbrains/kotlin/konan/target/KonanTarget\$MINGW_X64", "INSTANCE", "Lorg/jetbrains/kotlin/konan/target/KonanTarget\$MINGW_X64;")
        listOf(
            methodBytes(cp, 0x0001, "<init>", "()V", 1, 1, byteArrayOf(
                0x2A, 0xB7.toByte(), (superInit ushr 8).toByte(), superInit.toByte(), 0xB1.toByte()
            )),
            methodBytes(cp, 0x0008, "<clinit>", "()V", 2, 0, byteArrayOf(
                0xBB.toByte(), (selfCls ushr 8).toByte(), selfCls.toByte(),
                0x59,
                0xB7.toByte(), (selfInit ushr 8).toByte(), selfInit.toByte(),
                0xB3.toByte(), (instField ushr 8).toByte(), instField.toByte(),
                0xB1.toByte()
            ))
        )
    }
    entries["kotlin/jvm/internal/Intrinsics.class"] = buildClassBytes(
        thisName = "kotlin/jvm/internal/Intrinsics"
    ) { cp ->
        listOf(
            methodBytes(cp, 0x0009, "areEqual", "(Ljava/lang/Object;Ljava/lang/Object;)Z", 2, 2, byteArrayOf(
                0x2A, 0x2B, 0xA6.toByte(), 0x00, 0x05, 0x04, 0xAC.toByte(), 0x03, 0xAC.toByte()
            ))
        )
    }
    entries["org/jetbrains/kotlin/library/BaseKotlinLibrary.class"] = buildClassBytes(
        thisName = "org/jetbrains/kotlin/library/BaseKotlinLibrary",
        isInterface = true
    ) { emptyList() }
    entries["org/jetbrains/kotlin/library/KotlinLibrary.class"] = buildClassBytes(
        thisName = "org/jetbrains/kotlin/library/KotlinLibrary",
        isInterface = true,
        interfaces = listOf("org/jetbrains/kotlin/library/BaseKotlinLibrary")
    ) { emptyList() }
    entries["org/jetbrains/kotlin/library/KotlinLibraryKt.class"] = buildClassBytes(
        thisName = "org/jetbrains/kotlin/library/KotlinLibraryKt"
    ) { cp ->
        val strLit = cp.str("stub:lib")
        listOf(
            methodBytes(cp, 0x0009, "getUniqueName", "(Lorg/jetbrains/kotlin/library/BaseKotlinLibrary;)Ljava/lang/String;", 1, 1, byteArrayOf(
                0x12, strLit.toByte(), 0xB0.toByte()
            ))
        )
    }
    entries["org/jetbrains/kotlin/konan/file/File.class"] = buildClassBytes(
        thisName = "org/jetbrains/kotlin/konan/file/File"
    ) { cp ->
        val objInit = cp.methodRef("java/lang/Object", "<init>", "()V")
        listOf(
            methodBytes(cp, 0x0001, "<init>", "()V", 1, 1, byteArrayOf(
                0x2A, 0xB7.toByte(), (objInit ushr 8).toByte(), objInit.toByte(), 0xB1.toByte()
            )),
            methodBytes(cp, 0x0001, "child", "(Ljava/lang/String;)Lorg/jetbrains/kotlin/konan/file/File;", 1, 2, byteArrayOf(
                0x2A, 0xB0.toByte()
            ))
        )
    }
    entries["org/jetbrains/kotlin/ir/declarations/IrProperty.class"] = buildClassBytes(
        thisName = "org/jetbrains/kotlin/ir/declarations/IrProperty",
        isInterface = true
    ) { emptyList() }

    entries["org/jetbrains/kotlin/backend/konan/CachedLibraries.class"] = buildClassBytes(
        thisName = "org/jetbrains/kotlin/backend/konan/CachedLibraries",
        fields = listOf(
            Triple(0x0002, "target", "Lorg/jetbrains/kotlin/konan/target/KonanTarget;"),
            Triple(0x0019, "Companion", "Lorg/jetbrains/kotlin/backend/konan/CachedLibraries\$Companion;")
        )
    ) { cp ->
        val objInit = cp.methodRef("java/lang/Object", "<init>", "()V")
        val targetField = cp.fieldRef("org/jetbrains/kotlin/backend/konan/CachedLibraries", "target", "Lorg/jetbrains/kotlin/konan/target/KonanTarget;")
        val mingwInst = cp.fieldRef("org/jetbrains/kotlin/konan/target/KonanTarget\$MINGW_X64", "INSTANCE", "Lorg/jetbrains/kotlin/konan/target/KonanTarget\$MINGW_X64;")
        val areEqual = cp.methodRef("kotlin/jvm/internal/Intrinsics", "areEqual", "(Ljava/lang/Object;Ljava/lang/Object;)Z")
        val compCls = cp.cls("org/jetbrains/kotlin/backend/konan/CachedLibraries\$Companion")
        val compInit = cp.methodRef("org/jetbrains/kotlin/backend/konan/CachedLibraries\$Companion", "<init>", "()V")
        val compField = cp.fieldRef("org/jetbrains/kotlin/backend/konan/CachedLibraries", "Companion", "Lorg/jetbrains/kotlin/backend/konan/CachedLibraries\$Companion;")
        listOf(
            methodBytes(cp, 0x0001, "<init>", "(Lorg/jetbrains/kotlin/konan/target/KonanTarget;)V", 3, 2, byteArrayOf(
                0x2A, 0xB7.toByte(), (objInit ushr 8).toByte(), objInit.toByte(),
                0x2A, 0x2B, 0xB5.toByte(), (targetField ushr 8).toByte(), targetField.toByte(),
                0x2A,
                0xB4.toByte(), (targetField ushr 8).toByte(), targetField.toByte(),
                0xB2.toByte(), (mingwInst ushr 8).toByte(), mingwInst.toByte(),
                0xB8.toByte(), (areEqual ushr 8).toByte(), areEqual.toByte(),
                0x99.toByte(), 0x00, 0x04,
                0xB1.toByte(),
                0xB1.toByte()
            )),
            methodBytes(cp, 0x0001, "getHasStaticCaches", "()Z", 1, 1, byteArrayOf(0x03, 0xAC.toByte())),
            methodBytes(cp, 0x0001, "getHasDynamicCaches", "()Z", 1, 1, byteArrayOf(0x04, 0xAC.toByte())),
            methodBytes(cp, 0x0008, "<clinit>", "()V", 2, 0, byteArrayOf(
                0xBB.toByte(), (compCls ushr 8).toByte(), compCls.toByte(),
                0x59,
                0xB7.toByte(), (compInit ushr 8).toByte(), compInit.toByte(),
                0xB3.toByte(), (compField ushr 8).toByte(), compField.toByte(),
                0xB1.toByte()
            ))
        )
    }

    entries["org/jetbrains/kotlin/backend/konan/CachedLibraries\$Companion.class"] = buildClassBytes(
        thisName = "org/jetbrains/kotlin/backend/konan/CachedLibraries\$Companion"
    ) { cp ->
        val objInit = cp.methodRef("java/lang/Object", "<init>", "()V")
        val sbCls = cp.cls("java/lang/StringBuilder")
        val sbInit = cp.methodRef("java/lang/StringBuilder", "<init>", "()V")
        val sbAppend = cp.methodRef("java/lang/StringBuilder", "append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;")
        val sbToString = cp.methodRef("java/lang/StringBuilder", "toString", "()Ljava/lang/String;")
        val getUnique = cp.methodRef("org/jetbrains/kotlin/library/KotlinLibraryKt", "getUniqueName", "(Lorg/jetbrains/kotlin/library/BaseKotlinLibrary;)Ljava/lang/String;")
        val fileChild = cp.methodRef("org/jetbrains/kotlin/konan/file/File", "child", "(Ljava/lang/String;)Lorg/jetbrains/kotlin/konan/file/File;")
        val cacheSuffix = cp.str("-cache")
        listOf(
            methodBytes(cp, 0x0001, "<init>", "()V", 1, 1, byteArrayOf(
                0x2A, 0xB7.toByte(), (objInit ushr 8).toByte(), objInit.toByte(), 0xB1.toByte()
            )),
            methodBytes(cp, 0x0001, "getCachedLibraryName", "(Ljava/lang/String;)Ljava/lang/String;", 3, 2, byteArrayOf(
                0xBB.toByte(), (sbCls ushr 8).toByte(), sbCls.toByte(),
                0x59,
                0xB7.toByte(), (sbInit ushr 8).toByte(), sbInit.toByte(),
                0x2B,
                0xB6.toByte(), (sbAppend ushr 8).toByte(), sbAppend.toByte(),
                0x12, cacheSuffix.toByte(),
                0xB6.toByte(), (sbAppend ushr 8).toByte(), sbAppend.toByte(),
                0xB6.toByte(), (sbToString ushr 8).toByte(), sbToString.toByte(),
                0xB0.toByte()
            )),
            methodBytes(cp, 0x0001, "getPerFileCachedLibraryName", "(Lorg/jetbrains/kotlin/library/KotlinLibrary;)Ljava/lang/String;", 3, 2, byteArrayOf(
                0xBB.toByte(), (sbCls ushr 8).toByte(), sbCls.toByte(),
                0x59,
                0xB7.toByte(), (sbInit ushr 8).toByte(), sbInit.toByte(),
                0x2B,
                0xB8.toByte(), (getUnique ushr 8).toByte(), getUnique.toByte(),
                0xB6.toByte(), (sbAppend ushr 8).toByte(), sbAppend.toByte(),
                0xB6.toByte(), (sbToString ushr 8).toByte(), sbToString.toByte(),
                0xB0.toByte()
            )),
            methodBytes(cp, 0x0001, "computeLibraryCacheDirectory", "(Lorg/jetbrains/kotlin/konan/file/File;Lorg/jetbrains/kotlin/library/KotlinLibrary;Lorg/jetbrains/kotlin/konan/target/KonanTarget;)Lorg/jetbrains/kotlin/konan/file/File;", 3, 4, byteArrayOf(
                0x2B,
                0x2C,
                0xB8.toByte(), (getUnique ushr 8).toByte(), getUnique.toByte(),
                0xB6.toByte(), (fileChild ushr 8).toByte(), fileChild.toByte(),
                0xB0.toByte()
            ))
        )
    }

    entries["org/jetbrains/kotlin/backend/konan/driver/phases/TopLevelPhasesKt.class"] = buildClassBytes(
        thisName = "org/jetbrains/kotlin/backend/konan/driver/phases/TopLevelPhasesKt"
    ) { cp ->
        val getStatic = cp.methodRef("org/jetbrains/kotlin/backend/konan/CachedLibraries", "getHasStaticCaches", "()Z")
        listOf(
            methodBytes(cp, 0x0009, "hasCaches", "(Lorg/jetbrains/kotlin/backend/konan/CachedLibraries;)Z", 1, 1, byteArrayOf(
                0x2A, 0xB6.toByte(), (getStatic ushr 8).toByte(), getStatic.toByte(), 0xAC.toByte()
            ))
        )
    }

    entries["org/jetbrains/kotlin/backend/common/lower/optimizations/PropertyAccessorInlineLowering.class"] = buildClassBytes(
        thisName = "org/jetbrains/kotlin/backend/common/lower/optimizations/PropertyAccessorInlineLowering"
    ) { cp ->
        val objInit = cp.methodRef("java/lang/Object", "<init>", "()V")
        val isSafeClosed = cp.methodRef(
            "org/jetbrains/kotlin/backend/common/lower/optimizations/PropertyAccessorInlineLowering",
            "isSafeToInlineInClosedWorld",
            "(Lorg/jetbrains/kotlin/ir/declarations/IrProperty;)Z"
        )
        listOf(
            methodBytes(cp, 0x0001, "<init>", "()V", 1, 1, byteArrayOf(
                0x2A, 0xB7.toByte(), (objInit ushr 8).toByte(), objInit.toByte(), 0xB1.toByte()
            )),
            methodBytes(cp, 0x0001, "isSafeToInlineInClosedWorld", "(Lorg/jetbrains/kotlin/ir/declarations/IrProperty;)Z", 1, 2, byteArrayOf(
                0x04, 0xAC.toByte()
            )),
            methodBytes(cp, 0x0001, "isSafeToInline", "(Lorg/jetbrains/kotlin/ir/declarations/IrProperty;)Z", 2, 2, byteArrayOf(
                0x2A, 0x2B, 0xB6.toByte(), (isSafeClosed ushr 8).toByte(), isSafeClosed.toByte(), 0xAC.toByte()
            ))
        )
    }

    ZipOutputStream(embeddableJar.outputStream().buffered()).use { zos ->
        for ((name, bytes) in entries) {
            zos.putNextEntry(ZipEntry(name))
            zos.write(bytes)
            zos.closeEntry()
        }
    }
    return konanHome
}

private class ClassPoolBuilder {
    private val out = ByteArrayOutputStream()
    var size: Int = 1
        private set
    private val utf8Cache = linkedMapOf<String, Int>()
    private val clsCache = linkedMapOf<String, Int>()
    private val strCache = linkedMapOf<String, Int>()
    private val natCache = linkedMapOf<Pair<Int, Int>, Int>()
    private val refCache = linkedMapOf<Triple<Int, Int, Int>, Int>()

    private fun u2(v: Int) {
        out.write((v ushr 8) and 0xFF)
        out.write(v and 0xFF)
    }

    fun utf8(text: String): Int = utf8Cache.getOrPut(text) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        out.write(1)
        u2(bytes.size)
        out.write(bytes)
        size++
    }

    fun cls(internalName: String): Int = clsCache.getOrPut(internalName) {
        val nameIdx = utf8(internalName)
        out.write(7)
        u2(nameIdx)
        size++
    }

    fun str(text: String): Int = strCache.getOrPut(text) {
        val utfIdx = utf8(text)
        out.write(8)
        u2(utfIdx)
        size++
    }

    private fun nat(name: String, desc: String): Int {
        val nIdx = utf8(name)
        val dIdx = utf8(desc)
        return natCache.getOrPut(nIdx to dIdx) {
            out.write(12)
            u2(nIdx)
            u2(dIdx)
            size++
        }
    }

    fun fieldRef(owner: String, name: String, desc: String): Int {
        val c = cls(owner)
        val nt = nat(name, desc)
        return refCache.getOrPut(Triple(9, c, nt)) {
            out.write(9)
            u2(c)
            u2(nt)
            size++
        }
    }

    fun methodRef(owner: String, name: String, desc: String): Int {
        val c = cls(owner)
        val nt = nat(name, desc)
        return refCache.getOrPut(Triple(10, c, nt)) {
            out.write(10)
            u2(c)
            u2(nt)
            size++
        }
    }

    fun toByteArray(): ByteArray = out.toByteArray()
}

private fun buildTwoComponentCoffObject(): ByteArray {
    // 2 sections: .text$used (used_fn, no relocs) and .text$dead (dead_fn, reloc to _getdllprocaddr)
    val usedCode = byteArrayOf(0xB8.toByte(), 0x07, 0x00, 0x00, 0x00, 0xC3.toByte())
    val deadCode = byteArrayOf(0xE8.toByte(), 0x00, 0x00, 0x00, 0x00, 0xC3.toByte())

    val strTable = ByteArrayOutputStream()
    strTable.write(ByteArray(4)) // placeholder for string table size
    fun addLongName(name: String): Int {
        val off = strTable.size()
        strTable.write(name.toByteArray(Charsets.US_ASCII))
        strTable.write(0)
        return off
    }
    val usedSecNameOff = addLongName(".text\$used_fn")
    val deadSecNameOff = addLongName(".text\$dead_fn")
    val deadTargetSymOff = addLongName("_getdllprocaddr")
    val strTableBytes = strTable.toByteArray()
    ByteBuffer.wrap(strTableBytes).order(ByteOrder.LITTLE_ENDIAN).putInt(0, strTableBytes.size)

    val numSections = 2
    val hdrSize = 20
    val secHdrSize = 40
    val usedDataOff = hdrSize + numSections * secHdrSize
    val deadDataOff = usedDataOff + usedCode.size
    val deadRelocOff = deadDataOff + deadCode.size
    val symTableOff = deadRelocOff + 10 // 1 relocation entry
    val numSymbols = 3 // used_fn (slot 0), dead_fn (slot 1), _getdllprocaddr (slot 2)
    val strTableOff = symTableOff + numSymbols * 18
    val totalSize = strTableOff + strTableBytes.size

    val out = ByteArray(totalSize)
    val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
    bb.putShort(0, 0x8664.toShort()) // AMD64
    bb.putShort(2, numSections.toShort())
    bb.putInt(8, symTableOff)
    bb.putInt(12, numSymbols)
    bb.putShort(16, 0)

    fun writeSecHdr(idx: Int, nameOff: Int, rawSize: Int, rawPtr: Int, relPtr: Int, numRel: Int) {
        val base = hdrSize + idx * secHdrSize
        "/${nameOff}".toByteArray(Charsets.US_ASCII).forEachIndexed { i, b -> out[base + i] = b }
        bb.putInt(base + 16, rawSize)
        bb.putInt(base + 20, rawPtr)
        bb.putInt(base + 24, relPtr)
        bb.putShort(base + 32, numRel.toShort())
        bb.putInt(base + 36, 0x60500020) // CNT_CODE | MEM_EXECUTE | MEM_READ
    }

    writeSecHdr(0, usedSecNameOff, usedCode.size, usedDataOff, 0, 0)
    writeSecHdr(1, deadSecNameOff, deadCode.size, deadDataOff, deadRelocOff, 1)

    System.arraycopy(usedCode, 0, out, usedDataOff, usedCode.size)
    System.arraycopy(deadCode, 0, out, deadDataOff, deadCode.size)

    // Relocation at deadRelocOff: rva=1, symSlot=2 (_getdllprocaddr), type=4 (IMAGE_REL_AMD64_REL32)
    bb.putInt(deadRelocOff, 1)
    bb.putInt(deadRelocOff + 4, 2)
    bb.putShort(deadRelocOff + 8, 4)

    fun writeSym(slot: Int, shortName: String?, strOff: Int, secNum: Int, type: Int, storageClass: Int) {
        val base = symTableOff + slot * 18
        if (shortName != null) {
            shortName.toByteArray(Charsets.US_ASCII).forEachIndexed { i, b -> out[base + i] = b }
        } else {
            bb.putInt(base, 0)
            bb.putInt(base + 4, strOff)
        }
        bb.putInt(base + 8, 0)
        bb.putShort(base + 12, secNum.toShort())
        bb.putShort(base + 14, type.toShort())
        out[base + 16] = storageClass.toByte()
        out[base + 17] = 0
    }

    writeSym(0, "used_fn", 0, 1, 0x20, 2) // IMAGE_SYM_CLASS_EXTERNAL
    writeSym(1, "dead_fn", 0, 2, 0x20, 2)
    writeSym(2, null, deadTargetSymOff, 0, 0x20, 2) // external undefined

    System.arraycopy(strTableBytes, 0, out, strTableOff, strTableBytes.size)
    return out
}

private fun parseArArchiveMembers(archiveFile: File): List<Pair<String, ByteArray>> {
    val bytes = archiveFile.readBytes()
    val magic = "!<arch>\n".toByteArray(Charsets.US_ASCII)
    check(bytes.size >= magic.size && bytes.copyOfRange(0, magic.size).contentEquals(magic)) {
        "Expected ar archive header in '${archiveFile.absolutePath}'"
    }
    val members = mutableListOf<Pair<String, ByteArray>>()
    var offset = magic.size
    while (offset + 60 <= bytes.size) {
        val name = String(bytes, offset, 16, Charsets.US_ASCII).trim()
        val size = String(bytes, offset + 48, 10, Charsets.US_ASCII).trim().toInt()
        val payloadStart = offset + 60
        val payloadEnd = payloadStart + size
        members.add(name to bytes.copyOfRange(payloadStart, payloadEnd))
        offset = payloadEnd + (size and 1)
    }
    return members
}

private fun findInstalledKonanHome(): File? {
    val konanDir = File(System.getProperty("user.home"), ".konan")
    if (!konanDir.isDirectory) return null
    return konanDir.listFiles()
        ?.filter {
            it.isDirectory &&
                it.name.startsWith("kotlin-native-prebuilt-") &&
                File(it, "konan/lib/kotlin-native-compiler-embeddable.jar").isFile
        }
        ?.sortedByDescending { it.name }
        ?.firstOrNull()
}

@JestSuite
val nativeSharedLibraryLinkingSuite: JestSuiteNode = jestSuite("NativeSharedLibraryLinkingTest") {

    it("classifyKlibGroup and sharedLibraryFileName cover core backends dsl njs extensions tests and consumer modules", timeoutMs = 60_000L) {

        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("macos_arm64")).toBe(true)
        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("linux_x64")).toBe(true)
        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("linux_arm64")).toBe(true)
        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("mingw_x64")).toBe(true)
        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("ios_arm64")).toBe(false)
        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("ios_simulator_arm64")).toBe(false)
        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("android_arm64")).toBe(false)

        // Tier 0 klib & KNode core groups
        for (konanKlibName in listOf(
            "stdlib",
            "org.jetbrains.kotlinx:atomicfu",
            "org.jetbrains.kotlinx:atomicfu-cinterop-interop",
            "org.jetbrains.kotlinx:kotlinx-coroutines-core"
        )) {
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(konanKlibName, "macos_arm64", "macos")).toEqual("klib")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(konanKlibName, "linux_arm64", "gtk")).toEqual("klib")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(konanKlibName, "mingw_x64", "windows")).toEqual("klib")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(konanKlibName, "ios_arm64", "ios")).toBeNull()
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(konanKlibName, "android_arm64", "android")).toBeNull()
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(konanKlibName, "jvm", "swing")).toBeNull()
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(konanKlibName, "wasm_js", "web")).toBeNull()
        }
        for (knodeCoreName in listOf(
            "com.nexustools.knode:common",
            "com.nexustools.knode:system"
        )) {
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(knodeCoreName, "macos_arm64", "macos")).toEqual("knode")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(knodeCoreName, "linux_arm64", "gtk")).toEqual("knode")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(knodeCoreName, "mingw_x64", "windows")).toEqual("knode")
        }
        for (coreName in listOf(
            "com.nexustools.genericui:common",
            "com.nexustools.genericui:system"
        )) {
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(coreName, "macos_arm64", "macos")).toEqual("genericui")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(coreName, "linux_arm64", "gtk")).toEqual("genericui")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(coreName, "mingw_x64", "windows")).toEqual("genericui")
        }
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:apple", "macos_arm64", "macos")).toEqual("genericui")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:apple", "ios_arm64", "ios")).toBeNull()

        // Backends (strict GTK vs KDE separation on Linux; dual-backend Linux test uses genericui-linux)
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:desktop", "macos_arm64", "macos")).toEqual("genericui-macos")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:desktop", "mingw_x64", "windows")).toEqual("genericui-windows")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:desktop", "linux_x64", "gtk")).toEqual("genericui-gtk")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:desktop", "linux_arm64", "kde")).toEqual("genericui-kde")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:desktop", "linux_arm64", "linux")).toEqual("genericui-linux")

        // NJS + extensions + DSL submodules + tests
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.njs:njs", "macos_arm64", "macos")).toEqual("njs")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.media:media", "linux_x64", "gtk")).toEqual("genericui-ext-media")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.media:mediacontrols", "mingw_x64", "windows")).toEqual("genericui-ext-mediacontrols")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.graphics:canvas2d", "linux_arm64", "kde")).toEqual("genericui-ext-canvas2d")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.ui:dsl", "macos_arm64", "macos")).toEqual("genericui-ext-dsl")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.game.engine2d:dsl", "linux_x64", "gtk")).toEqual("genericui-ext-engine2d-dsl")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:tests", "mingw_x64", "windows")).toEqual("genericui-tests")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.knode.jest:core", "macos_arm64", "macos")).toEqual("knode-jest")

        // GenericUI cinterop companion klibs classify into their owning module group instead of cascading null
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:system-cinterop-linuxSecretAbi", "linux_arm64", "gtk")).toEqual("genericui")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:desktop-cinterop-kdeAbi", "linux_arm64", "kde")).toEqual("genericui-kde")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.media:media-cinterop-vlc", "macos_arm64", "macos")).toEqual("genericui-ext-media")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.ui:dsl-cinterop-test", "macos_arm64", "macos")).toEqual("genericui-ext-dsl")

        // Platform klibs and consumer/third-party klibs stay uncached/null
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("org.jetbrains.kotlin.native.platform.AppKit", "macos_arm64", "macos")).toBeNull()
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.example:episode-caster-receiver", "macos_arm64", "macos")).toBeNull()

        // File naming rules (no 'lib' prefix on Windows)
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("klib", "macos_arm64")).toEqual("libklib.dylib")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("klib", "linux_x64")).toEqual("libklib.so")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("klib", "mingw_x64")).toEqual("klib.dll")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui", "macos_arm64")).toEqual("libgenericui.dylib")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui-gtk", "linux_x64")).toEqual("libgenericui-gtk.so")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui-kde", "linux_arm64")).toEqual("libgenericui-kde.so")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui-linux", "linux_arm64")).toEqual("libgenericui-linux.so")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui", "mingw_x64")).toEqual("genericui.dll")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui-windows", "mingw_x64")).toEqual("genericui-windows.dll")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui-ext-media", "mingw_x64")).toEqual("genericui-ext-media.dll")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("njs", "mingw_x64")).toEqual("njs.dll")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui-tests", "mingw_x64")).toEqual("genericui-tests.dll")
        expect(GenericUiNativeSharedLibraryCatalog.cacheArtifactFileName("org.jetbrains.kotlinx:atomicfu", "mingw_x64")).toEqual("org.jetbrains.kotlinx_atomicfu-cache.dll")

    }


    it("readManifest unescapes properties and planSharedLibraries orders topologically with closed world check", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-klib-plan-test").toFile()
        try {
            val stdlib = writeFakeKlibDir(tempDir, "stdlib", "stdlib", emptyList())
            val atomicfu = writeFakeKlibDir(tempDir, "atomicfu", "org.jetbrains.kotlinx\\:atomicfu", listOf("stdlib"))
            val common = writeFakeKlibDir(tempDir, "common", "com.nexustools.genericui\\:common", listOf("stdlib", "org.jetbrains.kotlinx:atomicfu"))
            val desktop = writeFakeKlibDir(tempDir, "desktop", "com.nexustools.genericui\\:desktop", listOf("stdlib", "com.nexustools.genericui:common"))
            val media = writeFakeKlibDir(tempDir, "media", "com.nexustools.genericui.extensions.media\\:media", listOf("stdlib", "com.nexustools.genericui:common", "com.nexustools.genericui:desktop"))
            val consumer = writeFakeKlibDir(tempDir, "consumer", "com.example\\:app", listOf("stdlib", "com.nexustools.genericui.extensions.media:media"))

            val atomicInfo = GenericUiNativeSharedLibraryCatalog.readManifest(atomicfu, "linux_arm64")
            expect(atomicInfo).toBeNotNull(); if (atomicInfo == null) throw AssertionError("Expected atomicInfo to be non-null")
            expect(atomicInfo.uniqueName).toEqual("org.jetbrains.kotlinx:atomicfu")

            val plan = GenericUiNativeSharedLibraryCatalog.planSharedLibraries(
                libraryFiles = listOf(consumer, media, desktop, common, atomicfu, stdlib),
                konanTargetName = "linux_arm64",
                backendVariant = "kde"
            )
            expect(plan.groupsOrdered.map { it.groupId }).toEqual(listOf("klib", "genericui", "genericui-kde", "genericui-ext-media"))
            expect(plan.uncachedKlibs.map { it.uniqueName }).toEqual(listOf("com.example:app"))
            expect(plan.groupsOrdered.last().upstreamGroupIds).toEqual(listOf("klib", "genericui", "genericui-kde"))
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("planSharedLibraries keeps genericui and extensions cached when knode module cinterops are present", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-cinterop-plan-test").toFile()
        try {
            val stdlib = writeFakeKlibDir(tempDir, "stdlib", "stdlib", emptyList())
            val knodeCommon = writeFakeKlibDir(tempDir, "knode-common", "com.nexustools.knode\\:common", listOf("stdlib"))
            val knodeSystem = writeFakeKlibDir(tempDir, "knode-system", "com.nexustools.knode\\:system", listOf("stdlib", "com.nexustools.knode:common"))
            val knodeApple = writeFakeKlibDir(tempDir, "knode-apple", "com.nexustools.knode\\:apple", listOf("stdlib", "com.nexustools.knode:common", "com.nexustools.knode:system"))
            val knodeDesktop = writeFakeKlibDir(tempDir, "knode-desktop", "com.nexustools.knode\\:desktop", listOf("stdlib", "com.nexustools.knode:common", "com.nexustools.knode:system"))

            val fsCinterop = writeFakeKlibDir(tempDir, "fs-cinterop", "com.nexustools.knode.modules\\:fs-cinterop-fsevents", listOf("stdlib"))
            val osCinterop = writeFakeKlibDir(tempDir, "os-cinterop", "com.nexustools.knode.modules\\:os-cinterop-appleos", listOf("stdlib"))
            val tlsCinterop = writeFakeKlibDir(tempDir, "tls-cinterop", "com.nexustools.knode.modules\\:tls-cinterop-applenw", listOf("stdlib"))
            val ttyCinterop = writeFakeKlibDir(tempDir, "tty-cinterop", "com.nexustools.knode.modules\\:tty-cinterop-posixtty", listOf("stdlib"))
            val zlibCinterop = writeFakeKlibDir(tempDir, "zlib-cinterop", "com.nexustools.knode.modules\\:zlib-cinterop-applecompression", listOf("stdlib"))

            val fsMod = writeFakeKlibDir(tempDir, "fs", "com.nexustools.knode.modules\\:fs", listOf("stdlib", "com.nexustools.knode:common", "com.nexustools.knode.modules:fs-cinterop-fsevents"))
            val osMod = writeFakeKlibDir(tempDir, "os", "com.nexustools.knode.modules\\:os", listOf("stdlib", "com.nexustools.knode:common", "com.nexustools.knode.modules:os-cinterop-appleos"))
            val tlsMod = writeFakeKlibDir(tempDir, "tls", "com.nexustools.knode.modules\\:tls", listOf("stdlib", "com.nexustools.knode:common", "com.nexustools.knode.modules:tls-cinterop-applenw"))
            val ttyMod = writeFakeKlibDir(tempDir, "tty", "com.nexustools.knode.modules\\:tty", listOf("stdlib", "com.nexustools.knode:common", "com.nexustools.knode.modules:tty-cinterop-posixtty"))
            val zlibMod = writeFakeKlibDir(tempDir, "zlib", "com.nexustools.knode.modules\\:zlib", listOf("stdlib", "com.nexustools.knode:common", "com.nexustools.knode.modules:zlib-cinterop-applecompression"))

            val knodeDeps = listOf(
                "stdlib",
                "com.nexustools.knode:common",
                "com.nexustools.knode:system",
                "com.nexustools.knode:apple",
                "com.nexustools.knode:desktop",
                "com.nexustools.knode.modules:fs",
                "com.nexustools.knode.modules:os",
                "com.nexustools.knode.modules:tls",
                "com.nexustools.knode.modules:tty",
                "com.nexustools.knode.modules:zlib"
            )
            val guiCommon = writeFakeKlibDir(tempDir, "gui-common", "com.nexustools.genericui\\:common", knodeDeps)
            val guiSystem = writeFakeKlibDir(tempDir, "gui-system", "com.nexustools.genericui\\:system", knodeDeps + "com.nexustools.genericui:common")
            val guiApple = writeFakeKlibDir(tempDir, "gui-apple", "com.nexustools.genericui\\:apple", knodeDeps + listOf("com.nexustools.genericui:common", "com.nexustools.genericui:system"))
            val guiDesktop = writeFakeKlibDir(tempDir, "gui-desktop", "com.nexustools.genericui\\:desktop", knodeDeps + listOf("com.nexustools.genericui:common", "com.nexustools.genericui:system", "com.nexustools.genericui:apple"))
            val extMedia = writeFakeKlibDir(tempDir, "ext-media", "com.nexustools.genericui.extensions.media\\:media", listOf("stdlib", "com.nexustools.genericui:common", "com.nexustools.genericui:desktop"))
            val extOverlay = writeFakeKlibDir(tempDir, "ext-overlay", "com.nexustools.genericui.extensions.ui\\:overlay", listOf("stdlib", "com.nexustools.genericui:common", "com.nexustools.genericui:desktop"))
            val consumer = writeFakeKlibDir(tempDir, "consumer", "com.example\\:receiver", listOf("stdlib", "com.nexustools.genericui.extensions.media:media", "com.nexustools.genericui.extensions.ui:overlay"))

            val plan = GenericUiNativeSharedLibraryCatalog.planSharedLibraries(
                libraryFiles = listOf(
                    consumer,
                    extOverlay,
                    extMedia,
                    guiDesktop,
                    guiApple,
                    guiSystem,
                    guiCommon,
                    zlibMod,
                    ttyMod,
                    tlsMod,
                    osMod,
                    fsMod,
                    zlibCinterop,
                    ttyCinterop,
                    tlsCinterop,
                    osCinterop,
                    fsCinterop,
                    knodeDesktop,
                    knodeApple,
                    knodeSystem,
                    knodeCommon,
                    stdlib
                ),
                konanTargetName = "macos_arm64",
                backendVariant = "macos"
            )
            val groupIds = plan.groupsOrdered.map { it.groupId }.toSet()
            expect("genericui" in groupIds).toBe(true)
            expect("genericui-macos" in groupIds).toBe(true)
            expect("genericui-ext-media" in groupIds).toBe(true)
            expect("genericui-ext-overlay" in groupIds).toBe(true)
            expect(plan.uncachedKlibs.map { it.uniqueName }).toEqual(listOf("com.example:receiver"))
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("planSharedLibraries discovers reachable platform klibs and assigns them to dominating groups", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-platform-klib-test").toFile()
        try {
            val platformDir = File(tempDir, "platform/macos_arm64")
            writeFakeKlibDir(platformDir, "org.jetbrains.kotlin.native.platform.posix", "org.jetbrains.kotlin.native.platform.posix", listOf("stdlib"))
            writeFakeKlibDir(platformDir, "org.jetbrains.kotlin.native.platform.AppKit", "org.jetbrains.kotlin.native.platform.AppKit", listOf("stdlib", "org.jetbrains.kotlin.native.platform.posix"))
            writeFakeKlibDir(platformDir, "org.jetbrains.kotlin.native.platform.UnusedFramework", "org.jetbrains.kotlin.native.platform.UnusedFramework", listOf("stdlib"))

            val stdlib = writeFakeKlibDir(tempDir, "stdlib", "stdlib", emptyList())
            val common = writeFakeKlibDir(tempDir, "common", "com.nexustools.genericui\\:common", listOf("stdlib", "org.jetbrains.kotlin.native.platform.posix"))
            val desktop = writeFakeKlibDir(tempDir, "desktop", "com.nexustools.genericui\\:desktop", listOf("stdlib", "com.nexustools.genericui:common", "org.jetbrains.kotlin.native.platform.AppKit"))
            val consumer = writeFakeKlibDir(tempDir, "consumer", "com.example\\:app", listOf("stdlib", "com.nexustools.genericui:desktop", "org.jetbrains.kotlin.native.platform.UnusedFramework"))

            val plan = GenericUiNativeSharedLibraryCatalog.planSharedLibraries(
                libraryFiles = listOf(consumer, desktop, common, stdlib),
                konanTargetName = "macos_arm64",
                backendVariant = "macos",
                platformKlibsRootDir = platformDir
            )
            expect(plan.klibToGroupId["org.jetbrains.kotlin.native.platform.posix"]).toEqual("klib")
            expect(plan.klibToGroupId["org.jetbrains.kotlin.native.platform.AppKit"]).toEqual("genericui-macos")
            expect(plan.klibToGroupId["org.jetbrains.kotlin.native.platform.UnusedFramework"]).toBeNull()

            val klibNames = plan.groupsOrdered.first { it.groupId == "klib" }.klibs.map { it.uniqueName }
            expect(klibNames).toEqual(listOf("stdlib", "org.jetbrains.kotlin.native.platform.posix"))

            val coreNames = plan.groupsOrdered.first { it.groupId == "genericui" }.klibs.map { it.uniqueName }
            expect(coreNames).toEqual(listOf("com.nexustools.genericui:common"))

            val macNames = plan.groupsOrdered.first { it.groupId == "genericui-macos" }.klibs.map { it.uniqueName }
            expect(macNames).toEqual(listOf("org.jetbrains.kotlin.native.platform.AppKit", "com.nexustools.genericui:desktop"))
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("konan compiler shim produces verifiable CachedLibraries and TopLevelPhasesKt bytecode", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-shim-test").toFile()
        try {
            val syntheticKonanHome = createSyntheticKonanHomeFixture(tempDir)
            val konanHomesToVerify = listOfNotNull(syntheticKonanHome, findInstalledKonanHome())
            for ((idx, konanHome) in konanHomesToVerify.withIndex()) {
                val shimOutDir = File(tempDir, "shim-$idx")
                val shimJar = GenericUiKonanCompilerShim.ensureShimJar(konanHome, shimOutDir)
                expect(shimJar.isFile).toBe(true)
                ZipFile(shimJar).use { zip ->
                    expect(zip.getEntry("org/jetbrains/kotlin/backend/konan/CachedLibraries.class")).toBeNotNull()
                    expect(zip.getEntry("org/jetbrains/kotlin/backend/konan/CachedLibraries\$Companion.class")).toBeNotNull()
                    expect(zip.getEntry("org/jetbrains/kotlin/backend/konan/driver/phases/TopLevelPhasesKt.class")).toBeNotNull()
                    Unit
                }

                // Re-invocation reuses stamp cleanly.
                val mtimeBefore = shimJar.lastModified()
                val secondJar = GenericUiKonanCompilerShim.ensureShimJar(konanHome, shimOutDir)
                expect(secondJar.absolutePath).toEqual(shimJar.absolutePath)
                expect(secondJar.lastModified()).toEqual(mtimeBefore)

                val perFileShimJar = GenericUiKonanCompilerShim.ensurePerFileOptShimJar(konanHome, shimOutDir)
                expect(perFileShimJar.isFile).toBe(true)

                val embeddableJar = File(konanHome, "konan/lib/kotlin-native-compiler-embeddable.jar")
                URLClassLoader(
                    arrayOf(perFileShimJar.toURI().toURL(), shimJar.toURI().toURL(), embeddableJar.toURI().toURL()),
                    null
                ).use { loader ->
                    val cachedCls = Class.forName("org.jetbrains.kotlin.backend.konan.CachedLibraries", true, loader)
                    val companionCls = Class.forName("org.jetbrains.kotlin.backend.konan.CachedLibraries\$Companion", true, loader)
                    val phasesCls = Class.forName("org.jetbrains.kotlin.backend.konan.driver.phases.TopLevelPhasesKt", false, loader)
                    val propInlineCls = Class.forName(
                        "org.jetbrains.kotlin.backend.common.lower.optimizations.PropertyAccessorInlineLowering",
                        true,
                        loader
                    )
                    expect(cachedCls.declaredMethods.firstOrNull { it.name == "getHasDynamicCaches" }).toBeNotNull()
                    val companionInstance = cachedCls.getField("Companion").get(null)
                    val getCachedNameMethod = companionCls.getMethod("getCachedLibraryName", String::class.java)
                    expect(getCachedNameMethod.invoke(companionInstance, "org.jetbrains.kotlinx:atomicfu-cinterop-interop")).toEqual("org.jetbrains.kotlinx_atomicfu-cinterop-interop-cache")
                    expect(phasesCls).toBeNotNull()
                    expect(propInlineCls.declaredMethods.any { it.name == "isSafeToInline" }).toBe(true)
                    if (idx == 0) {
                        val lowering = propInlineCls.getDeclaredConstructor().newInstance()
                        val irPropCls = Class.forName("org.jetbrains.kotlin.ir.declarations.IrProperty", false, loader)
                        val isSafeMethod = propInlineCls.getMethod("isSafeToInline", irPropCls)
                        expect(isSafeMethod.invoke(lowering, null)).toEqual(false)
                    }
                    Unit
                }
            }
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("plugin wires native desktop shared libs tasks onto desktop KotlinNativeLink without affecting iOS frameworks", timeoutMs = 60_000L) {

        val projectDir = Files.createTempDirectory("genericui-plugin-shared-wiring").toFile()
        try {
            val mainFile = File(projectDir, "src/commonMain/kotlin/sample/MainApp.kt")
            mainFile.parentFile.mkdirs()
            mainFile.writeText(
                """
                package sample
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment

                @MainAppFragment
                class MainApp : Fragment() {
                    override fun onCreate() {}
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            val project = ProjectBuilder.builder()
                .withName("sample-shared-app")
                .withProjectDir(projectDir)
                .build()
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.application {
                baseName = "SampleSharedApp"
            }
            ext.backends {
                allNativeDesktop()
                ios()
            }
            (project as org.gradle.api.internal.project.ProjectInternal).evaluate()

            val macLink = project.tasks.getByName("linkDebugExecutableMacosArm64") as KotlinNativeLink
            val gtkLink = project.tasks.getByName("linkGtkDebugExecutableLinuxX64") as KotlinNativeLink
            val kdeLink = project.tasks.getByName("linkKdeDebugExecutableLinuxX64") as KotlinNativeLink
            val winLink = project.tasks.getByName("linkDebugExecutableMingwX64") as KotlinNativeLink
            val testLink = project.tasks.getByName("linkDebugTestMacosArm64") as KotlinNativeLink
            val iosFrameworkLink = project.tasks.getByName("linkDebugFrameworkIosArm64") as KotlinNativeLink

            val macSharedTask = project.tasks.getByName("buildGenericUiSharedLibsForLinkDebugExecutableMacosArm64") as GenericUiBuildNativeSharedLibsTask
            val gtkSharedTask = project.tasks.getByName("buildGenericUiSharedLibsForLinkGtkDebugExecutableLinuxX64") as GenericUiBuildNativeSharedLibsTask
            val kdeSharedTask = project.tasks.getByName("buildGenericUiSharedLibsForLinkKdeDebugExecutableLinuxX64") as GenericUiBuildNativeSharedLibsTask
            val winSharedTask = project.tasks.getByName("buildGenericUiSharedLibsForLinkDebugExecutableMingwX64") as GenericUiBuildNativeSharedLibsTask
            val testSharedTask = project.tasks.getByName("buildGenericUiSharedLibsForLinkDebugTestMacosArm64") as GenericUiBuildNativeSharedLibsTask
            val linuxTestSharedTask = project.tasks.getByName("buildGenericUiSharedLibsForLinkDebugTestLinuxX64") as GenericUiBuildNativeSharedLibsTask

            expect(macSharedTask.backendVariant.get()).toEqual("macos")
            expect(gtkSharedTask.backendVariant.get()).toEqual("gtk")
            expect(kdeSharedTask.backendVariant.get()).toEqual("kde")
            expect(winSharedTask.backendVariant.get()).toEqual("windows")
            expect(testSharedTask.backendVariant.get()).toEqual("macos")
            expect(linuxTestSharedTask.backendVariant.get()).toEqual("linux")

            expect(macSharedTask in macLink.taskDependencies.getDependencies(macLink)).toBe(true)
            expect(gtkSharedTask in gtkLink.taskDependencies.getDependencies(gtkLink)).toBe(true)
            expect(kdeSharedTask in kdeLink.taskDependencies.getDependencies(kdeLink)).toBe(true)
            expect(winSharedTask in winLink.taskDependencies.getDependencies(winLink)).toBe(true)
            expect(testSharedTask in testLink.taskDependencies.getDependencies(testLink)).toBe(true)

            // iOS framework stays integrated with the app package (no shared lib build task created).
            expect(project.tasks.findByName("buildGenericUiSharedLibsForLinkDebugFrameworkIosArm64")).toBeNull()
            expect(iosFrameworkLink.taskDependencies.getDependencies(iosFrameworkLink).none {
                it is GenericUiBuildNativeSharedLibsTask
            }).toBe(true)

            // Single-backend KDE-only project resolves Linux TEST variant to "kde".
            val kdeOnlyProject = ProjectBuilder.builder()
                .withName("sample-kde-only-app")
                .withProjectDir(projectDir)
                .build()
            kdeOnlyProject.pluginManager.apply("com.nexustools.genericui")
            val kdeOnlyExt = kdeOnlyProject.extensions.getByType(GenericUiExtension::class.java)
            kdeOnlyExt.application {
                baseName = "SampleKdeOnlyApp"
            }
            kdeOnlyExt.backends {
                kde()
            }
            (kdeOnlyProject as org.gradle.api.internal.project.ProjectInternal).evaluate()
            val kdeOnlyTestTask = kdeOnlyProject.tasks.getByName("buildGenericUiSharedLibsForLinkDebugTestLinuxX64") as GenericUiBuildNativeSharedLibsTask
            expect(kdeOnlyTestTask.backendVariant.get()).toEqual("kde")
        } finally {
            projectDir.deleteRecursively()
        }

    }


    it("linux shared library symbol isolation enforces strict gtk vs kde separation", timeoutMs = 60_000L) {

        expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:desktop", "kde")).toEqual("com.nexustools.genericui.gtk")
        expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:desktop", "gtk")).toEqual("com.nexustools.genericui.kde")
        expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:tests", "kde")).toEqual("com.nexustools.genericui.tests.gtk")
        expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:tests", "gtk")).toEqual("com.nexustools.genericui.tests.kde")

        val tempDir = Files.createTempDirectory("genericui-linux-isolation-test").toFile()
        try {
            val cleanGtkSo = File(tempDir, "libgenericui-gtk.so").apply {
                writeBytes(
                    buildMinimalElf64SharedObject(
                        listOf("kfun:com.nexustools.genericui.gtk.GtkLauncher#launch(){}")
                    )
                )
            }
            GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                groupId = "genericui-gtk",
                backendVariant = "gtk",
                isLinuxSingleBackendVariant = true,
                soFile = cleanGtkSo
            )

            val leakedKdeInGtkSo = File(tempDir, "libgenericui-gtk-leaked.so").apply {
                writeBytes(
                    buildMinimalElf64SharedObject(
                        listOf(
                            "kfun:com.nexustools.genericui.gtk.GtkLauncher#launch(){}",
                            "kfun:com.nexustools.genericui.kde.KdeLauncher#launch(){}"
                        )
                    )
                )
            }
            val gtkFail = (run { var caughtFailure1: GradleException? = null; try { GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                    groupId = "genericui-gtk",
                    backendVariant = "gtk",
                    isLinuxSingleBackendVariant = true,
                    soFile = leakedKdeInGtkSo
                ) } catch (t: GradleException) { caughtFailure1 = t }; expect(caughtFailure1).toBeNotNull(); caughtFailure1!! })
            expect(gtkFail.message.orEmpty().contains("com.nexustools.genericui.kde")).toBe(true)

            val cleanKdeSo = File(tempDir, "libgenericui-kde.so").apply {
                writeBytes(
                    buildMinimalElf64SharedObject(
                        listOf("kfun:com.nexustools.genericui.kde.KdeLauncher#launch(){}")
                    )
                )
            }
            GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                groupId = "genericui-kde",
                backendVariant = "kde",
                isLinuxSingleBackendVariant = true,
                soFile = cleanKdeSo
            )

            val leakedGtkInKdeSo = File(tempDir, "libgenericui-kde-leaked.so").apply {
                writeBytes(
                    buildMinimalElf64SharedObject(
                        listOf(
                            "kfun:com.nexustools.genericui.kde.KdeLauncher#launch(){}",
                            "kfun:com.nexustools.genericui.gtk.GtkLauncher#launch(){}"
                        )
                    )
                )
            }
            val kdeFail = (run { var caughtFailure2: GradleException? = null; try { GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                    groupId = "genericui-kde",
                    backendVariant = "kde",
                    isLinuxSingleBackendVariant = true,
                    soFile = leakedGtkInKdeSo
                ) } catch (t: GradleException) { caughtFailure2 = t }; expect(caughtFailure2).toBeNotNull(); caughtFailure2!! })
            expect(kdeFail.message.orEmpty().contains("com.nexustools.genericui.gtk")).toBe(true)

            val cleanKdeTestsSo = File(tempDir, "libgenericui-tests-kde.so").apply {
                writeBytes(
                    buildMinimalElf64SharedObject(
                        listOf("kfun:com.nexustools.genericui.tests.kde.KdeJestElectricBootstrap#installIfEnabled(){}")
                    )
                )
            }
            GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                groupId = GenericUiNativeSharedLibraryCatalog.TESTS_GROUP_ID,
                backendVariant = "kde",
                isLinuxSingleBackendVariant = true,
                soFile = cleanKdeTestsSo
            )

            val leakedGtkTestsInKdeSo = File(tempDir, "libgenericui-tests-kde-leaked.so").apply {
                writeBytes(
                    buildMinimalElf64SharedObject(
                        listOf(
                            "kfun:com.nexustools.genericui.tests.kde.KdeJestElectricBootstrap#installIfEnabled(){}",
                            "kfun:com.nexustools.genericui.tests.gtk.GtkJestElectricBootstrap#installIfEnabled(){}"
                        )
                    )
                )
            }
            val testsFail = (run { var caughtFailure3: GradleException? = null; try { GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                    groupId = GenericUiNativeSharedLibraryCatalog.TESTS_GROUP_ID,
                    backendVariant = "kde",
                    isLinuxSingleBackendVariant = true,
                    soFile = leakedGtkTestsInKdeSo
                ) } catch (t: GradleException) { caughtFailure3 = t }; expect(caughtFailure3).toBeNotNull(); caughtFailure3!! })
            expect(testsFail.message.orEmpty().contains("com.nexustools.genericui.tests.gtk")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("copyFilteredDirectoryContents preserves VLC symlinks and replaces pre-existing duplicate regular files", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-vlc-symlink-copy").toFile()
        try {
            val srcDir = File(tempDir, "src").apply { mkdirs() }
            val dstDir = File(tempDir, "dst").apply { mkdirs() }

            val libVlcVersioned = File(srcDir, "libvlc.5.dylib")
            val libVlcCoreVersioned = File(srcDir, "libvlccore.9.dylib")
            libVlcVersioned.writeBytes("LIBVLC_5_BINARY".encodeToByteArray())
            libVlcCoreVersioned.writeBytes("LIBVLCCORE_9_BINARY".encodeToByteArray())

            val symlinksSupported = try {
                Files.createSymbolicLink(File(srcDir, "libvlc.dylib").toPath(), Paths.get("libvlc.5.dylib"))
                Files.createSymbolicLink(File(srcDir, "libvlccore.dylib").toPath(), Paths.get("libvlccore.9.dylib"))
                true
            } catch (_: Throwable) {
                false
            }

            // Seed destination with stale dereferenced duplicate regular files
            File(dstDir, "libvlc.5.dylib").writeBytes("STALE_5".encodeToByteArray())
            File(dstDir, "libvlc.dylib").writeBytes("STALE_DUPLICATE_VLC".encodeToByteArray())
            File(dstDir, "libvlccore.9.dylib").writeBytes("STALE_9".encodeToByteArray())
            File(dstDir, "libvlccore.dylib").writeBytes("STALE_DUPLICATE_CORE".encodeToByteArray())

            GenericUiMultiplatformConfigurator.copyFilteredDirectoryContents(
                sourceDir = srcDir,
                targetDir = dstDir,
                setExecutableOnBinaries = true
            )

            val dstVlc5 = File(dstDir, "libvlc.5.dylib").toPath()
            val dstVlc = File(dstDir, "libvlc.dylib").toPath()
            val dstCore9 = File(dstDir, "libvlccore.9.dylib").toPath()
            val dstCore = File(dstDir, "libvlccore.dylib").toPath()

            expect(Files.isSymbolicLink(dstVlc5)).toBe(false)
            expect(Files.isRegularFile(dstVlc5, LinkOption.NOFOLLOW_LINKS)).toBe(true)
            expect(dstVlc5.toFile().readText()).toEqual("LIBVLC_5_BINARY")

            expect(Files.isSymbolicLink(dstCore9)).toBe(false)
            expect(Files.isRegularFile(dstCore9, LinkOption.NOFOLLOW_LINKS)).toBe(true)
            expect(dstCore9.toFile().readText()).toEqual("LIBVLCCORE_9_BINARY")

            if (symlinksSupported) {
                expect(Files.isSymbolicLink(dstVlc)).toBe(true)
                expect(Files.readSymbolicLink(dstVlc)).toEqual(Paths.get("libvlc.5.dylib"))
                expect(dstVlc.toFile().readText()).toEqual("LIBVLC_5_BINARY")

                expect(Files.isSymbolicLink(dstCore)).toBe(true)
                expect(Files.readSymbolicLink(dstCore)).toEqual(Paths.get("libvlccore.9.dylib"))
                expect(dstCore.toFile().readText()).toEqual("LIBVLCCORE_9_BINARY")
            } else {
                var fallbackUsed = false
                GenericUiSymlinkPreservingCopy.createOrUpdateSymlinkOrFallback(
                    dstLink = dstVlc.toFile(),
                    targetPath = Paths.get("libvlc.5.dylib")
                ) {
                    fallbackUsed = true
                    GenericUiSymlinkPreservingCopy.copyRegularFileNoFollowDst(libVlcVersioned, dstVlc.toFile(), true)
                }
                expect(fallbackUsed).toBe(true)
                expect(dstVlc.toFile().readText()).toEqual("LIBVLC_5_BINARY")
            }
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("copyFilteredDirectoryContents preserves macOS framework symlinks without duplicating Versions and excludes symlinks from codesign targets", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-framework-symlink-copy").toFile()
        try {
            val srcFrameworksRoot = File(tempDir, "srcFrameworks").apply { mkdirs() }
            val dstFrameworksRoot = File(tempDir, "dstFrameworks").apply { mkdirs() }

            val srcFw = File(srcFrameworksRoot, "SampleKit.framework")
            val versionABin = File(srcFw, "Versions/A/SampleKit")
            val versionAResPlist = File(srcFw, "Versions/A/Resources/Info.plist")
            val versionALib = File(srcFw, "Versions/A/Libraries/libhelper.dylib")
            versionABin.parentFile.mkdirs()
            versionAResPlist.parentFile.mkdirs()
            versionALib.parentFile.mkdirs()
            versionABin.writeBytes("SAMPLEKIT_BIN".encodeToByteArray())
            versionAResPlist.writeText("<plist/>")
            versionALib.writeBytes("HELPER_DYLIB".encodeToByteArray())

            val symlinksSupported = try {
                Files.createSymbolicLink(File(srcFw, "Versions/Current").toPath(), Paths.get("A"))
                Files.createSymbolicLink(File(srcFw, "SampleKit").toPath(), Paths.get("Versions/Current/SampleKit"))
                Files.createSymbolicLink(File(srcFw, "Resources").toPath(), Paths.get("Versions/Current/Resources"))
                Files.createSymbolicLink(
                    File(srcFw, "Versions/A/Libraries/libhelper.1.dylib").toPath(),
                    Paths.get("libhelper.dylib")
                )
                true
            } catch (_: Throwable) {
                false
            }

            GenericUiMultiplatformConfigurator.copyFilteredDirectoryContents(
                sourceDir = srcFrameworksRoot,
                targetDir = dstFrameworksRoot,
                setExecutableOnBinaries = true
            )

            val dstFw = File(dstFrameworksRoot, "SampleKit.framework")
            val dstNestedReal = File(dstFw, "Versions/A/Libraries/libhelper.dylib").toPath()
            val dstVersionAPlist = File(dstFw, "Versions/A/Resources/Info.plist").toPath()

            expect(Files.isSymbolicLink(dstNestedReal)).toBe(false)
            expect(Files.isSymbolicLink(dstVersionAPlist)).toBe(false)
            expect(dstNestedReal.toFile().readText()).toEqual("HELPER_DYLIB")
            expect(dstVersionAPlist.toFile().readText()).toEqual("<plist/>")

            if (symlinksSupported) {
                val dstCurrent = File(dstFw, "Versions/Current").toPath()
                val dstTopBin = File(dstFw, "SampleKit").toPath()
                val dstTopResources = File(dstFw, "Resources").toPath()
                val dstNestedLink = File(dstFw, "Versions/A/Libraries/libhelper.1.dylib").toPath()

                expect(Files.isSymbolicLink(dstCurrent)).toBe(true)
                expect(Files.readSymbolicLink(dstCurrent)).toEqual(Paths.get("A"))

                expect(Files.isSymbolicLink(dstTopBin)).toBe(true)
                expect(Files.readSymbolicLink(dstTopBin)).toEqual(Paths.get("Versions/Current/SampleKit"))

                expect(Files.isSymbolicLink(dstTopResources)).toBe(true)
                expect(Files.readSymbolicLink(dstTopResources)).toEqual(Paths.get("Versions/Current/Resources"))
                expect(File(dstFw, "Resources/Info.plist").readText()).toEqual("<plist/>")

                expect(Files.isSymbolicLink(dstNestedLink)).toBe(true)
                expect(Files.readSymbolicLink(dstNestedLink)).toEqual(Paths.get("libhelper.dylib"))
            }

            val (regularBinaries, frameworkBundles) =
                GenericUiSymlinkPreservingCopy.collectMacCodeSignTargets(dstFrameworksRoot)
            expect(regularBinaries.map { it.absolutePath }).toEqual(listOf(dstNestedReal.toFile().absolutePath))
            expect(frameworkBundles.map { it.absolutePath }).toEqual(listOf(dstFw.absolutePath))
            expect(regularBinaries.none { Files.isSymbolicLink(it.toPath()) }).toBe(true)
            expect(frameworkBundles.none { Files.isSymbolicLink(it.toPath()) }).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("copyDirectoryContentsPreservingSymlinks deduplicates external multi-alias symlinks to a single binary plus relative symlink", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-external-alias-symlink").toFile()
        try {
            val cellarDir = File(tempDir, "cellar").apply { mkdirs() }
            val optDir = File(tempDir, "opt").apply { mkdirs() }
            val outDir = File(tempDir, "out").apply { mkdirs() }

            val cellarVersioned = File(cellarDir, "libfoo.1.dylib")
            cellarVersioned.writeBytes("LIBFOO_REAL_BYTES".encodeToByteArray())

            val symlinksSupported = try {
                Files.createSymbolicLink(File(cellarDir, "libfoo.dylib").toPath(), Paths.get("libfoo.1.dylib"))
                Files.createSymbolicLink(File(optDir, "libfoo.1.dylib").toPath(), Paths.get("../cellar/libfoo.1.dylib"))
                Files.createSymbolicLink(File(optDir, "libfoo.dylib").toPath(), Paths.get("../cellar/libfoo.dylib"))
                true
            } catch (_: Throwable) {
                false
            }

            if (symlinksSupported) {
                GenericUiSymlinkPreservingCopy.copyDirectoryContentsPreservingSymlinks(
                    sourceDir = optDir,
                    targetDir = outDir,
                    sourceRoot = optDir,
                    setExecutableOnBinaries = true
                )

                val outVersioned = File(outDir, "libfoo.1.dylib").toPath()
                val outAlias = File(outDir, "libfoo.dylib").toPath()

                expect(Files.isSymbolicLink(outVersioned)).toBe(false)
                expect(Files.isRegularFile(outVersioned, LinkOption.NOFOLLOW_LINKS)).toBe(true)
                expect(outVersioned.toFile().readText()).toEqual("LIBFOO_REAL_BYTES")

                expect(Files.isSymbolicLink(outAlias)).toBe(true)
                expect(Files.readSymbolicLink(outAlias)).toEqual(Paths.get("libfoo.1.dylib"))
                expect(outAlias.toFile().readText()).toEqual("LIBFOO_REAL_BYTES")
            } else {
                File(cellarDir, "libgenericui.a").writeBytes("EXCLUDED_STATIC".encodeToByteArray())
                GenericUiSymlinkPreservingCopy.copyDirectoryContentsPreservingSymlinks(
                    sourceDir = cellarDir,
                    targetDir = outDir,
                    sourceRoot = cellarDir,
                    setExecutableOnBinaries = true,
                    entryFilter = { !it.name.endsWith(".a") }
                )
                val outVersioned = File(outDir, "libfoo.1.dylib")
                expect(outVersioned.isFile).toBe(true)
                expect(outVersioned.readText()).toEqual("LIBFOO_REAL_BYTES")
                expect(File(outDir, "libgenericui.a").exists()).toBe(false)
            }
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("windows coff partitioner isolates dead MinGW imports so linked DLL loads cleanly", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-coff-partition-test").toFile()
        try {
            val syntheticObj = File(tempDir, "synthetic_monolith.o").apply {
                writeBytes(buildTwoComponentCoffObject())
            }
            val (secCount, symCount) = WindowsCoffObjectPartitioner.inspectCoffHeader(
                syntheticObj.readBytes(),
                syntheticObj.name
            )
            expect(secCount).toEqual(2)
            expect(symCount).toEqual(3)

            val osName = System.getProperty("os.name").orEmpty().lowercase()
            val isWindows = osName.contains("win")
            val konanHome = findInstalledKonanHome()
            val konanDataDir = System.getenv("KONAN_DATA_DIR")?.takeIf { it.isNotBlank() }?.let { File(it) }
                ?: File(System.getProperty("user.home"), ".konan")
            val depsDir = File(konanDataDir, "dependencies")
            val llvmDir = depsDir.listFiles()
                ?.firstOrNull { it.isDirectory && File(it, "bin/clang.exe").isFile && File(it, "bin/ld.lld.exe").isFile }
            val sysRoot = File(depsDir, "msys2-mingw-w64-x86_64-2")
            val hasFullNativeToolchain = isWindows && konanHome != null && llvmDir != null && sysRoot.isDirectory

            val arRunner = if (hasFullNativeToolchain) {
                File(llvmDir!!, "bin/llvm-ar.exe")
            } else if (isWindows) {
                File(tempDir, "mock-llvm-ar.bat").apply {
                    writeText("@echo off\r\nif not \"%~1\"==\"s\" exit /b 2\r\nif not exist \"%~2\" exit /b 3\r\nexit /b 0\r\n")
                }
            } else {
                File(tempDir, "mock-llvm-ar.sh").apply {
                    writeText("#!/bin/sh\n[ \"$1\" = \"s\" ] && [ -f \"$2\" ]\n")
                    setExecutable(true, false)
                }
            }

            val syntheticArchive = File(tempDir, "libsynthetic_partitioned.a")
            WindowsCoffObjectPartitioner.partitionObjectsIntoArchive(
                objectFiles = listOf(syntheticObj),
                llvmArExecutable = arRunner,
                targetArchive = syntheticArchive
            )
            expect(syntheticArchive.isFile && syntheticArchive.length() > 0L).toBe(true)

            val members = parseArArchiveMembers(syntheticArchive)
            val coffMembers = members.filter { (name, _) -> name.endsWith(".o/") || name.endsWith(".o") }
            expect(coffMembers.size).toEqual(2)
            val memberTexts = coffMembers.map { (_, bytes) -> String(bytes, Charsets.ISO_8859_1) }
            val usedMember = memberTexts.firstOrNull { "used_fn" in it }
            val deadMember = memberTexts.firstOrNull { "dead_fn" in it }
            expect(usedMember).toBeNotNull()
            expect(deadMember).toBeNotNull()
            expect("_getdllprocaddr" in usedMember!!).toBe(false)
            expect("dead_fn" in usedMember).toBe(false)
            expect("_getdllprocaddr" in deadMember!!).toBe(true)
            expect("used_fn" in deadMember).toBe(false)

            if (hasFullNativeToolchain) {
                val clangExe = File(llvmDir!!, "bin/clang.exe")
                val llvmArExe = File(llvmDir, "bin/llvm-ar.exe")
                val ldLldExe = File(llvmDir, "bin/ld.lld.exe")

                val libSrc = File(tempDir, "lib_monolith.c").apply {
                    writeText(
                        """
                        extern int _getdllprocaddr(void);
                        int used_fn(void) { return 7; }
                        int dead_fn(void) { return _getdllprocaddr(); }
                        """.trimIndent(),
                        Charsets.UTF_8
                    )
                }
                val callerSrc = File(tempDir, "caller.c").apply {
                    writeText(
                        """
                        extern int used_fn(void);
                        __declspec(dllexport) int caller_entry(void) { return used_fn(); }
                        """.trimIndent(),
                        Charsets.UTF_8
                    )
                }
                val libObj = File(tempDir, "lib_monolith.o")
                val callerObj = File(tempDir, "caller.o")
                val archive = File(tempDir, "libpartitioned.a")
                val outDll = File(tempDir, "partition_probe.dll")

                fun runTool(args: List<String>) {
                    val proc = ProcessBuilder(args).redirectErrorStream(true).start()
                    proc.inputStream.bufferedReader().readText()
                    expect(proc.waitFor()).toEqual(0)
                }

                runTool(
                    listOf(
                        clangExe.absolutePath,
                        "-target", "x86_64-pc-windows-gnu",
                        "-ffunction-sections", "-fdata-sections",
                        "-c", libSrc.absolutePath,
                        "-o", libObj.absolutePath
                    )
                )
                runTool(
                    listOf(
                        clangExe.absolutePath,
                        "-target", "x86_64-pc-windows-gnu",
                        "-ffunction-sections", "-fdata-sections",
                        "-c", callerSrc.absolutePath,
                        "-o", callerObj.absolutePath
                    )
                )

                WindowsCoffObjectPartitioner.partitionObjectsIntoArchive(
                    objectFiles = listOf(libObj),
                    llvmArExecutable = llvmArExe,
                    targetArchive = archive
                )
                expect(archive.isFile && archive.length() > 0L).toBe(true)

                runTool(
                    listOf(
                        clangExe.absolutePath,
                        "--sysroot", sysRoot.absolutePath,
                        "-target", "x86_64-pc-windows-gnu",
                        "-shared",
                        "-fuse-ld=${ldLldExe.absolutePath}",
                        "-Wl,--gc-sections",
                        "-o", outDll.absolutePath,
                        callerObj.absolutePath,
                        archive.absolutePath,
                        "-lmsvcrt"
                    )
                )
                expect(outDll.isFile && outDll.length() > 0L).toBe(true)

                // Fails immediately with UnsatisfiedLinkError if _getdllprocaddr was pulled into msvcrt imports.
                System.load(outDll.absolutePath)
            }
        } finally {
            try {
                tempDir.deleteRecursively()
            } catch (_: Throwable) {
            }
        }

    }
}
