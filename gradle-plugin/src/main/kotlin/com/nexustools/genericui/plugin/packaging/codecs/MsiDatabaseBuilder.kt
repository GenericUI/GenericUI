package com.nexustools.genericui.plugin.packaging.codecs

import com.nexustools.genericui.plugin.packaging.model.MsiFileEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseCpuArch
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * Pure JVM Windows Installer (`.msi`) relational database and OLE2 package builder.
 * Compiles 18+ MSI tables (`Property`, `Directory`, `Component`, `File`, `Feature`, `FeatureComponents`,
 * `Media`, `Icon`, `Binary`, `Shortcut`, `InstallExecuteSequence`, `InstallUISequence`, `TextStyle`,
 * `UIText`, `ActionText`, `Dialog`, `Control`, `ControlEvent`, `EventMapping`) + `_Tables`, `_Columns`,
 * `_StringPool`, `_StringData`, `\x05SummaryInformation`, and `#media1.cab`.
 */
object MsiDatabaseBuilder {

    private enum class ColKind { STRING, I2, I4, BINARY }

    private data class ColumnDef(
        val name: String,
        val kind: ColKind,
        val typeCode: Int,
        val isPrimaryKey: Boolean = false
    )

    private data class TableDef(
        val name: String,
        val columns: List<ColumnDef>,
        val rows: List<List<Any?>>
    )

    private data class StringPoolEntry(val id: Int, var refCount: Int = 0)

