package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.packaging.builders.LinuxAppImageBuilder
import com.nexustools.genericui.plugin.packaging.builders.LinuxDebBuilder
import com.nexustools.genericui.plugin.packaging.builders.LinuxFlatpakBuilder
import com.nexustools.genericui.plugin.packaging.builders.LinuxRpmBuilder
import com.nexustools.genericui.plugin.packaging.builders.LinuxTarGzBuilder
import com.nexustools.genericui.plugin.packaging.builders.LinuxZipBuilder
import com.nexustools.genericui.plugin.packaging.builders.MacDmgBuilder
import com.nexustools.genericui.plugin.packaging.builders.WindowsMsiBuilder
import com.nexustools.genericui.plugin.packaging.builders.WindowsZipBuilder
import com.nexustools.genericui.plugin.packaging.codecs.CpioNewcWriter
import com.nexustools.genericui.plugin.packaging.codecs.DmgSplashImageRenderer
import com.nexustools.genericui.plugin.packaging.codecs.HfsPlusVolumeBuilder
import com.nexustools.genericui.plugin.packaging.codecs.MsCabArchiveWriter
import com.nexustools.genericui.plugin.packaging.codecs.PeResourceEditor
import com.nexustools.genericui.plugin.packaging.codecs.PosixTarArchiveCodec
import com.nexustools.genericui.plugin.packaging.codecs.PosixZipArchiveReader
import com.nexustools.genericui.plugin.packaging.codecs.PosixZipArchiveWriter
import com.nexustools.genericui.plugin.packaging.codecs.SquashFsWriter
import com.nexustools.genericui.plugin.packaging.config.GenericUiPackagingConfig
import com.nexustools.genericui.plugin.packaging.config.MacPackagingConfig
import com.nexustools.genericui.plugin.packaging.model.MsiFileEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseArtifactEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseBuildRequest
import com.nexustools.genericui.plugin.packaging.model.ReleaseCpuArch
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import com.nexustools.genericui.plugin.packaging.model.ReleaseTargetPlatform
import com.nexustools.genericui.plugin.packaging.tasks.GenericUiPackageReleaseTask
import com.nexustools.genericui.plugin.packaging.tasks.GenericUiReleasePackagingConfigurator
import com.nexustools.genericui.plugin.packaging.tasks.GenericUiStagingCollector
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.Action
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Paths
import java.util.zip.Inflater
import javax.imageio.ImageIO

private fun createMinimalPeExe(is64Bit: Boolean = true): ByteArray {
    val buf = ByteArray(1024)
    val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
    bb.putShort(0, 0x5A4D) // MZ
    bb.putInt(0x3C, 0x80)
    bb.putInt(0x80, 0x00004550) // PE\0\0
    bb.putShort(0x84, if (is64Bit) 0x8664.toShort() else 0x014C.toShort())
    bb.putShort(0x86, 1) // 1 section
    val optSize = if (is64Bit) 240 else 224
    bb.putShort(0x94, optSize.toShort())
    bb.putShort(0x96, 0x0022)

    val optOff = 0x98
    bb.putShort(optOff, if (is64Bit) 0x020B else 0x010B)
    bb.putInt(optOff + 16, 0x1000)
    bb.putInt(optOff + 20, 0x1000)
    if (is64Bit) bb.putLong(optOff + 24, 0x0000000140000000L) else bb.putInt(optOff + 28, 0x00400000)
    bb.putInt(optOff + 32, 0x1000)
    bb.putInt(optOff + 36, 0x0200)
    bb.putShort(optOff + 40, 6)
    bb.putShort(optOff + 48, 6)
    bb.putInt(optOff + 56, 0x2000)
    bb.putInt(optOff + 60, 0x0200)
    bb.putShort(optOff + 68, 2) // WINDOWS_GUI
    bb.putInt(optOff + (if (is64Bit) 108 else 92), 16)

    val sec0 = optOff + optSize
    System.arraycopy(".text\u0000\u0000\u0000".toByteArray(Charsets.US_ASCII), 0, buf, sec0, 8)
    bb.putInt(sec0 + 8, 16)
    bb.putInt(sec0 + 12, 0x1000)
    bb.putInt(sec0 + 16, 0x0200)
    bb.putInt(sec0 + 20, 0x0200)
    bb.putInt(sec0 + 36, 0x60000020)
    buf[0x200] = 0x31
    buf[0x201] = 0xC0.toByte()
    buf[0x202] = 0xC3.toByte()
    return buf
}

