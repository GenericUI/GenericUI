# GenericUI Pure-JVM Release Packaging Guide (`packaging`)

> **Root Repository**: [**GenericUI (`../README.md`)**](../README.md) | **Master Docs Index**: [**`docs/README.md`**](./README.md)  
> **Related Guides**: [Gradle Plugin (`gradle-plugin.md`)](./gradle-plugin.md) · [Backends (`backends.md`)](./backends.md) · [Architecture (`architecture.md`)](./architecture.md)

The GenericUI Gradle plugin includes a **100% pure-JVM cross-platform release packager** (`genericui { packaging { ... } }`) that builds native installers and portable archives for **Windows**, **macOS**, and **Linux** from any host OS—with **zero external CLI packagers** (`dpkg-deb`, `rpmbuild`, `appimagetool`, `flatpak-builder`, `hdiutil`, `wix`/`candle`/`light`, or `makensis` are never required).

---

## 1. Supported Output Formats & Pure-JVM Codecs

Every format is assembled directly in Kotlin/JVM by [`GenericUiPackageReleaseTask`](../gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/packaging/tasks/GenericUiPackageReleaseTask.kt) using dedicated pure-JVM binary format writers under `gradle-plugin/.../packaging/`:

| Platform | Format (`ReleasePackageFormat`) | File Extension | Pure-JVM Codec / Builder |
| :--- | :--- | :--- | :--- |
| **Windows** | `WIN_MSI` (`"msi"` / `"win-msi"`) | `.msi` | `WindowsMsiBuilder` (`OleCfbWriter`, `MsiDatabaseBuilder`, `MsCabArchiveWriter`, `PeResourceEditor`) |
| **Windows** | `WIN_ZIP` (`"zip"` / `"win-zip"`) | `.zip` | `WindowsZipBuilder` (`PosixZipArchiveWriter`) |
| **macOS** | `MAC_DMG` (`"dmg"` / `"mac-dmg"`) | `.dmg` | `MacDmgBuilder` (`HfsPlusVolumeWriter`, `UdifDmgWriter`, `FinderDsStoreWriter`, `DmgSplashImageRenderer`) |
| **Linux (GTK & KDE)** | `LINUX_DEB` (`"deb"` / `"linux-deb"`) | `.deb` | `LinuxDebBuilder` (`UnixArArchiveWriter`, `PosixTarArchiveWriter`) |
| **Linux (GTK & KDE)** | `LINUX_RPM` (`"rpm"` / `"linux-rpm"`) | `.rpm` | `LinuxRpmBuilder` (`CpioNewcWriter`, `PosixTarArchiveWriter`) |
| **Linux (GTK & KDE)** | `LINUX_APPIMAGE` (`"appimage"` / `"linux-appimage"`) | `.AppImage` | `LinuxAppImageBuilder` (`SquashFsWriter` + AppRun/desktop metadata) |
| **Linux (GTK & KDE)** | `LINUX_FLATPAK` (`"flatpak"` / `"linux-flatpak"`) | `.flatpak` | `LinuxFlatpakBuilder` (`GVariantCodec` / Flatpak bundle metadata) |
| **Linux (GTK & KDE)** | `LINUX_TAR_GZ` (`"tar.gz"` / `"linux-tar-gz"`) | `.tar.gz` | `LinuxTarGzBuilder` (`PosixTarArchiveWriter` + GZIP) |
| **Linux (GTK & KDE)** | `LINUX_ZIP` (`"zip"` / `"linux-zip"`) | `.zip` | `LinuxZipBuilder` (`PosixZipArchiveWriter`) |

When `writeChecksums = true` (default), every packaging run also emits **`SHA256SUMS.txt`** and **`release-manifest.json`** (`ReleaseArtifactManifest`) in `outputDir` (`build/release` by default), and invokes optional `signing { ... }` hooks (`ReleaseSigningConfig`).

---

## 2. Gradle DSL Configuration (`genericui { packaging { ... } }`)

```kotlin
genericui {
    packaging {
        enabled = true
        outputDir = "build/release"
        writeChecksums = true
        includeDevelopmentTasks = true

        windows {
            formats = listOf("msi", "zip")
            archs = listOf("x64", "arm64")
            patchPeResources = true
            msi {
                perMachine = true
                createDesktopShortcut = true
                createStartMenuShortcut = true
            }
        }

        mac {
            formats = listOf("dmg")
            archs = listOf("arm64")
            dmg {
                volumeName = "GenericUI Studio"
                includeApplicationsSymlink = true
            }
        }

        linux {
            formats = listOf("deb", "rpm", "appimage", "flatpak", "tar.gz", "zip")
            archs = listOf("x64", "arm64")
            toolkits = listOf("gtk", "kde")
            categories = listOf("Utility", "Development")
            mimeTypes = listOf("text/plain")
            dependencies = listOf("libgtk-4-1")
        }

        signing {
            enabled = false
            onPackageArtifact = { entry, artifactFile ->
                // Optional custom Authenticode / codesign / GPG signing hook
                println("Signed ${entry.fileName} (${artifactFile.length()} bytes)")
            }
        }
    }
}
```

---

## 3. Registered Tasks & CLI Filters

[`GenericUiReleasePackagingConfigurator`](../gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/packaging/tasks/GenericUiReleasePackagingConfigurator.kt) registers per-format, per-arch, per-platform, and aggregate tasks under the `genericui packaging` Gradle group:

- **Aggregate Tasks**: `packageAll`, `packageDevelopmentAll`, `packageWindows`, `packageMac`, `packageLinux`, `packageLinuxGtk`, `packageLinuxKde`.
- **Per-Target / Per-Format Tasks**:
  - Windows: `packageWindowsX64Msi`, `packageWindowsX64Zip`, `packageWindowsArm64Msi`, `packageWindowsArm64Zip` (plus `packageDevelopmentWindows*`).
  - macOS: `packageMacArm64Dmg`, `packageMacX64Dmg` (plus `packageDevelopmentMac*`).
  - Linux GTK & KDE: `packageLinuxGtkX64Deb`, `packageLinuxGtkX64Rpm`, `packageLinuxGtkX64AppImage`, `packageLinuxGtkX64Flatpak`, `packageLinuxGtkX64TarGz`, `packageLinuxGtkX64Zip`, and matching `packageLinuxKde*` / `Arm64*` / `packageDevelopmentLinux*` tasks.

### CLI Filtering Properties

Filter target architectures or output formats on the command line without editing `build.gradle.kts`:

```bash
./gradlew packageAll -Pgenericui.packageArch=x64 -Pgenericui.packageFormats=msi,deb,appimage
```