    fun buildMsi(
        productName: String,
        productVersion: String,
        manufacturer: String,
        description: String,
        installPath: String,
        upgradeCode: String,
        arch: ReleaseCpuArch,
        executableName: String,
        iconBuffer: ByteArray?,
        createDesktopShortcut: Boolean,
        createStartMenuShortcut: Boolean,
        perMachine: Boolean = true,
        compressCab: Boolean = true,
        welcomeTitle: String? = null,
        welcomeDescription: String? = null,
        licenseRtf: String? = null,
        helpLink: String = "https://github.com/NexusTools",
        files: List<Pair<String, ByteArray>>
    ): ByteArray {
        val effectiveDescription = welcomeDescription?.trim()?.takeIf { it.isNotEmpty() }
            ?: description.trim().takeIf { it.isNotEmpty() }
            ?: "$productName Application"
        val effectiveWelcomeTitle = welcomeTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: "{\\TitleFont}Welcome to the [ProductName] Setup Wizard"
        val hasIcon = iconBuffer != null && iconBuffer.isNotEmpty()
        val is64Bit = arch.is64Bit

        val productCode = deterministicGuid("msi-product:$upgradeCode:$productVersion:${arch.id}")
        val packageCode = deterministicGuid("msi-package:$productCode:${System.currentTimeMillis()}")

        val programFilesRootKey = when {
            !perMachine -> "LocalAppDataFolder"
            is64Bit -> "ProgramFiles64Folder"
            else -> "ProgramFilesFolder"
        }

        val rawInstallPath = installPath.ifBlank { productName }
            .replace('\\', '/')
            .replace(Regex("^[A-Za-z]:/Program Files(?: \\(x86\\))?/"), "")
            .replace(Regex("^Program\\s*Files(?:64Folder|Folder)?/"), "")
            .trim('/')
        val installSegments = rawInstallPath.split('/').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty {
            listOf(productName)
        }

        val installParentDirs = mutableListOf<Triple<String, String, String>>()
        var currentInstallParentKey = programFilesRootKey
        for (i in 0 until installSegments.size - 1) {
            val parentKey = "INSTALLPARENT_${i + 1}"
            installParentDirs.add(Triple(parentKey, currentInstallParentKey, formatDefaultDir(installSegments[i], 900 + i)))
            currentInstallParentKey = parentKey
        }
        val leafInstallFolderName = installSegments.last()

        val dirMap = linkedMapOf<String, Triple<String, String, String>>()
        dirMap[""] = Triple("INSTALLDIR", currentInstallParentKey, formatDefaultDir(leafInstallFolderName, 1))

        var dirCounter = 1
        fun ensureDirKey(relDir: String): String {
            val normalized = relDir.replace('\\', '/').trim('/')
            dirMap[normalized]?.let { return it.first }
            val parts = normalized.split('/')
            val leafName = parts.last()
            val parentPath = parts.dropLast(1).joinToString("/")
            val parentKey = ensureDirKey(parentPath)
            val idx = dirCounter++
            val key = "DIR_${idx.toString().padStart(4, '0')}"
            dirMap[normalized] = Triple(key, parentKey, formatDefaultDir(leafName, dirCounter))
            return key
        }

        val msiFiles = ArrayList<MsiFileEntry>(files.size)
        val mainExeTarget = "${executableName}.exe".lowercase()
        for (i in files.indices) {
            val (rawRel, data) = files[i]
            val rel = rawRel.replace('\\', '/').trimStart('/')
            val lastSlash = rel.lastIndexOf('/')
            val relDir = if (lastSlash >= 0) rel.substring(0, lastSlash) else ""
            val baseName = if (lastSlash >= 0) rel.substring(lastSlash + 1) else rel
            val directoryKey = ensureDirKey(relDir)
            val seq = i + 1
            val fileKey = "File_${seq.toString().padStart(4, '0')}"
            val componentKey = "Comp_${seq.toString().padStart(4, '0')}"
            val fileNameField = formatDefaultDir(baseName, seq)
            msiFiles.add(
                MsiFileEntry(
                    fileKey = fileKey,
                    componentKey = componentKey,
                    directoryKey = directoryKey,
                    fileNameField = fileNameField,
                    longFileName = baseName,
                    relativePath = rel,
                    fileSize = data.size.toLong(),
                    data = data,
                    sequence = seq,
                    isMainExecutable = relDir.isEmpty() && baseName.lowercase() == mainExeTarget
                )
            )
        }
        val mainExeEntry = msiFiles.firstOrNull { it.isMainExecutable } ?: msiFiles.firstOrNull()

        val tables = mutableListOf<TableDef>()

        // 1. Property
        val propertyRows = mutableListOf<List<Any?>>(
            listOf("ALLUSERS", if (perMachine) "1" else "0"),
            listOf("MSIFASTINSTALL", "7"),
            listOf("DefaultUIFont", "DlgFont8"),
            listOf("ErrorDialog", "ErrorDlg"),
            listOf("_BrowseProperty", "INSTALLDIR"),
            listOf("ARPHELPLINK", helpLink),
            listOf("Manufacturer", manufacturer),
            listOf("ProductCode", productCode),
            listOf("ProductLanguage", "1033"),
            listOf("ProductName", productName),
            listOf("ProductVersion", normalizeMsiVersion(productVersion)),
            listOf("UpgradeCode", upgradeCode)
        )
        if (hasIcon) propertyRows.add(listOf("ARPPRODUCTICON", "AppIcon.ico"))
        tables.add(
            TableDef(
                "Property",
                listOf(
                    ColumnDef("Property", ColKind.STRING, 0x2D48, true),
                    ColumnDef("Value", ColKind.STRING, 0x0F00)
                ),
                propertyRows
            )
        )

        // 2. Directory
        val directoryRows = mutableListOf<List<Any?>>(
            listOf("TARGETDIR", null, "SourceDir"),
            listOf(programFilesRootKey, "TARGETDIR", "."),
            listOf("ProgramMenuFolder", "TARGETDIR", "."),
            listOf("ApplicationProgramsFolder", "ProgramMenuFolder", formatDefaultDir(productName, 999)),
            listOf("DesktopFolder", "TARGETDIR", ".")
        )
        for ((k, p, d) in installParentDirs) directoryRows.add(listOf(k, p, d))
        for ((k, p, d) in dirMap.values) directoryRows.add(listOf(k, p, d))
        tables.add(
            TableDef(
                "Directory",
                listOf(
                    ColumnDef("Directory", ColKind.STRING, 0x2D48, true),
                    ColumnDef("Directory_Parent", ColKind.STRING, 0x1D48),
                    ColumnDef("DefaultDir", ColKind.STRING, 0x0FFF)
                ),
                directoryRows
            )
        )

        // 3. Component
        val compAttr = if (is64Bit) 256 else 0
        tables.add(
            TableDef(
                "Component",
                listOf(
                    ColumnDef("Component", ColKind.STRING, 0x2D48, true),
                    ColumnDef("ComponentId", ColKind.STRING, 0x1D26),
                    ColumnDef("Directory_", ColKind.STRING, 0x0D48),
                    ColumnDef("Attributes", ColKind.I2, 0x0502),
                    ColumnDef("Condition", ColKind.STRING, 0x1DFF),
                    ColumnDef("KeyPath", ColKind.STRING, 0x1D48)
                ),
                msiFiles.map { f ->
                    listOf(
                        f.componentKey,
                        deterministicGuid("msi-comp:$productCode:${f.relativePath}"),
                        f.directoryKey,
                        compAttr,
                        null,
                        f.fileKey
                    )
                }
            )
        )

        // 4. File
        tables.add(
            TableDef(
                "File",
                listOf(
                    ColumnDef("File", ColKind.STRING, 0x2D48, true),
                    ColumnDef("Component_", ColKind.STRING, 0x0D48),
                    ColumnDef("FileName", ColKind.STRING, 0x0FFF),
                    ColumnDef("FileSize", ColKind.I4, 0x0104),
                    ColumnDef("Version", ColKind.STRING, 0x1D48),
                    ColumnDef("Language", ColKind.STRING, 0x1D14),
                    ColumnDef("Attributes", ColKind.I2, 0x1502),
                    ColumnDef("Sequence", ColKind.I2, 0x0502)
                ),
                msiFiles.map { f ->
                    listOf(f.fileKey, f.componentKey, f.fileNameField, f.fileSize.toInt(), null, null, 512, f.sequence)
                }
            )
        )

        // 5. Feature
        tables.add(
            TableDef(
                "Feature",
                listOf(
                    ColumnDef("Feature", ColKind.STRING, 0x2D26, true),
                    ColumnDef("Feature_Parent", ColKind.STRING, 0x1D26),
                    ColumnDef("Title", ColKind.STRING, 0x1F40),
                    ColumnDef("Description", ColKind.STRING, 0x1FFF),
                    ColumnDef("Display", ColKind.I2, 0x1502),
                    ColumnDef("Level", ColKind.I2, 0x0502),
                    ColumnDef("Directory_", ColKind.STRING, 0x1D48),
                    ColumnDef("Attributes", ColKind.I2, 0x0502)
                ),
                listOf(listOf("MainFeature", null, productName, effectiveDescription, 1, 1, "INSTALLDIR", 0))
            )
        )

        // 6. FeatureComponents
        tables.add(
            TableDef(
                "FeatureComponents",
                listOf(
                    ColumnDef("Feature_", ColKind.STRING, 0x2D26, true),
                    ColumnDef("Component_", ColKind.STRING, 0x2D48, true)
                ),
                msiFiles.map { f -> listOf("MainFeature", f.componentKey) }
            )
        )

        // 7. Media
        tables.add(
            TableDef(
                "Media",
                listOf(
                    ColumnDef("DiskId", ColKind.I2, 0x2502, true),
                    ColumnDef("LastSequence", ColKind.I2, 0x0502),
                    ColumnDef("DiskPrompt", ColKind.STRING, 0x1F40),
                    ColumnDef("Cabinet", ColKind.STRING, 0x1DFF),
                    ColumnDef("VolumeLabel", ColKind.STRING, 0x1D20),
                    ColumnDef("Source", ColKind.STRING, 0x1D48)
                ),
                listOf(listOf(1, msiFiles.size, null, "#media1.cab", null, null))
            )
        )

        // 8. Icon & Binary
        if (hasIcon) {
            tables.add(
                TableDef(
                    "Icon",
                    listOf(
                        ColumnDef("Name", ColKind.STRING, 0x2D48, true),
                        ColumnDef("Data", ColKind.BINARY, 0x0900)
                    ),
                    listOf(listOf("AppIcon.ico", 1))
                )
            )
            tables.add(
                TableDef(
                    "Binary",
                    listOf(
                        ColumnDef("Name", ColKind.STRING, 0x2D48, true),
                        ColumnDef("Data", ColKind.BINARY, 0x0900)
                    ),
                    listOf(listOf("AppIcon.ico", 1))
                )
            )
        }

        // 9. Shortcut
        val shortcutRows = mutableListOf<List<Any?>>()
        if (mainExeEntry != null) {
            if (createStartMenuShortcut) {
                shortcutRows.add(
                    listOf(
                        "StartMenuShortcut",
                        "ApplicationProgramsFolder",
                        formatDefaultDir(productName, 101),
                        mainExeEntry.componentKey,
                        "[#${mainExeEntry.fileKey}]",
                        null,
                        effectiveDescription,
                        0,
                        if (hasIcon) "AppIcon.ico" else null,
                        0,
                        1,
                        "INSTALLDIR"
                    )
                )
            }
            if (createDesktopShortcut) {
                shortcutRows.add(
                    listOf(
                        "DesktopShortcut",
                        "DesktopFolder",
                        formatDefaultDir(productName, 102),
                        mainExeEntry.componentKey,
                        "[#${mainExeEntry.fileKey}]",
                        null,
                        effectiveDescription,
                        0,
                        if (hasIcon) "AppIcon.ico" else null,
                        0,
                        1,
                        "INSTALLDIR"
                    )
                )
            }
        }
        if (shortcutRows.isNotEmpty()) {
            tables.add(
                TableDef(
                    "Shortcut",
                    listOf(
                        ColumnDef("Shortcut", ColKind.STRING, 0x2D48, true),
                        ColumnDef("Directory_", ColKind.STRING, 0x0D48),
                        ColumnDef("Name", ColKind.STRING, 0x0F80),
                        ColumnDef("Component_", ColKind.STRING, 0x0D48),
                        ColumnDef("Target", ColKind.STRING, 0x0D48),
                        ColumnDef("Arguments", ColKind.STRING, 0x1DFF),
                        ColumnDef("Description", ColKind.STRING, 0x1FFF),
                        ColumnDef("Hotkey", ColKind.I2, 0x1502),
                        ColumnDef("Icon_", ColKind.STRING, 0x1D48),
                        ColumnDef("IconIndex", ColKind.I2, 0x1502),
                        ColumnDef("ShowCmd", ColKind.I2, 0x1502),
                        ColumnDef("WkDir", ColKind.STRING, 0x1D48)
                    ),
                    shortcutRows
                )
            )
        }

        // 10. InstallExecuteSequence
        tables.add(
            TableDef(
                "InstallExecuteSequence",
                listOf(
                    ColumnDef("Action", ColKind.STRING, 0x2D48, true),
                    ColumnDef("Condition", ColKind.STRING, 0x1DFF),
                    ColumnDef("Sequence", ColKind.I2, 0x1502)
                ),
                listOf(
                    listOf("LaunchConditions", null, 100),
                    listOf("CostInitialize", null, 800),
                    listOf("FileCost", null, 900),
                    listOf("CostFinalize", null, 1000),
                    listOf("InstallValidate", null, 1400),
                    listOf("InstallInitialize", null, 1500),
                    listOf("ProcessComponents", null, 1600),
                    listOf("UnpublishFeatures", null, 1800),
                    listOf("RemoveShortcuts", null, 3200),
                    listOf("RemoveFiles", null, 3500),
                    listOf("InstallFiles", null, 4000),
                    listOf("CreateShortcuts", null, 4500),
                    listOf("RegisterUser", null, 6000),
                    listOf("RegisterProduct", null, 6100),
                    listOf("PublishFeatures", null, 6300),
                    listOf("PublishProduct", null, 6400),
                    listOf("InstallFinalize", null, 6600)
                )
            )
        )

        // 11. InstallUISequence
        tables.add(
            TableDef(
                "InstallUISequence",
                listOf(
                    ColumnDef("Action", ColKind.STRING, 0x2D48, true),
                    ColumnDef("Condition", ColKind.STRING, 0x1DFF),
                    ColumnDef("Sequence", ColKind.I2, 0x1502)
                ),
                listOf(
                    listOf("LaunchConditions", null, 100),
                    listOf("CostInitialize", null, 800),
                    listOf("FileCost", null, 900),
                    listOf("CostFinalize", null, 1000),
                    listOf("WelcomeDlg", "NOT Installed", 1240),
                    listOf("MaintenanceDlg", "Installed", 1260),
                    listOf("ProgressDlg", null, 1280),
                    listOf("ExecuteAction", null, 1300),
                    listOf("ExitDlg", null, -1),
                    listOf("UserExit", null, -2),
                    listOf("FatalError", null, -3)
                )
            )
        )

        // 12. TextStyle
        tables.add(
            TableDef(
                "TextStyle",
                listOf(
                    ColumnDef("TextStyle", ColKind.STRING, 0x2D48, true),
                    ColumnDef("FaceName", ColKind.STRING, 0x0D20),
                    ColumnDef("Size", ColKind.I2, 0x0502),
                    ColumnDef("Color", ColKind.I4, 0x1104),
                    ColumnDef("StyleBits", ColKind.I2, 0x1502)
                ),
                listOf(
                    listOf("DlgFont8", "Tahoma", 8, null, 0),
                    listOf("DlgFontBold8", "Tahoma", 8, null, 1),
                    listOf("TitleFont", "Segoe UI", 12, null, 1),
                    listOf("VerdanaBold13", "Verdana", 13, null, 1)
                )
            )
        )

        // 13. UIText
        tables.add(
            TableDef(
                "UIText",
                listOf(
                    ColumnDef("Key", ColKind.STRING, 0x2D48, true),
                    ColumnDef("Text", ColKind.STRING, 0x1FFF)
                ),
                listOf(
                    listOf("AbsentPath", null),
                    listOf("bytes", "bytes"),
                    listOf("GB", "GB"),
                    listOf("KB", "KB"),
                    listOf("MB", "MB"),
                    listOf("MenuAbsent", "Entire feature will be unavailable"),
                    listOf("MenuAllCD", "Entire feature will be installed to run from CD"),
                    listOf("MenuAllLocal", "Entire feature will be installed on local hard drive"),
                    listOf("MenuAllNetwork", "Entire feature will be installed to run from network"),
                    listOf("MenuCD", "Will be installed to run from CD"),
                    listOf("MenuLocal", "Will be installed on local hard drive"),
                    listOf("MenuNetwork", "Will be installed to run from network"),
                    listOf("NewFolder", "New Folder"),
                    listOf("SelAbsentAbsent", "This feature will remain uninstalled"),
                    listOf("SelAbsentLocal", "This feature will be set to be installed on the local hard drive"),
                    listOf("TimeRemaining", "Time remaining: {[1] minutes }{[2] seconds}"),
                    listOf("VolumeCostAvailable", "Available"),
                    listOf("VolumeCostDifference", "Difference"),
                    listOf("VolumeCostRequired", "Required"),
                    listOf("VolumeCostSize", "Disk Size"),
                    listOf("VolumeCostVolume", "Volume")
                )
            )
        )

        // 14. ActionText
        tables.add(
            TableDef(
                "ActionText",
                listOf(
                    ColumnDef("Action", ColKind.STRING, 0x2D48, true),
                    ColumnDef("Description", ColKind.STRING, 0x1F00),
                    ColumnDef("Template", ColKind.STRING, 0x1F00)
                ),
                listOf(
                    listOf("CostInitialize", "Computing space requirements...", null),
                    listOf("FileCost", "Computing space requirements...", null),
                    listOf("CostFinalize", "Computing space requirements...", null),
                    listOf("InstallValidate", "Validating install...", null),
                    listOf("InstallFiles", "Copying application files...", "File: [1], Directory: [9], Size: [6]"),
                    listOf("CreateShortcuts", "Creating application shortcuts...", "Shortcut: [1]"),
                    listOf("RemoveFiles", "Removing application files...", "File: [1], Directory: [9]"),
                    listOf("RemoveShortcuts", "Removing application shortcuts...", "Shortcut: [1]"),
                    listOf("PublishFeatures", "Publishing product features...", "Feature: [1]"),
                    listOf("PublishProduct", "Publishing product information...", null),
                    listOf("RegisterProduct", "Registering product...", "[1]"),
                    listOf("RegisterUser", "Registering user...", "[1]")
                )
            )
        )

        // 15. Dialog
        val hasLicense = !licenseRtf.isNullOrBlank()
        val dialogRows = mutableListOf<List<Any?>>(
            listOf("WelcomeDlg", 50, 50, 370, 270, 3, "[ProductName] Setup", "NextButton", "NextButton", "CancelButton"),
            listOf("InstallDirDlg", 50, 50, 370, 270, 3, "[ProductName] Setup", "InstallButton", "InstallButton", "CancelButton"),
            listOf("BrowseDlg", 50, 50, 370, 270, 3, "[ProductName] - Change Destination Folder", "PathEdit", "OKButton", "CancelButton"),
            listOf("MaintenanceDlg", 50, 50, 370, 270, 3, "[ProductName] Setup", "RemoveButton", "RemoveButton", "CancelButton"),
            listOf("ProgressDlg", 50, 50, 370, 270, 1, "[ProductName] Setup", "CancelButton", "CancelButton", "CancelButton"),
            listOf("CancelDlg", 50, 50, 260, 85, 3, "[ProductName] Setup", "NoButton", "NoButton", "NoButton"),
            listOf("ExitDlg", 50, 50, 370, 270, 3, "[ProductName] Setup", "FinishButton", "FinishButton", "FinishButton"),
            listOf("UserExit", 50, 50, 370, 270, 3, "[ProductName] Setup", "FinishButton", "FinishButton", "FinishButton"),
            listOf("FatalError", 50, 50, 370, 270, 3, "[ProductName] Setup", "FinishButton", "FinishButton", "FinishButton"),
            listOf("ErrorDlg", 50, 50, 270, 105, 65539, "Installer Information", "ErrorText", null, null)
        )
        if (hasLicense) {
            dialogRows.add(
                listOf("LicenseAgreementDlg", 50, 50, 370, 270, 3, "[ProductName] Setup", "NextButton", "NextButton", "CancelButton")
            )
        }
        tables.add(
            TableDef(
                "Dialog",
                listOf(
                    ColumnDef("Dialog", ColKind.STRING, 0x2D48, true),
                    ColumnDef("HCentering", ColKind.I2, 0x0502),
                    ColumnDef("VCentering", ColKind.I2, 0x0502),
                    ColumnDef("Width", ColKind.I2, 0x0502),
                    ColumnDef("Height", ColKind.I2, 0x0502),
                    ColumnDef("Attributes", ColKind.I4, 0x1104),
                    ColumnDef("Title", ColKind.STRING, 0x1F80),
                    ColumnDef("Control_First", ColKind.STRING, 0x0D32),
                    ColumnDef("Control_Default", ColKind.STRING, 0x1D32),
                    ColumnDef("Control_Cancel", ColKind.STRING, 0x1D32)
                ),
                dialogRows
            )
        )

        // 16. Control
        val headerTextX = if (hasIcon) 56 else 15
        val headerTextWidth = if (hasIcon) 300 else 340
        val iconControlAttrs = 5242883

        val controlRows = mutableListOf<List<Any?>>()
        if (hasIcon) {
            controlRows.add(listOf("WelcomeDlg", "AppIcon", "Icon", 15, 10, 32, 32, iconControlAttrs, null, "AppIcon.ico", null, null))
        }
        controlRows.addAll(
            listOf(
                listOf("WelcomeDlg", "TitleText", "Text", headerTextX, 10, headerTextWidth, 20, 196611, null, effectiveWelcomeTitle, null, null),
                listOf("WelcomeDlg", "SubtitleText", "Text", headerTextX, 30, headerTextWidth, 15, 196611, null, "Version [ProductVersion] - Published by [Manufacturer]", null, null),
                listOf("WelcomeDlg", "HeaderLine", "Line", 0, 48, 370, 0, 1, null, null, null, null),
                listOf("WelcomeDlg", "AboutLabel", "Text", 20, 62, 330, 14, 3, null, "{\\DlgFontBold8}Application Description:", null, null),
                listOf("WelcomeDlg", "DescriptionBox", "Text", 20, 80, 330, 70, 3, null, effectiveDescription, null, null),
                listOf("WelcomeDlg", "InstructionsText", "Text", 20, 165, 330, 40, 3, null, "This wizard will guide you through the installation of [ProductName] on your computer. Click Next to continue, or click Cancel to exit.", null, null),
                listOf("WelcomeDlg", "BottomLine", "Line", 0, 234, 370, 0, 1, null, null, null, null),
                listOf("WelcomeDlg", "NextButton", "PushButton", 230, 243, 60, 18, 3, null, "&Next >", "CancelButton", null),
                listOf("WelcomeDlg", "CancelButton", "PushButton", 298, 243, 56, 18, 3, null, "Cancel", "NextButton", null)
            )
        )
        if (hasLicense) {
            if (hasIcon) {
                controlRows.add(listOf("LicenseAgreementDlg", "AppIcon", "Icon", 15, 10, 32, 32, iconControlAttrs, null, "AppIcon.ico", null, null))
            }
            controlRows.addAll(
                listOf(
                    listOf("LicenseAgreementDlg", "TitleText", "Text", headerTextX, 10, headerTextWidth, 20, 196611, null, "{\\TitleFont}End-User License Agreement", null, null),
                    listOf("LicenseAgreementDlg", "HeaderLine", "Line", 0, 48, 370, 0, 1, null, null, null, null),
                    listOf("LicenseAgreementDlg", "LicenseText", "ScrollableText", 20, 60, 330, 160, 7, null, licenseRtf, null, null),
                    listOf("LicenseAgreementDlg", "BottomLine", "Line", 0, 234, 370, 0, 1, null, null, null, null),
                    listOf("LicenseAgreementDlg", "BackButton", "PushButton", 166, 243, 60, 18, 3, null, "< &Back", "NextButton", null),
                    listOf("LicenseAgreementDlg", "NextButton", "PushButton", 230, 243, 60, 18, 3, null, "&I Agree", "CancelButton", null),
                    listOf("LicenseAgreementDlg", "CancelButton", "PushButton", 298, 243, 56, 18, 3, null, "Cancel", "BackButton", null)
                )
            )
        }
        if (hasIcon) {
            controlRows.add(listOf("InstallDirDlg", "AppIcon", "Icon", 15, 10, 32, 32, iconControlAttrs, null, "AppIcon.ico", null, null))
        }
        controlRows.addAll(
            listOf(
                listOf("InstallDirDlg", "TitleText", "Text", headerTextX, 10, headerTextWidth, 20, 196611, null, "{\\TitleFont}Destination Installation Folder", null, null),
                listOf("InstallDirDlg", "SubtitleText", "Text", headerTextX, 30, headerTextWidth, 15, 196611, null, "Select the folder where [ProductName] [ProductVersion] will be installed.", null, null),
                listOf("InstallDirDlg", "HeaderLine", "Line", 0, 48, 370, 0, 1, null, null, null, null),
                listOf("InstallDirDlg", "DescriptionText", "Text", 20, 62, 330, 36, 3, null, "The Setup Wizard will install [ProductName] to the folder shown below.", null, null),
                listOf("InstallDirDlg", "FolderLabel", "Text", 20, 112, 330, 14, 3, null, "{\\DlgFontBold8}Destination Installation Folder:", null, null),
                listOf("InstallDirDlg", "PathEdit", "PathEdit", 20, 128, 255, 18, 3, "INSTALLDIR", null, "BrowseButton", null),
                listOf("InstallDirDlg", "BrowseButton", "PushButton", 282, 127, 68, 20, 3, null, "&Browse...", "BackButton", null),
                listOf("InstallDirDlg", "BottomLine", "Line", 0, 234, 370, 0, 1, null, null, null, null),
                listOf("InstallDirDlg", "BackButton", "PushButton", 166, 243, 60, 18, 3, null, "< &Back", "InstallButton", null),
                listOf("InstallDirDlg", "InstallButton", "PushButton", 230, 243, 60, 18, 3, null, "&Install", "PathEdit", null),
                listOf("InstallDirDlg", "CancelButton", "PushButton", 298, 243, 56, 18, 3, null, "Cancel", "InstallButton", null),
                listOf("BrowseDlg", "TitleText", "Text", 15, 10, 340, 20, 196611, null, "{\\TitleFont}Change Destination Folder", null, null),
                listOf("BrowseDlg", "ComboLabel", "Text", 20, 42, 60, 14, 3, null, "&Look in:", null, null),
                listOf("BrowseDlg", "DirectoryCombo", "DirectoryCombo", 75, 40, 205, 80, 458763, "_BrowseProperty", null, "UpButton", null),
                listOf("BrowseDlg", "UpButton", "PushButton", 286, 39, 32, 18, 3, null, "&Up", "NewFolderButton", null),
                listOf("BrowseDlg", "NewFolderButton", "PushButton", 322, 39, 34, 18, 3, null, "&New", "DirectoryList", null),
                listOf("BrowseDlg", "DirectoryList", "DirectoryList", 20, 64, 336, 122, 11, "_BrowseProperty", null, "PathEdit", null),
                listOf("BrowseDlg", "PathLabel", "Text", 20, 196, 85, 14, 3, null, "&Folder path:", null, null),
                listOf("BrowseDlg", "PathEdit", "PathEdit", 95, 194, 261, 18, 11, "_BrowseProperty", null, "OKButton", null),
                listOf("BrowseDlg", "BottomLine", "Line", 0, 234, 370, 0, 1, null, null, null, null),
                listOf("BrowseDlg", "OKButton", "PushButton", 236, 243, 56, 18, 3, null, "OK", "CancelButton", null),
                listOf("BrowseDlg", "CancelButton", "PushButton", 298, 243, 56, 18, 3, null, "Cancel", "DirectoryCombo", null)
            )
        )
        if (hasIcon) {
            controlRows.add(listOf("MaintenanceDlg", "AppIcon", "Icon", 15, 10, 32, 32, iconControlAttrs, null, "AppIcon.ico", null, null))
        }
        controlRows.addAll(
            listOf(
                listOf("MaintenanceDlg", "TitleText", "Text", headerTextX, 10, headerTextWidth, 20, 196611, null, "{\\TitleFont}[ProductName] Maintenance", null, null),
                listOf("MaintenanceDlg", "SubtitleText", "Text", headerTextX, 30, headerTextWidth, 15, 196611, null, "Modify, repair, or remove [ProductName].", null, null),
                listOf("MaintenanceDlg", "HeaderLine", "Line", 0, 48, 370, 0, 1, null, null, null, null),
                listOf("MaintenanceDlg", "DescriptionText", "Text", 20, 70, 330, 45, 3, null, "[ProductName] is currently installed. Click Remove to uninstall [ProductName].", null, null),
                listOf("MaintenanceDlg", "BottomLine", "Line", 0, 234, 370, 0, 1, null, null, null, null),
                listOf("MaintenanceDlg", "RemoveButton", "PushButton", 226, 243, 64, 18, 3, null, "&Remove", "CancelButton", null),
                listOf("MaintenanceDlg", "CancelButton", "PushButton", 298, 243, 56, 18, 3, null, "Cancel", "RemoveButton", null)
            )
        )
        if (hasIcon) {
            controlRows.add(listOf("ProgressDlg", "AppIcon", "Icon", 15, 10, 32, 32, iconControlAttrs, null, "AppIcon.ico", null, null))
        }
        controlRows.addAll(
            listOf(
                listOf("ProgressDlg", "TitleText", "Text", headerTextX, 10, headerTextWidth, 20, 196611, null, "{\\TitleFont}Installing [ProductName]", null, null),
                listOf("ProgressDlg", "SubtitleText", "Text", headerTextX, 30, headerTextWidth, 15, 196611, null, "Please wait while the Setup Wizard installs [ProductName].", null, null),
                listOf("ProgressDlg", "HeaderLine", "Line", 0, 48, 370, 0, 1, null, null, null, null),
                listOf("ProgressDlg", "StatusLabel", "Text", 20, 75, 55, 14, 3, null, "Status:", null, null),
                listOf("ProgressDlg", "ActionText", "Text", 75, 75, 275, 14, 3, null, "Preparing installation...", null, null),
                listOf("ProgressDlg", "ProgressBar", "ProgressBar", 20, 100, 330, 16, 65537, null, null, null, null),
                listOf("ProgressDlg", "BottomLine", "Line", 0, 234, 370, 0, 1, null, null, null, null),
                listOf("ProgressDlg", "CancelButton", "PushButton", 298, 243, 56, 18, 3, null, "Cancel", "CancelButton", null),
                listOf("CancelDlg", "MessageText", "Text", 20, 18, 220, 30, 3, null, "Are you sure you want to cancel [ProductName] installation?", null, null),
                listOf("CancelDlg", "YesButton", "PushButton", 72, 55, 56, 18, 3, null, "&Yes", "NoButton", null),
                listOf("CancelDlg", "NoButton", "PushButton", 136, 55, 56, 18, 3, null, "&No", "YesButton", null)
            )
        )
        if (hasIcon) {
            controlRows.add(listOf("ExitDlg", "AppIcon", "Icon", 20, 22, 32, 32, iconControlAttrs, null, "AppIcon.ico", null, null))
        }
        controlRows.addAll(
            listOf(
                listOf("ExitDlg", "TitleText", "Text", if (hasIcon) 62 else 20, 25, if (hasIcon) 288 else 330, 24, 196611, null, "{\\VerdanaBold13}Completed the [ProductName] Setup Wizard", null, null),
                listOf("ExitDlg", "DescriptionText", "Text", 20, 68, 330, 50, 3, null, "[ProductName] has been successfully installed on your computer. Click Finish to exit.", null, null),
                listOf("ExitDlg", "BottomLine", "Line", 0, 234, 370, 0, 1, null, null, null, null),
                listOf("ExitDlg", "FinishButton", "PushButton", 298, 243, 56, 18, 3, null, "&Finish", "FinishButton", null),
                listOf("UserExit", "TitleText", "Text", 20, 25, 330, 24, 196611, null, "{\\VerdanaBold13}[ProductName] Setup Wizard Was Interrupted", null, null),
                listOf("UserExit", "DescriptionText", "Text", 20, 65, 330, 50, 3, null, "[ProductName] setup was cancelled before installation completed.", null, null),
                listOf("UserExit", "BottomLine", "Line", 0, 234, 370, 0, 1, null, null, null, null),
                listOf("UserExit", "FinishButton", "PushButton", 298, 243, 56, 18, 3, null, "&Finish", "FinishButton", null),
                listOf("FatalError", "TitleText", "Text", 20, 25, 330, 24, 196611, null, "{\\VerdanaBold13}[ProductName] Setup Wizard Ended Prematurely", null, null),
                listOf("FatalError", "DescriptionText", "Text", 20, 65, 330, 50, 3, null, "[ProductName] setup ended prematurely because of an error.", null, null),
                listOf("FatalError", "BottomLine", "Line", 0, 234, 370, 0, 1, null, null, null, null),
                listOf("FatalError", "FinishButton", "PushButton", 298, 243, 56, 18, 3, null, "&Finish", "FinishButton", null),
                listOf("ErrorDlg", "ErrorText", "Text", 20, 15, 230, 50, 3, null, "Information text", null, null),
                listOf("ErrorDlg", "O", "PushButton", 100, 75, 56, 18, 3, null, "OK", null, null),
                listOf("ErrorDlg", "C", "PushButton", 100, 75, 56, 18, 3, null, "Cancel", null, null),
                listOf("ErrorDlg", "A", "PushButton", 100, 75, 56, 18, 3, null, "Abort", null, null),
                listOf("ErrorDlg", "R", "PushButton", 100, 75, 56, 18, 3, null, "Retry", null, null),
                listOf("ErrorDlg", "I", "PushButton", 100, 75, 56, 18, 3, null, "Ignore", null, null),
                listOf("ErrorDlg", "Y", "PushButton", 100, 75, 56, 18, 3, null, "Yes", null, null),
                listOf("ErrorDlg", "N", "PushButton", 100, 75, 56, 18, 3, null, "No", null, null)
            )
        )
        tables.add(
            TableDef(
                "Control",
                listOf(
                    ColumnDef("Dialog_", ColKind.STRING, 0x2D48, true),
                    ColumnDef("Control", ColKind.STRING, 0x2D32, true),
                    ColumnDef("Type", ColKind.STRING, 0x0D14),
                    ColumnDef("X", ColKind.I2, 0x0502),
                    ColumnDef("Y", ColKind.I2, 0x0502),
                    ColumnDef("Width", ColKind.I2, 0x0502),
                    ColumnDef("Height", ColKind.I2, 0x0502),
                    ColumnDef("Attributes", ColKind.I4, 0x1104),
                    ColumnDef("Property", ColKind.STRING, 0x1D32),
                    ColumnDef("Text", ColKind.STRING, 0x1F00),
                    ColumnDef("Control_Next", ColKind.STRING, 0x1D32),
                    ColumnDef("Help", ColKind.STRING, 0x1F32)
                ),
                controlRows
            )
        )

        // 17. ControlEvent
        val controlEventRows = mutableListOf<List<Any?>>(
            listOf("WelcomeDlg", "NextButton", "NewDialog", if (hasLicense) "LicenseAgreementDlg" else "InstallDirDlg", "1", 1),
            listOf("WelcomeDlg", "CancelButton", "SpawnDialog", "CancelDlg", "1", 1),
            listOf("InstallDirDlg", "BackButton", "NewDialog", if (hasLicense) "LicenseAgreementDlg" else "WelcomeDlg", "1", 1),
            listOf("InstallDirDlg", "InstallButton", "SetTargetPath", "INSTALLDIR", "1", 1),
            listOf("InstallDirDlg", "InstallButton", "EndDialog", "Return", "1", 2),
            listOf("InstallDirDlg", "BrowseButton", "[_BrowseProperty]", "INSTALLDIR", "1", 1),
            listOf("InstallDirDlg", "BrowseButton", "SpawnDialog", "BrowseDlg", "1", 2),
            listOf("InstallDirDlg", "CancelButton", "SpawnDialog", "CancelDlg", "1", 1),
            listOf("BrowseDlg", "OKButton", "SetTargetPath", "[_BrowseProperty]", "1", 1),
            listOf("BrowseDlg", "OKButton", "EndDialog", "Return", "1", 2),
            listOf("BrowseDlg", "CancelButton", "Reset", "0", "1", 1),
            listOf("BrowseDlg", "CancelButton", "EndDialog", "Return", "1", 2),
            listOf("BrowseDlg", "UpButton", "DirectoryListUp", "0", "1", 1),
            listOf("BrowseDlg", "NewFolderButton", "DirectoryListNew", "0", "1", 1),
            listOf("MaintenanceDlg", "RemoveButton", "Remove", "ALL", "1", 1),
            listOf("MaintenanceDlg", "RemoveButton", "EndDialog", "Return", "1", 2),
            listOf("MaintenanceDlg", "CancelButton", "SpawnDialog", "CancelDlg", "1", 1),
            listOf("ProgressDlg", "CancelButton", "SpawnDialog", "CancelDlg", "1", 1),
            listOf("CancelDlg", "NoButton", "EndDialog", "Return", "1", 1),
            listOf("CancelDlg", "YesButton", "EndDialog", "Exit", "1", 1),
            listOf("ExitDlg", "FinishButton", "EndDialog", "Return", "1", 1),
            listOf("UserExit", "FinishButton", "EndDialog", "Return", "1", 1),
            listOf("FatalError", "FinishButton", "EndDialog", "Return", "1", 1),
            listOf("ErrorDlg", "O", "EndDialog", "ErrorOk", "1", 1),
            listOf("ErrorDlg", "C", "EndDialog", "ErrorCancel", "1", 1),
            listOf("ErrorDlg", "A", "EndDialog", "ErrorAbort", "1", 1),
            listOf("ErrorDlg", "R", "EndDialog", "ErrorRetry", "1", 1),
            listOf("ErrorDlg", "I", "EndDialog", "ErrorIgnore", "1", 1),
            listOf("ErrorDlg", "Y", "EndDialog", "ErrorYes", "1", 1),
            listOf("ErrorDlg", "N", "EndDialog", "ErrorNo", "1", 1)
        )
        if (hasLicense) {
            controlEventRows.addAll(
                listOf(
                    listOf("LicenseAgreementDlg", "BackButton", "NewDialog", "WelcomeDlg", "1", 1),
                    listOf("LicenseAgreementDlg", "NextButton", "NewDialog", "InstallDirDlg", "1", 1),
                    listOf("LicenseAgreementDlg", "CancelButton", "SpawnDialog", "CancelDlg", "1", 1)
                )
            )
        }
        tables.add(
            TableDef(
                "ControlEvent",
                listOf(
                    ColumnDef("Dialog_", ColKind.STRING, 0x2D48, true),
                    ColumnDef("Control_", ColKind.STRING, 0x2D32, true),
                    ColumnDef("Event", ColKind.STRING, 0x2D32, true),
                    ColumnDef("Argument", ColKind.STRING, 0x2DFF, true),
                    ColumnDef("Condition", ColKind.STRING, 0x3DFF, true),
                    ColumnDef("Ordering", ColKind.I2, 0x1502)
                ),
                controlEventRows
            )
        )

        // 18. EventMapping
        tables.add(
            TableDef(
                "EventMapping",
                listOf(
                    ColumnDef("Dialog_", ColKind.STRING, 0x2D48, true),
                    ColumnDef("Control_", ColKind.STRING, 0x2D32, true),
                    ColumnDef("Event", ColKind.STRING, 0x2D32, true),
                    ColumnDef("Attribute", ColKind.STRING, 0x0D32)
                ),
                listOf(
                    listOf("ProgressDlg", "ProgressBar", "SetProgress", "Progress"),
                    listOf("ProgressDlg", "ActionText", "ActionText", "Text")
                )
            )
        )

        // Intern unique strings in lexicographical order
        val uniqueStrings = sortedSetOf<String>()
        for (t in tables) {
            uniqueStrings.add(t.name)
            for (col in t.columns) uniqueStrings.add(col.name)
            for (row in t.rows) {
                for (c in t.columns.indices) {
                    if (t.columns[c].kind == ColKind.STRING) {
                        val v = row[c]?.toString()
                        if (!v.isNullOrEmpty()) uniqueStrings.add(v)
                    }
                }
            }
        }
        val stringPool = LinkedHashMap<String, StringPoolEntry>()
        val stringList = ArrayList<String>(uniqueStrings.size)
        for (str in uniqueStrings) {
            val id = stringList.size + 1
            stringList.add(str)
            stringPool[str] = StringPoolEntry(id, 0)
        }

        fun internString(str: String?): Int {
            if (str.isNullOrEmpty()) return 0
            val existing = stringPool[str]
            if (existing != null) {
                existing.refCount++
                return existing.id
            }
            val id = stringList.size + 1
            stringList.add(str)
            stringPool[str] = StringPoolEntry(id, 1)
            return id
        }

        val cfb = OleCfbWriter()

        // _Tables
        val sortedTables = tables.sortedBy { stringPool[it.name]?.id ?: 0 }
        val tablesBuf = ByteBuffer.allocate(sortedTables.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in sortedTables.indices) {
            tablesBuf.putShort(i * 2, internString(sortedTables[i].name).toShort())
        }
        cfb.addStream(encodeMsiStreamName("_Tables", isTable = true), tablesBuf.array())

        // _Columns
        val allCols = mutableListOf<Triple<String, Int, ColumnDef>>()
        for (t in sortedTables) {
            for (c in t.columns.indices) {
                allCols.add(Triple(t.name, c + 1, t.columns[c]))
            }
        }
        val numCols = allCols.size
        val colsBuf = ByteBuffer.allocate(numCols * 8).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until numCols) {
            val (tName, colNum, colDef) = allCols[i]
            colsBuf.putShort(i * 2, internString(tName).toShort())
            colsBuf.putShort(numCols * 2 + i * 2, ((colNum + 0x8000) and 0xFFFF).toShort())
            colsBuf.putShort(numCols * 4 + i * 2, internString(colDef.name).toShort())
            colsBuf.putShort(numCols * 6 + i * 2, ((colDef.typeCode + 0x8000) and 0xFFFF).toShort())
        }
        cfb.addStream(encodeMsiStreamName("_Columns", isTable = true), colsBuf.array())