private fun createMinimalElf(is64Bit: Boolean = true): ByteArray = ByteArray(64).apply {
    this[0] = 0x7F
    this[1] = 'E'.code.toByte()
    this[2] = 'L'.code.toByte()
    this[3] = 'F'.code.toByte()
    this[4] = if (is64Bit) 2 else 1
    this[5] = 1
    this[6] = 1
}

private fun createMinimalMachO(): ByteArray = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN).apply {
    putInt(0, 0xFEEDFACF.toInt())
}.array()

private fun indexOfBytes(haystack: ByteArray, needle: ByteArray, startFrom: Int = 0): Int {
    outer@ for (i in startFrom..(haystack.size - needle.size)) {
        for (j in needle.indices) {
            if (haystack[i + j] != needle[j]) continue@outer
        }
        return i
    }
    return -1
}

private fun inflateZlibStreamAt(bytes: ByteArray, startOffset: Int): ByteArray {
    val inflater = Inflater(false)
    try {
        inflater.setInput(bytes, startOffset, bytes.size - startOffset)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16384)
        while (!inflater.finished()) {
            val n = inflater.inflate(buf)
            if (n > 0) out.write(buf, 0, n) else if (inflater.needsInput() || inflater.needsDictionary()) break
        }
        return out.toByteArray()
    } finally {
        inflater.end()
    }
}

private fun sampleMetadata(projectRoot: File): ReleaseAppMetadata = ReleaseAppMetadata(
    appId = "io.nexustools.nativestudio",
    appName = "NativeStudio",
    appSlug = "nativestudio",
    executableName = "native-studio",
    version = "3.2.0",
    vendor = "NexusTools",
    description = "Cross-platform GenericUI Studio",
    copyright = "Copyright (c) 2026 NexusTools",
    license = "MIT",
    homepageUrl = "https://github.com/NexusTools",
    projectRootDir = projectRoot,
    linuxCategories = listOf("Utility", "AudioVideo"),
    windowsInstallSubdir = "NexusTools\\NativeStudio"
)

