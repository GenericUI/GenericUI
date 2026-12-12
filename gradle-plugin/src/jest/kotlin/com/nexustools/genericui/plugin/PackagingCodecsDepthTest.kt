package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.packaging.codecs.FinderDsStoreBuilder
import com.nexustools.genericui.plugin.packaging.codecs.GVariantCodec
import com.nexustools.genericui.plugin.packaging.codecs.MsiDatabaseBuilder
import com.nexustools.genericui.plugin.packaging.codecs.OleCfbWriter
import com.nexustools.genericui.plugin.packaging.codecs.UdifDmgWriter
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseCpuArch
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.Inflater

private fun findBytesIndex(haystack: ByteArray, needle: ByteArray, from: Int = 0): Int {
    outer@ for (i in from..(haystack.size - needle.size)) {
        for (j in needle.indices) {
            if (haystack[i + j] != needle[j]) continue@outer
        }
        return i
    }
    return -1
}

@JestSuite
val packagingCodecsDepthSuite: JestSuiteNode = jestSuite("PackagingCodecsDepthTest") {

    it("OleCfbWriter handles empty mini and large streams plus DIFAT chains beyond 109 FAT sectors", timeoutMs = 30_000L) {
        // 1. Empty, mini (<4096), exact 4096 boundary, and >4096 streams
        val cfb = OleCfbWriter()
        cfb.addStream("Empty", ByteArray(0))
        cfb.addStream("Tiny", "hello-mini".toByteArray(Charsets.UTF_8))
        cfb.addStream("Boundary4096", ByteArray(4096) { 0x42 })
        cfb.addStream("Large5000", ByteArray(5000) { (it and 0xFF).toByte() })

        val bytes = cfb.toByteArray()
        expect(bytes.size % 512).toBe(0)
        val hdr = ByteBuffer.wrap(bytes, 0, 512).order(ByteOrder.LITTLE_ENDIAN)
        expect(hdr.getShort(24).toInt()).toBe(0x003E)
        expect(hdr.getShort(26).toInt()).toBe(0x0003)
        expect(hdr.getInt(56)).toBe(4096) // mini stream cutoff
        expect(hdr.getInt(64)).toBe(1) // 1 MiniFAT sector
        expect(hdr.getInt(72)).toBe(0) // 0 DIFAT sectors
        expect(hdr.getInt(68)).toBe(0xFFFFFFFE.toInt()) // ENDOFCHAIN for first DIFAT

        // 2. Large payload forcing >109 FAT sectors (~14000 sectors = ~7.16 MiB) -> exercises DIFAT sector chain
        val difatWriter = OleCfbWriter()
        val hugePayload = ByteArray(14500 * 512) { 0x11 }
        difatWriter.addStream("HugeStream", hugePayload)
        val difatBytes = difatWriter.toByteArray()
        val difatHdr = ByteBuffer.wrap(difatBytes, 0, 512).order(ByteOrder.LITTLE_ENDIAN)
        val numFat = difatHdr.getInt(44)
        val firstDifatSec = difatHdr.getInt(68)
        val numDifat = difatHdr.getInt(72)
        expect(numFat > 109).toBe(true)
        expect(numDifat >= 1).toBe(true)
        expect(firstDifatSec >= 0).toBe(true)
    }

    it("MsiDatabaseBuilder covers perUser vs perMachine x32 vs x64 optional icon license and stream encoding", timeoutMs = 30_000L) {
        val dummyExe = ByteArray(128) { 0x4D }
        val dummyIco = byteArrayOf(0, 0, 1, 0, 1, 0, 16, 16, 0, 0, 1, 0, 32, 0)

        // Variant A: per-user, x32, no icon, no shortcuts, no license, blank descriptions
        val msiUserX32 = MsiDatabaseBuilder.buildMsi(
            productName = "MiniApp",
            productVersion = "1.2.3.4",
            manufacturer = "Acme",
            description = "",
            installPath = "C:/Program Files (x86)/Acme/Sub/MiniApp",
            upgradeCode = "{11111111-2222-3333-4444-555555555555}",
            arch = ReleaseCpuArch.X32,
            executableName = "mini",
            iconBuffer = null,
            createDesktopShortcut = false,
            createStartMenuShortcut = false,
            perMachine = false,
            compressCab = false,
            welcomeTitle = "",
            welcomeDescription = "",
            licenseRtf = null,
            files = listOf("sub/deep/mini.exe" to dummyExe, "readme.txt" to "hi".toByteArray())
        )
        expect(findBytesIndex(msiUserX32, "LocalAppDataFolder".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)
        expect(findBytesIndex(msiUserX32, "LicenseAgreementDlg".toByteArray(Charsets.UTF_8)) < 0).toBe(true)
        expect(findBytesIndex(msiUserX32, "ARPPRODUCTICON".toByteArray(Charsets.UTF_8)) < 0).toBe(true)
        expect(findBytesIndex(msiUserX32, "DesktopShortcut".toByteArray(Charsets.UTF_8)) < 0).toBe(true)
        expect(findBytesIndex(msiUserX32, "Intel;1033".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)

        // Variant B: per-machine, x64, with icon, license RTF, desktop + start menu shortcuts
        val msiMachineX64 = MsiDatabaseBuilder.buildMsi(
            productName = "FullApp",
            productVersion = "v2.5",
            manufacturer = "NexusTools",
            description = "Full Description",
            installPath = "Program Files/NexusTools/FullApp",
            upgradeCode = "{AAAAAAAA-BBBB-CCCC-DDDD-EEEEEEEEEEEE}",
            arch = ReleaseCpuArch.X64,
            executableName = "full",
            iconBuffer = dummyIco,
            createDesktopShortcut = true,
            createStartMenuShortcut = true,
            perMachine = true,
            compressCab = true,
            welcomeTitle = "Custom Welcome",
            welcomeDescription = "Custom Desc",
            licenseRtf = "{\\rtf1 License Text}",
            files = listOf("full.exe" to dummyExe)
        )
        expect(findBytesIndex(msiMachineX64, "ProgramFiles64Folder".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)
        expect(findBytesIndex(msiMachineX64, "LicenseAgreementDlg".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)
        expect(findBytesIndex(msiMachineX64, "ARPPRODUCTICON".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)
        expect(findBytesIndex(msiMachineX64, "DesktopShortcut".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)
        expect(findBytesIndex(msiMachineX64, "StartMenuShortcut".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)
        expect(findBytesIndex(msiMachineX64, "Custom Welcome".toByteArray(Charsets.UTF_8)) >= 0).toBe(true)

        // Stream name compression & deterministic GUIDs
        val encodedTable = MsiDatabaseBuilder.encodeMsiStreamName("Ab0._!", isTable = true)
        expect(encodedTable[0]).toBe(0x4840.toChar())
        expect(encodedTable.endsWith("!")).toBe(true)
        val encodedOdd = MsiDatabaseBuilder.encodeMsiStreamName("A", isTable = false)
        expect(encodedOdd.length).toBe(1)
        expect(encodedOdd[0]).toBe((0x4800 + 10).toChar())

        val g1 = MsiDatabaseBuilder.deterministicGuid("seed-a")
        val g2 = MsiDatabaseBuilder.deterministicGuid("seed-a")
        val g3 = MsiDatabaseBuilder.deterministicGuid("seed-b")
        expect(g1).toEqual(g2)
        expect(g1 == g3).toBe(false)
        expect(g1.startsWith("{") && g1.endsWith("}") && g1.length == 38).toBe(true)
    }

    it("GVariantCodec encodes Flatpak bundles with files symlinks directories and variable framing widths", timeoutMs = 30_000L) {
        val emptyArr = GVariantCodec.encodeVariableArray(emptyList())
        expect(emptyArr.size).toBe(0)

        // Small (<256 bytes) -> 1-byte framing offsets
        val smallArr = GVariantCodec.encodeVariableArray(listOf(byteArrayOf(1, 2), byteArrayOf(3, 4)), alignment = 1)
        expect(smallArr.size).toBe(6) // 2 + 2 + 1 + 1
        expect(smallArr[4].toInt() and 0xFF).toBe(2)
        expect(smallArr[5].toInt() and 0xFF).toBe(4)

        // Medium (>255 bytes, <=65535 bytes) -> 2-byte framing offsets
        val medArr = GVariantCodec.encodeVariableArray(listOf(ByteArray(300) { 7 }), alignment = 1)
        expect(medArr.size).toBe(302)
        expect(ByteBuffer.wrap(medArr, 300, 2).slice().order(ByteOrder.LITTLE_ENDIAN).getShort(0).toInt()).toBe(300)

        // Large (>65535 bytes) -> 4-byte framing offsets
        val bigArr = GVariantCodec.encodeVariableArray(listOf(ByteArray(70_000) { 9 }), alignment = 1)
        expect(bigArr.size).toBe(70_004)
        expect(ByteBuffer.wrap(bigArr, 70_000, 4).slice().order(ByteOrder.LITTLE_ENDIAN).getInt(0)).toBe(70_000)

        // Full Flatpak bundle with directory (skipped), regular file, and symlink
        val bundle = GVariantCodec.buildFlatpakBundle(
            appId = "io.nexustools.Demo",
            flatpakArch = "aarch64",
            branch = "stable",
            runtimeRepo = "https://flathub.org/repo/flathub.flatpakrepo",
            metadataIni = "[Application]\nname=io.nexustools.Demo\n",
            appdataXml = "<component/>",
            desktopFile = "[Desktop Entry]\nName=Demo\n".toByteArray(),
            iconPng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47),
            entries = listOf(
                ReleaseArchiveEntry("usr", ByteArray(0), isDirectory = true, posixMode = ReleaseArchiveEntry.MODE_DIR),
                ReleaseArchiveEntry("usr/bin/demo", "ELF-BIN".toByteArray(), posixMode = ReleaseArchiveEntry.MODE_EXEC),
                ReleaseArchiveEntry(
                    relativePath = "usr/bin/demo-link",
                    data = "demo".toByteArray(),
                    isSymlink = true,
                    symlinkTarget = "demo",
                    posixMode = ReleaseArchiveEntry.MODE_SYMLINK
                )
            )
        )
        expect(String(bundle, 0, 8, Charsets.US_ASCII)).toEqual("flatpak\u0000")
        val hdr = ByteBuffer.wrap(bundle, 8, 8).slice().order(ByteOrder.BIG_ENDIAN)
        expect(hdr.getInt(0)).toBe(1)
        expect(hdr.getInt(4)).toBe(bundle.size - 16)
        expect(findBytesIndex(bundle, "app/io.nexustools.Demo/aarch64/stable".toByteArray()) >= 0).toBe(true)
        expect(findBytesIndex(bundle, "ostree.endianness".toByteArray()) >= 0).toBe(true)
    }

    it("UdifDmgWriter emits BT_ZERO and BT_ZLIB chunks XML-escaped plist and valid CRC32 koly trailer", timeoutMs = 30_000L) {
        // 2.5 MiB volume: first 1 MiB non-zero (BT_ZLIB), second 1 MiB all-zero (BT_ZERO), tail 1000 bytes (padded to 512B, BT_ZLIB)
        val vol = ByteArray(2 * 1024 * 1024 + 1000)
        for (i in 0 until 4096) {
            vol[i] = ((i * 13) and 0xFF).toByte()
        }
        val tailStart = 2 * 1024 * 1024
        vol[tailStart] = 0x55
        vol[tailStart + 999] = 0x77

        val dmg = UdifDmgWriter.buildDmgFromHfsVolume(vol, volumeName = "R&D <App>")
        val kolyOffset = dmg.size - 512
        expect(String(dmg, kolyOffset, 4, Charsets.US_ASCII)).toEqual("koly")
        val koly = ByteBuffer.wrap(dmg, kolyOffset, 512).slice().order(ByteOrder.BIG_ENDIAN)
        expect(koly.getInt(4)).toBe(4) // Version 4
        val dataForkLen = koly.getLong(32).toInt()
        val recordedDataCrc = koly.getInt(88)
        val xmlOffset = koly.getLong(216).toInt()
        val xmlLen = koly.getLong(224).toInt()
        val recordedMishCrc = koly.getInt(360)
        val sectorCount = koly.getLong(492)

        expect(xmlOffset).toBe(dataForkLen)
        expect(xmlOffset + xmlLen).toBe(kolyOffset)
        expect(sectorCount).toBe(((vol.size + 511) / 512).toLong())

        val actualDataCrc = CRC32().apply { update(dmg, 0, dataForkLen) }.value.toInt()
        expect(actualDataCrc).toBe(recordedDataCrc)

        val plistXml = String(dmg, xmlOffset, xmlLen, Charsets.UTF_8)
        expect(plistXml.contains("R&amp;D &lt;App&gt; (Apple_HFS : 0)")).toBe(true)

        val b64Start = plistXml.indexOf("<data>") + "<data>".length
        val b64End = plistXml.indexOf("</data>")
        val mishBytes = Base64.getDecoder().decode(plistXml.substring(b64Start, b64End))
        expect(String(mishBytes, 0, 4, Charsets.US_ASCII)).toEqual("mish")
        val mish = ByteBuffer.wrap(mishBytes).order(ByteOrder.BIG_ENDIAN)
        val blkxCount = mish.getInt(200)
        expect(blkxCount).toBe(4) // ZLIB + ZERO + ZLIB + Terminator
        expect(mish.getInt(204)).toBe(0x80000005.toInt()) // chunk 0: BT_ZLIB
        expect(mish.getInt(204 + 40)).toBe(0x00000002) // chunk 1: BT_ZERO
        expect(mish.getInt(204 + 80)).toBe(0x80000005.toInt()) // chunk 2: BT_ZLIB
        expect(mish.getInt(204 + 120)).toBe(0xFFFFFFFF.toInt()) // terminator

        val actualMishCrc = CRC32().apply { update(mishBytes, 200, mishBytes.size - 200) }.value.toInt()
        expect(actualMishCrc).toBe(recordedMishCrc)

        // Verify chunk 0 decompresses back to the first 1 MiB slice
        val c0Off = mish.getLong(204 + 24).toInt()
        val c0Len = mish.getLong(204 + 32).toInt()
        val inflater = Inflater(false)
        val restored = ByteArrayOutputStream()
        try {
            inflater.setInput(dmg, c0Off, c0Len)
            val buf = ByteArray(16384)
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n > 0) restored.write(buf, 0, n) else if (inflater.needsInput() || inflater.needsDictionary()) break
            }
        } finally {
            inflater.end()
        }
        expect(restored.toByteArray().contentEquals(vol.copyOfRange(0, 1024 * 1024))).toBe(true)
    }

    it("FinderDsStoreBuilder writes valid Bud1 DSDB TOC and sorted UTF-16BE B-tree leaf records", timeoutMs = 30_000L) {
        val dsBytes = FinderDsStoreBuilder.buildDmgDsStore(
            appBundleName = "MyApp.app",
            backgroundRelPath = ".background/bg&1<2>.png",
            windowWidth = 720,
            windowHeight = 480,
            iconSize = 96,
            gridSpacing = 110,
            textSize = 14,
            appIconX = 180,
            appIconY = 240,
            applicationsX = 520,
            applicationsY = 240
        )
        expect(dsBytes.size).toBe(4 + 0x2000)
        expect(String(dsBytes, 4, 4, Charsets.US_ASCII)).toEqual("Bud1")
        val hdr = ByteBuffer.wrap(dsBytes).order(ByteOrder.BIG_ENDIAN)
        expect(hdr.getInt(0)).toBe(1)
        expect(hdr.getInt(8)).toBe(0x0800)

        // DSDB superblock at 4 + 0x40
        val dsdb = ByteBuffer.wrap(dsBytes, 4 + 0x40, 32).slice().order(ByteOrder.BIG_ENDIAN)
        expect(dsdb.getInt(0)).toBe(1)
        expect(dsdb.getInt(4)).toBe(0)
        expect(dsdb.getInt(8)).toBe(6) // 6 records
        expect(dsdb.getInt(16)).toBe(4096)

        // TOC contains DSDB
        expect(findBytesIndex(dsBytes, "DSDB".toByteArray(Charsets.US_ASCII), 4 + 0x0800) >= 0).toBe(true)

        // Leaf node at 4 + 0x1000 has P=0, recordCount=6, and contains XML-escaped bg path & icnv
        val leaf = ByteBuffer.wrap(dsBytes, 4 + 0x1000, 4096).slice().order(ByteOrder.BIG_ENDIAN)
        expect(leaf.getInt(0)).toBe(0)
        expect(leaf.getInt(4)).toBe(6)
        expect(findBytesIndex(dsBytes, "bg&amp;1&lt;2&gt;.png".toByteArray(Charsets.UTF_8), 4 + 0x1000) >= 0).toBe(true)
        expect(findBytesIndex(dsBytes, "icnv".toByteArray(Charsets.US_ASCII), 4 + 0x1000) >= 0).toBe(true)
        expect(findBytesIndex(dsBytes, "MyApp.app".toByteArray(Charsets.UTF_16BE), 4 + 0x1000) >= 0).toBe(true)
    }
}