        // Table streams
        for (t in sortedTables) {
            val pkIndices = t.columns.indices.filter { t.columns[it].isPrimaryKey }.ifEmpty { listOf(0) }
            val sortedRows = t.rows.sortedWith { rowA, rowB ->
                var cmp = 0
                for (pkIdx in pkIndices) {
                    val colDef = t.columns[pkIdx]
                    cmp = if (colDef.kind == ColKind.STRING) {
                        val idA = rowA[pkIdx]?.toString()?.let { stringPool[it]?.id } ?: 0
                        val idB = rowB[pkIdx]?.toString()?.let { stringPool[it]?.id } ?: 0
                        idA.compareTo(idB)
                    } else {
                        val nA = (rowA[pkIdx] as? Number)?.toLong() ?: 0L
                        val nB = (rowB[pkIdx] as? Number)?.toLong() ?: 0L
                        nA.compareTo(nB)
                    }
                    if (cmp != 0) break
                }
                cmp
            }

            val numRows = sortedRows.size
            val tableOut = ByteArrayOutputStream()
            for (c in t.columns.indices) {
                val colDef = t.columns[c]
                when (colDef.kind) {
                    ColKind.I4 -> {
                        val b = ByteBuffer.allocate(numRows * 4).order(ByteOrder.LITTLE_ENDIAN)
                        for (r in 0 until numRows) {
                            val v = sortedRows[r][c] as? Number
                            val enc = if (v == null) 0 else (v.toLong() + 0x80000000L).toInt()
                            b.putInt(r * 4, enc)
                        }
                        tableOut.write(b.array())
                    }
                    ColKind.I2 -> {
                        val b = ByteBuffer.allocate(numRows * 2).order(ByteOrder.LITTLE_ENDIAN)
                        for (r in 0 until numRows) {
                            val v = sortedRows[r][c] as? Number
                            val enc = if (v == null) 0 else ((v.toInt() + 0x8000) and 0xFFFF)
                            b.putShort(r * 2, enc.toShort())
                        }
                        tableOut.write(b.array())
                    }
                    ColKind.BINARY -> {
                        val b = ByteBuffer.allocate(numRows * 2).order(ByteOrder.LITTLE_ENDIAN)
                        for (r in 0 until numRows) {
                            val v = sortedRows[r][c]
                            b.putShort(r * 2, if (v == null) 0 else 1)
                        }
                        tableOut.write(b.array())
                    }
                    ColKind.STRING -> {
                        val b = ByteBuffer.allocate(numRows * 2).order(ByteOrder.LITTLE_ENDIAN)
                        for (r in 0 until numRows) {
                            val strId = internString(sortedRows[r][c]?.toString())
                            b.putShort(r * 2, (strId and 0xFFFF).toShort())
                        }
                        tableOut.write(b.array())
                    }
                }
            }
            cfb.addStream(encodeMsiStreamName(t.name, isTable = true), tableOut.toByteArray())
        }