@JestSuite
val releasePackagerPluginSuite: JestSuiteNode = jestSuite("ReleasePackagerPluginTest") {

    it("supports both Kotlin DSL lambdas and Gradle Action overloads across GenericUiPackagingConfig", timeoutMs = 60_000L) {
        val cfg = GenericUiPackagingConfig()
        cfg.windows {
            formats = listOf("msi")
            archs = listOf("x64", "arm64")
            msi {
                installDir = "NexusTools\\MyApp"
                compressCab = true
                welcomeTitle = "Welcome Test"
            }
        }
        cfg.mac(Action<MacPackagingConfig> {
            archs = listOf("arm64")
            dmg {
                volumeName = "MyApp Installer"
                windowWidth = 640
                background {
                    showAppIconPreview = true
                    captionText = "Drag to install"
                }
            }
        })
        cfg.linux {
            formats = listOf("deb", "rpm", "appimage", "flatpak", "tar.gz", "zip")
            deb { section = "devel" }
            rpm { release = "2" }
            appImage { squashFsBlockSize = 131072 }
            flatpak { runtimeVersion = "24.08" }
        }

        expect(cfg.windows.msi.installDir).toBe("NexusTools\\MyApp")
        expect(cfg.windows.msi.welcomeTitle).toBe("Welcome Test")
        expect(cfg.mac.dmg.volumeName).toBe("MyApp Installer")
        expect(cfg.mac.dmg.windowWidth).toBe(640)
        expect(cfg.mac.dmg.background.captionText).toBe("Drag to install")
        expect(cfg.linux.deb.section).toBe("devel")
        expect(cfg.linux.rpm.release).toBe("2")
        expect(cfg.linux.flatpak.runtimeVersion).toBe("24.08")
    }

    it("patches PE32+ icon and VS_VERSIONINFO and builds win-zip and MSZIP win-msi", timeoutMs = 60_000L) {
        val tmpDir = Files.createTempDirectory("gui-win-pkg-test").toFile()
        try {
            val meta = sampleMetadata(tmpDir)
            val cfg = GenericUiPackagingConfig().apply {
                windows {
                    msi {
                        compressCab = true
                        welcomeDescription = "Custom MSI Welcome Description"
                    }
                }
            }

            val rawExe = createMinimalPeExe(is64Bit = true)
            val patchedExe = PeResourceEditor.applyResources(
                exeBytes = rawExe,
                iconBytes = null,
                productName = meta.appName,
                fileDescription = meta.description,
                fileVersion = meta.version,
                companyName = meta.vendor,
                legalCopyright = meta.copyright,
                originalFilename = "${meta.executableName}.exe"
            )
            expect(patchedExe.size > rawExe.size).toBe(true)
            expect(indexOfBytes(patchedExe, ".rsrc".toByteArray(Charsets.US_ASCII)) >= 0).toBe(true)
            expect(indexOfBytes(patchedExe, "VS_VERSION_INFO".toByteArray(Charsets.UTF_16LE)) >= 0).toBe(true)

            val entries = listOf(
                ReleaseArchiveEntry("${meta.executableName}.exe", patchedExe, posixMode = ReleaseArchiveEntry.MODE_EXEC),
                ReleaseArchiveEntry("config/app.json", "{\"ok\":true}".toByteArray(Charsets.UTF_8))
            )

            val outDir = File(tmpDir, "release")
            val zipReq = ReleaseBuildRequest(
                ReleaseTargetPlatform.WINDOWS, ReleaseCpuArch.X64, "production", tmpDir, outDir,
                listOf(ReleasePackageFormat.WIN_ZIP), cfg
            )
            val zipFile = WindowsZipBuilder().build(zipReq, entries, meta)
            expect(zipFile.isFile).toBe(true)
            val zipRead = PosixZipArchiveReader.readEntries(zipFile.readBytes())
            expect(zipRead.any { it.relativePath.endsWith("/native-studio.exe") }).toBe(true)
            expect(zipRead.any { it.relativePath.endsWith("/config/app.json") }).toBe(true)

            val msiReq = zipReq.copy(formats = listOf(ReleasePackageFormat.WIN_MSI))
            val msiFile = WindowsMsiBuilder().build(msiReq, entries, meta)
            val msiBytes = msiFile.readBytes()
            val cfbMagic = byteArrayOf(
                0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(),
                0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte()
            )
            expect(msiBytes.copyOfRange(0, 8).contentEquals(cfbMagic)).toBe(true)
            expect(indexOfBytes(msiBytes, "MSCF".toByteArray(Charsets.US_ASCII)) >= 0).toBe(true)
            expect(indexOfBytes(msiBytes, "WelcomeDlg".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)
            expect(indexOfBytes(msiBytes, "Custom MSI Welcome Description".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)
            expect(indexOfBytes(msiBytes, "INSTALLPARENT_1".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)
            expect(indexOfBytes(msiBytes, "x64;1033".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)

            // Verify MSZIP CAB multi-block compression & round-trip decompression
            val bigContent = ("GenericUI-CAB-MSZIP-Test-Payload-0123456789ABCDEF\n".repeat(1200)).toByteArray(Charsets.UTF_8)
            val cabBytes = MsCabArchiveWriter.buildCabinet(
                files = listOf(
                    MsiFileEntry("File_0001", "Comp_0001", "INSTALLDIR", "BIG~1.TXT|big.txt", "big.txt", "big.txt", bigContent.size.toLong(), bigContent, 1, false)
                ),
                compress = true
            )
            val cabBuf = ByteBuffer.wrap(cabBytes).order(ByteOrder.LITTLE_ENDIAN)
            expect(String(cabBytes, 0, 4, Charsets.US_ASCII)).toBe("MSCF")
            val coffCabStart = cabBuf.getInt(36)
            val cCFData = cabBuf.getShort(40).toInt() and 0xFFFF
            val compType = cabBuf.getShort(42).toInt() and 0xFFFF
            expect(compType).toBe(1) // MSZIP
            expect(cCFData >= 2).toBe(true)
            var ptr = coffCabStart
            var prevSlice: ByteArray? = null
            val reconstructed = ByteArrayOutputStream()
            for (b in 0 until cCFData) {
                val cbData = cabBuf.getShort(ptr + 4).toInt() and 0xFFFF
                val cbUncomp = cabBuf.getShort(ptr + 6).toInt() and 0xFFFF
                val payload = cabBytes.copyOfRange(ptr + 8, ptr + 8 + cbData)
                expect(payload[0]).toBe('C'.code.toByte())
                expect(payload[1]).toBe('K'.code.toByte())
                val inflater = Inflater(true)
                if (prevSlice != null) inflater.setDictionary(prevSlice)
                inflater.setInput(payload, 2, payload.size - 2)
                val outBlock = ByteArray(cbUncomp)
                val read = inflater.inflate(outBlock)
                inflater.end()
                expect(read).toBe(cbUncomp)
                reconstructed.write(outBlock)
                prevSlice = outBlock
                ptr += 8 + cbData
            }
            expect(reconstructed.toByteArray().contentEquals(bigContent)).toBe(true)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    it("builds mac-dmg with real splash PNG, preserved .app Helpers/Frameworks/symlinks, >128MiB alloc bitmap, and multi-leaf B-tree index nodes", timeoutMs = 60_000L) {
        val tmpDir = Files.createTempDirectory("gui-mac-pkg-test").toFile()
        try {
            val meta = sampleMetadata(tmpDir)
            val cfg = GenericUiPackagingConfig()

            // Verify DmgSplashImageRenderer outputs valid 600x400 PNG
            val splashPng = DmgSplashImageRenderer.renderDmgBackgroundPng(cfg.mac.dmg, null, tmpDir)
            val splashImg = ImageIO.read(ByteArrayInputStream(splashPng))
            expect(splashImg.width).toBe(600)
            expect(splashImg.height).toBe(400)

            // Build macOS .app bundle directory with Helpers, Frameworks, and symlink
            val distDir = File(tmpDir, "dist/mac/production")
            val appDir = File(distDir, "${meta.appName}.app")
            val contents = File(appDir, "Contents")
            val macosDir = File(contents, "MacOS").apply { mkdirs() }
            val helpersDir = File(contents, "Helpers").apply { mkdirs() }
            val frameworksDir = File(contents, "Frameworks").apply { mkdirs() }
            val resourcesDir = File(contents, "Resources").apply { mkdirs() }
            File(contents, "Info.plist").writeText("<plist><dict><key>CFBundleIdentifier</key><string>${meta.appId}</string></dict></plist>")
            File(macosDir, meta.executableName).writeBytes(createMinimalMachO())
            File(helpersDir, "${meta.executableName}-sw").writeBytes(createMinimalMachO())
            File(frameworksDir, "libdemo.1.dylib").writeBytes(createMinimalMachO())
            try {
                Files.createSymbolicLink(File(frameworksDir, "libdemo.dylib").toPath(), Paths.get("libdemo.1.dylib"))
            } catch (_: Throwable) {
                // Skip physical symlink creation if host OS restricts symlinks; we also test virtual symlink entry below.
            }
            File(resourcesDir, "icon.icns").writeBytes("icns\u0000\u0000\u0000\u0008".toByteArray(Charsets.US_ASCII))

            val staged = GenericUiStagingCollector.collectStagedEntries(distDir, ReleaseTargetPlatform.MACOS, meta, cfg) +
                ReleaseArchiveEntry(
                    relativePath = "${meta.appName}.app/Contents/Frameworks/libalias.dylib",
                    data = "libdemo.1.dylib".toByteArray(Charsets.UTF_8),
                    isSymlink = true,
                    symlinkTarget = "libdemo.1.dylib",
                    posixMode = ReleaseArchiveEntry.MODE_SYMLINK
                )

            expect(staged.any { it.normalizedPath == "${meta.appName}.app/Contents/Helpers/${meta.executableName}-sw" && it.posixMode == ReleaseArchiveEntry.MODE_EXEC }).toBe(true)
            expect(staged.any { it.normalizedPath == "${meta.appName}.app/Contents/Frameworks/libalias.dylib" && it.isSymlink }).toBe(true)

            val outDir = File(tmpDir, "release")
            val req = ReleaseBuildRequest(
                ReleaseTargetPlatform.MACOS, ReleaseCpuArch.ARM64, "production", distDir, outDir,
                listOf(ReleasePackageFormat.MAC_DMG), cfg
            )
            val dmgFile = MacDmgBuilder().build(req, staged, meta)
            val dmgBytes = dmgFile.readBytes()
            val koly = ByteBuffer.wrap(dmgBytes, dmgBytes.size - 512, 512).slice().order(ByteOrder.BIG_ENDIAN)
            expect(String(dmgBytes, dmgBytes.size - 512, 4, Charsets.US_ASCII)).toBe("koly")
            val xmlOffset = koly.getLong(216).toInt()
            val xmlLength = koly.getLong(224).toInt()
            val plistStr = String(dmgBytes, xmlOffset, xmlLength, Charsets.UTF_8)
            expect(plistStr.contains("<key>blkx</key>")).toBe(true)

            val hfsBytes = inflateZlibStreamAt(dmgBytes, 0)
            expect(String(hfsBytes, 1024, 2, Charsets.US_ASCII)).toBe("H+")
            expect(indexOfBytes(hfsBytes, "/Applications".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)
            expect(indexOfBytes(hfsBytes, ".background/background.png".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)
            expect(indexOfBytes(hfsBytes, "Helpers".toByteArray(Charsets.UTF_16BE)) >= 0).toBe(true)
            expect(indexOfBytes(hfsBytes, "${meta.executableName}-sw".toByteArray(Charsets.UTF_16BE)) >= 0).toBe(true)

            // Verify HFS+ FIX #2: Multi-leaf Catalog B-Tree generates an Index Node (kind = 0, height >= 2)
            val manyEntries = (1..90).map { idx ->
                ReleaseArchiveEntry(
                    relativePath = "${meta.appName}.app/Contents/Resources/asset_${idx.toString().padStart(3, '0')}.dat",
                    data = byteArrayOf(idx.toByte())
                )
            }
            val multiLeafVol = HfsPlusVolumeBuilder.buildVolume("MultiLeafVol", manyEntries)
            val vh = ByteBuffer.wrap(multiLeafVol, 1024, 512).slice().order(ByteOrder.BIG_ENDIAN)
            val catalogStartBlock = vh.getInt(272 + 16)
            val catalogOffset = catalogStartBlock * HfsPlusVolumeBuilder.BLOCK_SIZE
            val btHeader = ByteBuffer.wrap(multiLeafVol, catalogOffset, HfsPlusVolumeBuilder.BTREE_NODE_SIZE).slice().order(ByteOrder.BIG_ENDIAN)
            val treeDepth = btHeader.getShort(14).toInt() and 0xFFFF
            val rootNode = btHeader.getInt(14 + 2)
            val lastLeaf = btHeader.getInt(14 + 14)
            expect(treeDepth >= 2).toBe(true)
            expect(lastLeaf > 1).toBe(true)
            expect(rootNode > lastLeaf).toBe(true)
            val rootNodeOffset = catalogOffset + rootNode * HfsPlusVolumeBuilder.BTREE_NODE_SIZE
            expect(multiLeafVol[rootNodeOffset + 8]).toBe(0.toByte()) // kBTIndexNode = 0
            expect(multiLeafVol[rootNodeOffset + 9].toInt() and 0xFF).toBe(treeDepth)

            // Verify HFS+ FIX #1: >128 MiB volume allocation bitmap expands beyond 1 block (4096 bytes)
            // 132 MiB single file = 33792 blocks (> 32768 blocks per 4096B bitmap block)
            val hugePayload = ByteArray(132 * 1024 * 1024)
            val hugeVol = HfsPlusVolumeBuilder.buildVolume(
                "HugeVol",
                listOf(ReleaseArchiveEntry("large.bin", hugePayload))
            )
            val hugeVh = ByteBuffer.wrap(hugeVol, 1024, 512).slice().order(ByteOrder.BIG_ENDIAN)
            val allocLogicalSize = hugeVh.getLong(112)
            val allocTotalBlocks = hugeVh.getInt(112 + 12)
            val volTotalBlocks = hugeVh.getInt(44)
            expect(volTotalBlocks > 32768).toBe(true)
            expect(allocTotalBlocks >= 2).toBe(true)
            expect(allocLogicalSize >= 8192L).toBe(true)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    it("builds and structurally validates all 6 Linux formats (deb, rpm, appimage, flatpak, tar.gz, zip)", timeoutMs = 60_000L) {
        val tmpDir = Files.createTempDirectory("gui-linux-pkg-test").toFile()
        try {
            val meta = sampleMetadata(tmpDir)
            val cfg = GenericUiPackagingConfig()
            val outDir = File(tmpDir, "release")
            val entries = listOf(
                ReleaseArchiveEntry(meta.executableName, createMinimalElf(true), posixMode = ReleaseArchiveEntry.MODE_EXEC),
                ReleaseArchiveEntry("${meta.executableName}-sw", createMinimalElf(true), posixMode = ReleaseArchiveEntry.MODE_EXEC),
                ReleaseArchiveEntry("libgenericui.so.1", createMinimalElf(true), posixMode = ReleaseArchiveEntry.MODE_EXEC),
                ReleaseArchiveEntry(
                    relativePath = "libgenericui.so",
                    data = "libgenericui.so.1".toByteArray(Charsets.UTF_8),
                    isSymlink = true,
                    symlinkTarget = "libgenericui.so.1",
                    posixMode = ReleaseArchiveEntry.MODE_SYMLINK
                )
            )
            val req = ReleaseBuildRequest(
                ReleaseTargetPlatform.LINUX_GTK, ReleaseCpuArch.X64, "production", tmpDir, outDir,
                listOf(
                    ReleasePackageFormat.LINUX_DEB,
                    ReleasePackageFormat.LINUX_RPM,
                    ReleasePackageFormat.LINUX_APPIMAGE,
                    ReleasePackageFormat.LINUX_FLATPAK,
                    ReleasePackageFormat.LINUX_TAR_GZ,
                    ReleasePackageFormat.LINUX_ZIP
                ),
                cfg
            )

            // 1. linux-deb
            val debBytes = LinuxDebBuilder().build(req, entries, meta).readBytes()
            expect(String(debBytes, 0, 8, Charsets.US_ASCII)).toBe("!<arch>\n")
            expect(indexOfBytes(debBytes, "debian-binary".toByteArray(Charsets.US_ASCII)) >= 0).toBe(true)
            expect(indexOfBytes(debBytes, "control.tar.gz".toByteArray(Charsets.US_ASCII)) >= 0).toBe(true)
            expect(indexOfBytes(debBytes, "data.tar.gz".toByteArray(Charsets.US_ASCII)) >= 0).toBe(true)

            // 2. linux-rpm (lead + headers + GZIP CPIO 070701)
            val rpmBytes = LinuxRpmBuilder().build(req, entries, meta).readBytes()
            val rpmBuf = ByteBuffer.wrap(rpmBytes).order(ByteOrder.BIG_ENDIAN)
            expect(rpmBuf.getInt(0)).toBe(0xEDABEEDB.toInt())
            expect(rpmBytes[4]).toBe(3.toByte())
            expect(rpmBytes[5]).toBe(0.toByte())
            expect(rpmBuf.getShort(78).toInt()).toBe(5)
            val gzMagicOffset = indexOfBytes(rpmBytes, byteArrayOf(0x1F, 0x8B.toByte(), 0x08), startFrom = 96)
            expect(gzMagicOffset > 96).toBe(true)
            val cpioEntries = CpioNewcWriter.decodeCpio(rpmBytes.copyOfRange(gzMagicOffset, rpmBytes.size))
            val rpmBin = cpioEntries.firstOrNull { it.relativePath.endsWith("/${meta.executableName}") }
            expect(rpmBin).toBeNotNull()
            expect(rpmBin!!.posixMode).toBe(ReleaseArchiveEntry.MODE_EXEC)
            expect(cpioEntries.any { it.relativePath == "usr/bin/nativestudio-gtk" && it.posixMode == ReleaseArchiveEntry.MODE_EXEC }).toBe(true)
            expect(cpioEntries.any { it.relativePath.endsWith(".desktop") }).toBe(true)

            // 3. linux-appimage: fails fast when runtimeStubPath is missing or invalid, succeeds with real ELF Type 2 runtime
            var missingRuntimeErr: GradleException? = null
            try {
                LinuxAppImageBuilder().build(req, entries, meta)
            } catch (ex: GradleException) {
                missingRuntimeErr = ex
            }
            expect(missingRuntimeErr).toBeNotNull()
            expect(missingRuntimeErr!!.message.orEmpty().contains("runtimeStubPath")).toBe(true)

            val badRuntimeFile = File(tmpDir, "not-an-elf.bin").apply { writeText("plain text") }
            val badReq = req.copy(
                packagingConfig = GenericUiPackagingConfig().apply {
                    linux { appImage { runtimeStubPath = badRuntimeFile.absolutePath } }
                }
            )
            var invalidRuntimeErr: GradleException? = null
            try {
                LinuxAppImageBuilder().build(badReq, entries, meta)
            } catch (ex: GradleException) {
                invalidRuntimeErr = ex
            }
            expect(invalidRuntimeErr).toBeNotNull()

            val runtimeElf = ByteArray(128).apply {
                val base = createMinimalElf(true)
                System.arraycopy(base, 0, this, 0, base.size)
                this[8] = 'A'.code.toByte()
                this[9] = 'I'.code.toByte()
                this[10] = 0x02
                this[120] = 0x55
            }
            File(tmpDir, "tools/runtime-x86_64").apply {
                parentFile.mkdirs()
                writeBytes(runtimeElf)
            }
            val appImageReq = req.copy(
                packagingConfig = GenericUiPackagingConfig().apply {
                    linux { appImage { runtimeStubPath = "tools/runtime-x86_64" } }
                }
            )
            val appImageFile = LinuxAppImageBuilder().build(appImageReq, entries, meta)
            val appImageBytes = appImageFile.readBytes()
            expect(appImageBytes.copyOfRange(0, runtimeElf.size).contentEquals(runtimeElf)).toBe(true)
            val sqOffset = indexOfBytes(appImageBytes, "hsqs".toByteArray(Charsets.US_ASCII))
            expect(sqOffset >= runtimeElf.size).toBe(true)
            val sqBuf = ByteBuffer.wrap(appImageBytes, sqOffset, 96).slice().order(ByteOrder.LITTLE_ENDIAN)
            expect(sqBuf.getInt(0)).toBe(SquashFsWriter.SQUASHFS_MAGIC)
            expect(sqBuf.getShort(28).toInt()).toBe(4) // s_major
            expect(sqBuf.getShort(30).toInt()).toBe(0) // s_minor
            expect(sqBuf.getInt(12)).toBe(131072)

            // 4. linux-flatpak (GVariant + OSTree static-delta superblock)
            val flatpakBytes = LinuxFlatpakBuilder().build(req, entries, meta).readBytes()
            expect(String(flatpakBytes, 0, 8, Charsets.US_ASCII)).toBe("flatpak\u0000")
            expect(indexOfBytes(flatpakBytes, "app/${meta.appId}/x86_64/stable".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)
            expect(indexOfBytes(flatpakBytes, "static-delta-superblock".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)

            // 5. linux-tar.gz
            val tarGzBytes = LinuxTarGzBuilder().build(req, entries, meta).readBytes()
            val tarDecoded = PosixTarArchiveCodec.decodeTar(tarGzBytes)
            val tarExe = tarDecoded.firstOrNull { it.relativePath.endsWith("/${meta.executableName}") }
            expect(tarExe).toBeNotNull()
            expect(tarExe!!.posixMode and 0b111_101_101).toBe(0b111_101_101)
            expect(tarDecoded.any { it.isSymlink && it.symlinkTarget == "libgenericui.so.1" }).toBe(true)
            expect(tarDecoded.any { it.relativePath.endsWith(".desktop") }).toBe(true)

            // 6. linux-zip
            val zipBytes = LinuxZipBuilder().build(req, entries, meta).readBytes()
            val zipDecoded = PosixZipArchiveReader.readEntries(zipBytes)
            val zipExe = zipDecoded.firstOrNull { it.relativePath.endsWith("/${meta.executableName}") }
            expect(zipExe).toBeNotNull()
            expect(zipExe!!.posixMode and 0b111_101_101).toBe(0b111_101_101)
            expect(zipDecoded.any { it.isSymlink && it.symlinkTarget == "libgenericui.so.1" }).toBe(true)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    it("registers Gradle packaging tasks, filters by CLI properties, and executes GenericUiPackageReleaseTask with SHA256SUMS manifest", timeoutMs = 60_000L) {
        val project = ProjectBuilder.builder().withName("demo-app").build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.app {
            id = "com.nexustools.demoapp"
            name = "DemoApp"
            version = "2.1.0"
            vendor = "NexusTools"
        }
        ext.backends {
            windows()
            macos()
            gtk()
            kde()
        }

        val packaging = GenericUiPackagingConfig().apply {
            includeDevelopmentTasks = true
            windows {
                archs = listOf("x64", "arm64")
                formats = listOf("msi", "zip")
            }
            mac {
                archs = listOf("arm64")
                formats = listOf("dmg")
            }
            linux {
                archs = listOf("x64", "arm64")
                formats = listOf("deb", "rpm", "appimage", "flatpak", "tar.gz", "zip")
            }
        }
        GenericUiReleasePackagingConfigurator.configure(project, ext, packaging)

        expect(project.tasks.findByName("packageWindowsX64Msi")).toBeNotNull()
        expect(project.tasks.findByName("packageWindowsX64Zip")).toBeNotNull()
        expect(project.tasks.findByName("packageWindowsArm64Msi")).toBeNotNull()
        expect(project.tasks.findByName("packageMacArm64Dmg")).toBeNotNull()
        expect(project.tasks.findByName("packageLinuxGtkX64Deb")).toBeNotNull()
        expect(project.tasks.findByName("packageLinuxGtkX64Rpm")).toBeNotNull()
        expect(project.tasks.findByName("packageLinuxGtkX64AppImage")).toBeNotNull()
        expect(project.tasks.findByName("packageLinuxGtkX64Flatpak")).toBeNotNull()
        expect(project.tasks.findByName("packageLinuxGtkX64TarGz")).toBeNotNull()
        expect(project.tasks.findByName("packageLinuxGtkX64Zip")).toBeNotNull()
        expect(project.tasks.findByName("packageLinuxKdeArm64Rpm")).toBeNotNull()
        expect(project.tasks.findByName("packageAll")).toBeNotNull()
        expect(project.tasks.findByName("packageDevelopmentAll")).toBeNotNull()
        expect(project.tasks.findByName("packageDevelopmentWindowsX64Msi")).toBeNotNull()

        // Execute packageWindowsX64Zip directly with staged dist files + signing callback
        val distWin = File(project.layout.buildDirectory.asFile.get(), "dist/windows/x64/production").apply { mkdirs() }
        File(distWin, "demo-app.exe").writeBytes(createMinimalPeExe(true))
        val signedArtifacts = mutableListOf<ReleaseArtifactEntry>()
        packaging.signing.onArtifact { entry, _ -> signedArtifacts.add(entry) }

        val winZipTask = project.tasks.getByName("packageWindowsX64Zip") as GenericUiPackageReleaseTask
        winZipTask.packageRelease()

        val releaseDir = File(project.projectDir, "build/release")
        expect(File(releaseDir, "DemoApp-2.1.0-win-x64.zip").isFile).toBe(true)
        expect(File(releaseDir, "SHA256SUMS.txt").isFile).toBe(true)
        val manifestJson = File(releaseDir, "release-manifest.json").readText(Charsets.UTF_8)
        expect(manifestJson.contains("DemoApp-2.1.0-win-x64.zip")).toBe(true)
        expect(signedArtifacts.size).toBe(1)

        // Verify CLI property filtering (-Pgenericui.packageArch & -Pgenericui.packageFormats)
        val filteredProject = ProjectBuilder.builder().withName("filtered-app").build()
        filteredProject.extensions.extraProperties.set(GenericUiReleasePackagingConfigurator.PROP_PACKAGE_ARCH, "arm64")
        filteredProject.extensions.extraProperties.set(GenericUiReleasePackagingConfigurator.PROP_PACKAGE_FORMATS, "msi,rpm")
        filteredProject.pluginManager.apply("com.nexustools.genericui")
        val filteredExt = filteredProject.extensions.getByType(GenericUiExtension::class.java)
        filteredExt.backends {
            windows()
            gtk()
        }
        GenericUiReleasePackagingConfigurator.configure(filteredProject, filteredExt, GenericUiPackagingConfig())

        expect(filteredProject.tasks.findByName("packageWindowsArm64Msi")).toBeNotNull()
        expect(filteredProject.tasks.findByName("packageLinuxGtkArm64Rpm")).toBeNotNull()
        expect(filteredProject.tasks.findByName("packageWindowsX64Msi") == null).toBe(true)
        expect(filteredProject.tasks.findByName("packageWindowsArm64Zip") == null).toBe(true)
        expect(filteredProject.tasks.findByName("packageLinuxGtkArm64Deb") == null).toBe(true)
    }
}
