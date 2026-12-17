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

---

## 4. Mobile Production Size Optimization (Android `.apk` & Apple `.app` / `.ipa`)

In addition to pure-JVM desktop release installers, the Gradle plugin applies distinct development vs. production packaging pipelines on `:mobile` (configured via `genericui { android { optimization { ... } } }` and `genericui { {ios,ipados,appleCommon} { optimization { ... } } }`, see [**`docs/gradle-plugin.md`**](./gradle-plugin.md)):

### Android APK Production Optimization (`GenericUiPackageAndroidApkTask`)
When building production/release APKs (or when explicit `optimization { ... }` flags are enabled):
- **R8 Full Mode & Mapping Output**: Compiles bytecode through `com.android.tools.r8.R8` (`--release --dex`, `-allowaccessmodification`, `-repackageclasses ''`, Kotlin `Intrinsics` side-effect assumptions, and `aapt2`-emitted keep rules) instead of D8-only dev packaging, writing an external deobfuscation mapping to **`build/reports/genericui/android-r8-mapping-<variant>.txt`**.
- **R8 `R.` Reachability Pruning & `aapt2 optimize`**: [`GenericUiAndroidResourcePruner`](../gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/GenericUiAndroidResourcePruner.kt) combines R8 `-printusage` with `.class`/`.dex` constant-pool scans, manifest/XML reachability (preserving adaptive `@drawable/ic_launcher_monochrome` layers from `silhouetteIcon` / `monochromeSource`), and `keepResources` globs (`android-resource-usage*.txt`), followed by `aapt2 optimize` and per-ABI `.so` filtering.
- **Locale, Density, WebP, & ZIP Compression**: Supports `locales` and `targetDensities` qualifier filtering, automatic PNG-to-WebP conversion (`convertPngToWebp = true` by default), level-9 ZIP deflation (`Deflater.BEST_COMPRESSION`) before `zipalign` + `apksigner`, and `stripDebugData` (omits `SourceFile`/`LineNumberTable`/`LocalVariableTable` attributes and strips native `.so` debug data in production while preserving full debug info in development).

### iOS & iPadOS `.app` / `.ipa` Optimization (`GenericUiGenerateIosAppTask`)
- **Static Framework & Release Compiler Hygiene**: Configures Kotlin/Native iOS/iPadOS frameworks with `isStatic = true`, passing `-opt`, `-Xadd-light-debug=disable`, `-Xg-generate-debug-trampoline=disable`, and `-Xno-objc-generics` on `Release` builds.
- **Native Dead-Stripping, LTO, & External `.dSYM`**: Generated Xcode projects enable `-Wl,-dead_strip`, `-Wl,-dead_strip_dylibs`, `DEAD_CODE_STRIPPING = YES`, `LLVM_LTO = YES_THIN`, `SWIFT_OPTIMIZATION_LEVEL = "-Osize"`, `STRIP_STYLE = all`, `STRIP_SWIFT_SYMBOLS = YES`, `SWIFT_REFLECTION_METADATA_LEVEL = none`, and `DEBUG_INFORMATION_FORMAT = dwarf-with-dsym` (external `.dSYM` symbols are kept outside `<App>.app`, while `Debug` keeps `dwarf` and skips stripping).
- **Bundle Asset Deduplication, Linkmap Pruning, & `.ipa` Packaging**: Excludes raw `.scss`/`.sass`, `.map`, `.bcsymbolmap`, desktop `.icns`, and diagnostic reports from `<App>.app`, runs `ASSETCATALOG_COMPILER_OPTIMIZATION = space` (`COMPRESS_PNG_FILES = YES`, `STRIP_PNG_TEXT = YES`), executes [`GenericUiIosResourcePruner`](../gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/GenericUiIosResourcePruner.kt) (`genericui-linkmap.txt` -> `{ios,ipados}-resource-usage.txt`), and supports `Best` ZIP compression (`Payload/<App>.app`) for distribution `.ipa` archives.