        // _StringPool and _StringData
        val stringDataOut = ByteArrayOutputStream()
        val stringPoolBuf = ByteBuffer.allocate((stringList.size + 1) * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in stringList.indices) {
            val s = stringList[i]
            val entry = stringPool.getValue(s)
            val utf8 = s.toByteArray(Charsets.UTF_8)
            stringDataOut.write(utf8)
            stringPoolBuf.putShort((i + 1) * 4, (utf8.size and 0xFFFF).toShort())
            stringPoolBuf.putShort((i + 1) * 4 + 2, (entry.refCount and 0xFFFF).toShort())
        }
        cfb.addStream(encodeMsiStreamName("_StringPool", isTable = true), stringPoolBuf.array())
        cfb.addStream(encodeMsiStreamName("_StringData", isTable = true), stringDataOut.toByteArray())

        if (hasIcon && iconBuffer != null) {
            cfb.addStream(encodeMsiStreamName("Icon.AppIcon.ico", isTable = false), iconBuffer)
            cfb.addStream(encodeMsiStreamName("Binary.AppIcon.ico", isTable = false), iconBuffer)
        }

        val cabBytes = MsCabArchiveWriter.buildCabinet(msiFiles, compress = compressCab)
        cfb.addStream(encodeMsiStreamName("media1.cab", isTable = false), cabBytes)

        val summaryInfo = buildSummaryInformationStream(
            title = "Installation Database",
            subject = productName,
            author = manufacturer,
            keywords = "Installer, MSI, Database",
            comments = effectiveDescription,
            template = arch.msiTemplate,
            revisionNumber = packageCode,
            creatingApp = "GenericUI Release Packager"
        )
        cfb.addStream("\u0005SummaryInformation", summaryInfo)
        return cfb.toByteArray()
    }

    fun buildSummaryInformationStream(
        title: String,
        subject: String,
        author: String,
        keywords: String,
        comments: String,
        template: String,
        revisionNumber: String,
        creatingApp: String
    ): ByteArray {
        val fmtid = byteArrayOf(
            0xE0.toByte(), 0x85.toByte(), 0x9F.toByte(), 0xF2.toByte(),
            0xF9.toByte(), 0x4F, 0x68, 0x10,
            0xAB.toByte(), 0x91.toByte(), 0x08, 0x00, 0x2B, 0x27, 0xB3.toByte(), 0xD9.toByte()
        )

        fun encodeI2(v: Int): ByteArray = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0, 2) // VT_I2
            putShort(4, v.toShort())
        }.array()

        fun encodeI4(v: Int): ByteArray = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0, 3) // VT_I4
            putInt(4, v)
        }.array()

        fun encodeLpstr(v: String): ByteArray {
            val strBytes = (v + "\u0000").toByteArray(Charsets.UTF_8)
            val paddedLen = ((strBytes.size + 3) / 4) * 4
            val b = ByteArray(8 + paddedLen)
            val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
            bb.putInt(0, 30) // VT_LPSTR
            bb.putInt(4, strBytes.size)
            System.arraycopy(strBytes, 0, b, 8, strBytes.size)
            return b
        }

        val properties = listOf(
            1 to encodeI2(1252),
            2 to encodeLpstr(title),
            3 to encodeLpstr(subject),
            4 to encodeLpstr(author),
            5 to encodeLpstr(keywords),
            6 to encodeLpstr(comments),
            7 to encodeLpstr(template),
            9 to encodeLpstr(revisionNumber),
            14 to encodeI4(200),
            15 to encodeI4(2),
            18 to encodeLpstr(creatingApp),
            19 to encodeI4(2)
        )

        val sectionHeaderSize = 8 + properties.size * 8
        var currentPropOffset = sectionHeaderSize
        val propOffsets = IntArray(properties.size)
        for (i in properties.indices) {
            propOffsets[i] = currentPropOffset
            currentPropOffset += properties[i].second.size
        }

        val sectionHeader = ByteBuffer.allocate(sectionHeaderSize).order(ByteOrder.LITTLE_ENDIAN)
        sectionHeader.putInt(0, currentPropOffset)
        sectionHeader.putInt(4, properties.size)
        for (i in properties.indices) {
            sectionHeader.putInt(8 + i * 8, properties[i].first)
            sectionHeader.putInt(8 + i * 8 + 4, propOffsets[i])
        }

        val streamHeader = ByteBuffer.allocate(48).order(ByteOrder.LITTLE_ENDIAN)
        streamHeader.putShort(0, 0xFFFE.toShort())
        streamHeader.putShort(2, 0)
        streamHeader.putInt(4, 0x00020005)
        streamHeader.putInt(24, 1)
        System.arraycopy(fmtid, 0, streamHeader.array(), 28, 16)
        streamHeader.putInt(44, 48)

        val out = ByteArrayOutputStream(48 + currentPropOffset)
        out.write(streamHeader.array())
        out.write(sectionHeader.array())
        for ((_, data) in properties) out.write(data)
        return out.toByteArray()
    }

    fun encodeMsiStreamName(name: String, isTable: Boolean): String {
        fun mapChar(ch: Char): Int {
            val code = ch.code
            return when {
                code in 0x30..0x39 -> code - 0x30
                code in 0x41..0x5A -> code - 0x41 + 10
                code in 0x61..0x7A -> code - 0x61 + 36
                code == 0x2E -> 62
                code == 0x5F -> 63
                else -> -1
            }
        }

        val sb = StringBuilder()
        if (isTable) sb.append(0x4840.toChar())
        var i = 0
        while (i < name.length) {
            val c0 = mapChar(name[i])
            val c1 = if (i + 1 < name.length) mapChar(name[i + 1]) else -1
            when {
                c0 >= 0 && c1 >= 0 -> {
                    sb.append((0x3800 + c0 + (c1 shl 6)).toChar())
                    i += 2
                }
                c0 >= 0 -> {
                    sb.append((0x4800 + c0).toChar())
                    i += 1
                }
                else -> {
                    sb.append(name[i])
                    i += 1
                }
            }
        }
        return sb.toString()
    }

    fun deterministicGuid(seed: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        hash[6] = ((hash[6].toInt() and 0x0F) or 0x50).toByte()
        hash[8] = ((hash[8].toInt() and 0x3F) or 0x80).toByte()
        val hex = hash.take(16).joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        return "{${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20, 32)}}"
    }

    private fun formatDefaultDir(longName: String, index: Int): String {
        val extIdx = longName.lastIndexOf('.')
        val base = if (extIdx > 0) longName.substring(0, extIdx) else longName
        val ext = if (extIdx > 0) longName.substring(extIdx + 1) else ""
        val cleanBase = base.replace(Regex("[^A-Za-z0-9_]"), "").uppercase().ifEmpty { "FILE" }
        val cleanExt = ext.replace(Regex("[^A-Za-z0-9_]"), "").uppercase().take(3)
        val shortPrefix = cleanBase.take(4)
        val shortName = "$shortPrefix~${index % 999}${if (cleanExt.isNotEmpty()) ".$cleanExt" else ""}"
        return "$shortName|$longName"
    }

    private fun normalizeMsiVersion(version: String): String {
        val nums = version
            .replace(Regex("[^0-9.]"), "")
            .split('.')
            .filter { it.isNotEmpty() }
            .map { (it.toIntOrNull() ?: 0).coerceIn(0, 65535) }
        return "${nums.getOrElse(0) { 1 }}.${nums.getOrElse(1) { 0 }}.${nums.getOrElse(2) { 0 }}"
    }
}
