package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.GenericUiJsonParser.objList
import com.nexustools.genericui.plugin.GenericUiJsonParser.str
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.SAXException
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Locale
import javax.xml.parsers.ParserConfigurationException

/**
 * Apple (`ios` / `ipados`) linker map analyzer and unreferenced `R.` bundle asset pruner.
 *
 * Parses Apple `ld` `-Wl,-map` (`genericui-linkmap.txt` `# Symbols:` vs `# Dead Stripped Symbols:`)
 * against `genericui-module-resources.json`, preserves `AppIcon.appiconset`, `AccentColor.colorset`,
 * `Info.plist` references, and `keepResources` globs, removes unreferenced assets in `<App>.app`,
 * and writes `build/reports/genericui/{ios,ipados}-resource-usage.txt`.
 */
object GenericUiIosResourcePruner {

    data class ModuleResourceEntry(
        val type: String,
        val name: String,
        val relativePath: String,
        val canonicalRelativePath: String,
        val nativeResourceKey: String
    ) {
        val canonicalKey: String
            get() = "${type.lowercase(Locale.US)}/$name"
    }

    data class LinkmapAnalysis(
        val liveSymbols: Set<String>,
        val deadSymbols: Set<String>,
        val liveResourceKeys: Set<String>,
        val deadResourceKeys: Set<String>
    )

    data class PruneSummary(
        val keptKeys: Set<String>,
        val strippedKeys: Set<String>,
        val removedFiles: List<File>,
        val bytesSaved: Long,
        val reportFile: File
    )

    private val KN_RES_SYMBOL_REGEX = Regex(
        """(?:^|[:.$\s])(?:R|RC|Resource)[.$](drawable|raw|font|xml|style|styles|mipmap|color|image|string|dimen|integer|bool)(?:[.$#][^#\s]*)?#(?:<get-)?([A-Za-z0-9_]+)>?"""
    )
    private val OBJC_RES_SYMBOL_REGEX = Regex(
        """[+\-\[]\s*[A-Za-z0-9_]*(?:R|RC|Resource)_?(drawable|raw|font|xml|style|styles|mipmap|color|image|string)\s+([A-Za-z0-9_]+)\s*\]"""
    )
    private val LINKMAP_ENTRY_REGEX = Regex("""\[\s*\d+\s*\]\s*(.+)$""")

    /**
     * Parses an Apple `ld -Wl,-map` linkmap file into live vs dead symbols and extracted
     * `R.` / `Resource.` resource keys (`<type>/<name>`).
     */
    fun parseLinkmap(linkmapFile: File): LinkmapAnalysis {
        if (!linkmapFile.isFile) {
            return LinkmapAnalysis(emptySet(), emptySet(), emptySet(), emptySet())
        }
        val liveSymbols = linkedSetOf<String>()
        val deadSymbols = linkedSetOf<String>()
        val liveKeys = linkedSetOf<String>()
        val deadKeys = linkedSetOf<String>()

        var section = ""
        for (rawLine in linkmapFile.readLines(StandardCharsets.UTF_8)) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("#")) {
                when {
                    trimmed.startsWith("# Symbols:") -> section = "SYMBOLS"
                    trimmed.startsWith("# Dead Stripped Symbols:") -> section = "DEAD"
                    trimmed.startsWith("# Object files:") || trimmed.startsWith("# Sections:") -> section = "OTHER"
                }
                continue
            }
            if (section != "SYMBOLS" && section != "DEAD") continue
            val match = LINKMAP_ENTRY_REGEX.find(trimmed) ?: continue
            val symbol = match.groupValues[1].trim()
            if (symbol.isEmpty()) continue

            if (section == "SYMBOLS") {
                liveSymbols.add(symbol)
                extractResourceKeyFromSymbol(symbol)?.let { liveKeys.add(it) }
            } else {
                deadSymbols.add(symbol)
                extractResourceKeyFromSymbol(symbol)?.let { deadKeys.add(it) }
            }
        }

        deadKeys.removeAll(liveKeys)
        return LinkmapAnalysis(
            liveSymbols = liveSymbols,
            deadSymbols = deadSymbols,
            liveResourceKeys = liveKeys,
            deadResourceKeys = deadKeys
        )
    }

    /**
     * Parses `genericui-module-resources.json` into [ModuleResourceEntry] records via [GenericUiJsonParser].
     */
    fun loadModuleResourceEntries(manifestFile: File): List<ModuleResourceEntry> {
        if (!manifestFile.isFile) return emptyList()
        val root = GenericUiJsonParser.parseRootObject(
            manifestFile.readText(StandardCharsets.UTF_8),
            manifestFile.absolutePath
        )
        return root.objList("entries").mapNotNull { entry ->
            val type = entry.str("type")?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val name = entry.str("name")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            ModuleResourceEntry(
                type = type,
                name = name,
                relativePath = entry.str("relativePath").orEmpty().replace('\\', '/').trimStart('/'),
                canonicalRelativePath = entry.str("canonicalRelativePath").orEmpty().replace('\\', '/').trimStart('/'),
                nativeResourceKey = entry.str("nativeResourceKey").orEmpty()
            )
        }
    }

    /**
     * Prunes unreferenced resource files inside [appBundleDir] using [linkmapFile] and
     * [moduleResourcesManifest], always preserving `AppIcon.appiconset`, `AccentColor.colorset`,
     * `Info.plist` references, and [keepPatterns] matches, then writes [reportFile].
     */
    fun pruneAppBundle(
        appBundleDir: File,
        linkmapFile: File,
        moduleResourcesManifest: File,
        infoPlistFile: File? = File(appBundleDir, "Info.plist").takeIf { it.isFile },
        keepPatterns: List<String> = emptyList(),
        reportFile: File
    ): PruneSummary {
        val analysis = parseLinkmap(linkmapFile)
        val entries = loadModuleResourceEntries(moduleResourcesManifest)
        val infoPlistRefs = collectInfoPlistValues(infoPlistFile)

        val entriesByNormalizedPath = linkedMapOf<String, ModuleResourceEntry>()
        for (e in entries) {
            for (raw in listOf(e.relativePath, e.canonicalRelativePath)) {
                val norm = raw.replace('\\', '/').trimStart('/').lowercase(Locale.US)
                if (norm.isNotEmpty()) {
                    entriesByNormalizedPath.putIfAbsent(norm, e)
                    entriesByNormalizedPath.putIfAbsent(norm.removePrefix("app/").removePrefix("gui/"), e)
                }
            }
        }

        val keptKeys = linkedSetOf<String>()
        val strippedKeys = linkedSetOf<String>()
        val removedFiles = mutableListOf<File>()
        val removedFileSizes = linkedMapOf<String, Long>()
        var bytesSaved = 0L

        val hasLinkmapData = analysis.liveSymbols.isNotEmpty() || analysis.deadSymbols.isNotEmpty()
        val liveKeysLower = analysis.liveResourceKeys.map { it.lowercase(Locale.US) }.toSet()
        val deadKeysLower = analysis.deadResourceKeys.map { it.lowercase(Locale.US) }.toSet()

        if (appBundleDir.isDirectory) {
            val bundleFiles = appBundleDir.walkTopDown().filter { it.isFile }.sortedBy { it.invariantSeparatorsPath }.toList()
            for (file in bundleFiles) {
                val rel = file.relativeTo(appBundleDir).invariantSeparatorsPath.trimStart('/')
                if (isProtectedBundlePath(rel, file.name, infoPlistRefs)) {
                    continue
                }
                val relStripped = rel.removePrefix("Resources/").removePrefix("app/").removePrefix("gui/")
                val matchedEntry = entriesByNormalizedPath[rel.lowercase(Locale.US)]
                    ?: entriesByNormalizedPath[relStripped.lowercase(Locale.US)]
                    ?: entriesByNormalizedPath[rel.removePrefix("Resources/").lowercase(Locale.US)]

                val isAssetLocation = rel.startsWith("gui/", ignoreCase = true) ||
                    rel.startsWith("app/", ignoreCase = true) ||
                    rel.startsWith("Resources/gui/", ignoreCase = true) ||
                    rel.startsWith("Resources/app/", ignoreCase = true)

                if (matchedEntry == null && !isAssetLocation) {
                    continue
                }

                val entryKey = matchedEntry?.canonicalKey ?: inferResourceKeyFromPath(relStripped)
                val entryKeyLower = entryKey.lowercase(Locale.US)
                val candidates = listOfNotNull(
                    entryKey,
                    rel,
                    relStripped,
                    file.name,
                    matchedEntry?.relativePath?.takeIf { it.isNotEmpty() },
                    matchedEntry?.canonicalRelativePath?.takeIf { it.isNotEmpty() }
                ).distinct()

                val matchesKeep = keepPatterns.any { pat ->
                    candidates.any { cand -> GenericUiAndroidResourcePruner.matchesKeepPattern(cand, pat) }
                }
                val matchesInfoPlist = infoPlistRefs.any { ref ->
                    ref.equals(file.name, ignoreCase = true) ||
                        ref.equals(file.nameWithoutExtension, ignoreCase = true) ||
                        ref.equals(rel, ignoreCase = true) ||
                        ref.equals(relStripped, ignoreCase = true)
                }

                val isDeadInLinkmap = entryKeyLower in deadKeysLower
                val isLiveInLinkmap = entryKeyLower in liveKeysLower
                val shouldPrune = !matchesKeep && !matchesInfoPlist && when {
                    isLiveInLinkmap -> false
                    isDeadInLinkmap -> true
                    hasLinkmapData && matchedEntry != null -> true
                    else -> false
                }

                if (shouldPrune) {
                    val size = file.length()
                    if (file.delete()) {
                        bytesSaved += size
                        removedFiles.add(file)
                        removedFileSizes[rel] = size
                        strippedKeys.add(entryKey)
                    }
                } else {
                    keptKeys.add(entryKey)
                }
            }
            pruneEmptyBundleDirs(appBundleDir)
        }

        for (k in analysis.liveResourceKeys) {
            keptKeys.add(k)
        }
        for (k in analysis.deadResourceKeys) {
            if (k !in keptKeys) {
                strippedKeys.add(k)
            }
        }

        reportFile.parentFile?.mkdirs()
        val reportText = buildString {
            appendLine("=== GenericUI Apple Resource Usage Report ===")
            appendLine("BYTES SAVED: $bytesSaved bytes")
            appendLine("KEPT R. SYMBOLS (${keptKeys.size}):")
            for (k in keptKeys.sorted()) {
                appendLine("  KEEP $k")
            }
            appendLine("STRIPPED R. SYMBOLS (${strippedKeys.size}):")
            for (k in strippedKeys.sorted()) {
                appendLine("  STRIP $k")
            }
            appendLine("REMOVED FILES (${removedFileSizes.size}):")
            for ((path, size) in removedFileSizes.toSortedMap()) {
                appendLine("  REMOVE $path ($size bytes)")
            }
        }
        reportFile.writeText(reportText, StandardCharsets.UTF_8)

        return PruneSummary(
            keptKeys = keptKeys,
            strippedKeys = strippedKeys,
            removedFiles = removedFiles,
            bytesSaved = bytesSaved,
            reportFile = reportFile
        )
    }

    /**
     * Renders the self-contained Release-only Xcode `PBXShellScriptBuildPhase` script that
     * parses `$(TARGET_TEMP_DIR)/genericui-linkmap.txt` against `genericui-module-resources.json`
     * and prunes unreferenced `R.` assets from the `.app` bundle before code signing.
     */
    fun renderXcodePostLinkPruneScript(
        platformName: String = "ios",
        keepResources: List<String> = emptyList()
    ): String {
        val escapedKeepList = keepResources
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(", ") { "\"" + it.replace("\\", "\\\\").replace("\"", "\\\"") + "\"" }

        return """
            |#!/bin/sh
            |set -e
            |if [ "${'$'}{CONFIGURATION}" != "Release" ]; then
            |  exit 0
            |fi
            |LINKMAP="${'$'}{TARGET_TEMP_DIR}/genericui-linkmap.txt"
            |APP_DIR="${'$'}{TARGET_BUILD_DIR}/${'$'}{WRAPPER_NAME}"
            |RES_DIR="${'$'}{TARGET_BUILD_DIR}/${'$'}{UNLOCALIZED_RESOURCES_FOLDER_PATH}"
            |MANIFEST="${'$'}{SRCROOT}/../../generated/genericui/resources/backends/manifest/genericui-module-resources.json"
            |REPORT="${'$'}{SRCROOT}/../../reports/genericui/$platformName-resource-usage.txt"
            |if [ ! -d "${'$'}APP_DIR" ]; then
            |  exit 0
            |fi
            |export GENERICUI_LINKMAP="${'$'}LINKMAP"
            |export GENERICUI_APP_DIR="${'$'}APP_DIR"
            |export GENERICUI_RES_DIR="${'$'}RES_DIR"
            |export GENERICUI_MANIFEST="${'$'}MANIFEST"
            |export GENERICUI_REPORT="${'$'}REPORT"
            |/usr/bin/python3 - <<'PYEOF'
            |import fnmatch
            |import json
            |import os
            |import plistlib
            |import re
            |from pathlib import Path
            |
            |linkmap = Path(os.environ.get("GENERICUI_LINKMAP", ""))
            |app_dir = Path(os.environ.get("GENERICUI_APP_DIR", ""))
            |res_dir = Path(os.environ.get("GENERICUI_RES_DIR", ""))
            |manifest_path = Path(os.environ.get("GENERICUI_MANIFEST", ""))
            |report_path = Path(os.environ.get("GENERICUI_REPORT", ""))
            |keep_patterns = [$escapedKeepList]
            |
            |kn_re = re.compile(r"(?:^|[:.$\s])(?:R|RC|Resource)[.$](drawable|raw|font|xml|style|styles|mipmap|color|image|string|dimen|integer|bool)(?:[.$#][^#\s]*)?#(?:<get-)?([A-Za-z0-9_]+)>?")
            |objc_re = re.compile(r"[+\-\[]\s*[A-Za-z0-9_]*(?:R|RC|Resource)_?(drawable|raw|font|xml|style|styles|mipmap|color|image|string)\s+([A-Za-z0-9_]+)\s*\]")
            |entry_re = re.compile(r"\[\s*\d+\s*\]\s*(.+)$")
            |
            |def norm_type(raw):
            |    t = raw.lower()
            |    if t == "image": return "drawable"
            |    if t == "styles": return "style"
            |    return t
            |
            |def extract_key(sym):
            |    m = kn_re.search(sym) or objc_re.search(sym)
            |    if not m: return None
            |    name = m.group(2)
            |    if name in ("<init>", "<clinit>", "INSTANCE", "Companion"): return None
            |    return f"{norm_type(m.group(1))}/{name}"
            |
            |live_syms, dead_syms, live_keys, dead_keys = set(), set(), set(), set()
            |if linkmap.is_file():
            |    sec = ""
            |    for line in linkmap.read_text(encoding="utf-8", errors="replace").splitlines():
            |        t = line.strip()
            |        if not t: continue
            |        if t.startswith("#"):
            |            if t.startswith("# Symbols:"): sec = "SYM"
            |            elif t.startswith("# Dead Stripped Symbols:"): sec = "DEAD"
            |            elif t.startswith("# Object files:") or t.startswith("# Sections:"): sec = "OTHER"
            |            continue
            |        if sec not in ("SYM", "DEAD"): continue
            |        m = entry_re.search(t)
            |        if not m: continue
            |        sym = m.group(1).strip()
            |        k = extract_key(sym)
            |        if sec == "SYM":
            |            live_syms.add(sym)
            |            if k: live_keys.add(k)
            |        else:
            |            dead_syms.add(sym)
            |            if k: dead_keys.add(k)
            |dead_keys -= live_keys
            |
            |entries_by_path = {}
            |if manifest_path.is_file():
            |    try:
            |        data = json.loads(manifest_path.read_text(encoding="utf-8"))
            |        for e in data.get("entries", []):
            |            etype = str(e.get("type", "")).lower()
            |            ename = str(e.get("name", ""))
            |            if not etype or not ename: continue
            |            for raw in (str(e.get("relativePath", "")), str(e.get("canonicalRelativePath", ""))):
            |                norm = raw.replace("\\\\", "/").lstrip("/").lower()
            |                if norm:
            |                    entries_by_path.setdefault(norm, (f"{etype}/{ename}", norm))
            |                    stripped = norm.removeprefix("app/").removeprefix("gui/")
            |                    entries_by_path.setdefault(stripped, (f"{etype}/{ename}", norm))
            |    except Exception:
            |        pass
            |
            |plist_refs = set()
            |plist_file = app_dir / "Info.plist"
            |if plist_file.is_file():
            |    try:
            |        with plist_file.open("rb") as pf:
            |            pdata = plistlib.load(pf)
            |        def walk_plist(v):
            |            if isinstance(v, str):
            |                s = v.strip()
            |                if s: plist_refs.add(s)
            |            elif isinstance(v, list):
            |                for i in v: walk_plist(i)
            |            elif isinstance(v, dict):
            |                for val in v.values(): walk_plist(val)
            |        walk_plist(pdata)
            |    except Exception:
            |        pass
            |
            |kept_keys, stripped_keys, removed_files, bytes_saved = set(), set(), [], 0
            |live_lower = {k.lower() for k in live_keys}
            |dead_lower = {k.lower() for k in dead_keys}
            |has_linkmap = bool(live_syms or dead_syms)
            |
            |roots_to_scan = [p for p in [res_dir if res_dir.is_dir() else app_dir] if p.is_dir()]
            |for scan_root in roots_to_scan:
            |    for p in sorted(scan_root.rglob("*")):
            |        if not p.is_file(): continue
            |        rel = p.relative_to(scan_root).as_posix()
            |        lower_rel = rel.lower()
            |        if lower_rel.startswith("_codesignature/") or lower_rel.startswith("frameworks/") or ".lproj/" in lower_rel:
            |            continue
            |        if p.name in ("Info.plist", "PkgInfo", "Assets.car", "embedded.mobileprovision") or "appicon" in lower_rel or "accentcolor" in lower_rel:
            |            continue
            |        rel_s = rel.removeprefix("Resources/").removeprefix("app/").removeprefix("gui/")
            |        matched = entries_by_path.get(lower_rel) or entries_by_path.get(rel_s.lower())
            |        is_asset = lower_rel.startswith("gui/") or lower_rel.startswith("app/") or lower_rel.startswith("resources/gui/") or lower_rel.startswith("resources/app/")
            |        if not matched and not is_asset:
            |            continue
            |        key = matched[0] if matched else f"{(rel_s.split('/')[0] if '/' in rel_s else 'raw').lower()}/{p.stem}"
            |        klow = key.lower()
            |        cands = [key, rel, rel_s, p.name]
            |        is_keep = any(fnmatch.fnmatchcase(c.lower(), pat.lower()) for pat in keep_patterns for c in cands)
            |        is_plist = any(r.lower() in (p.name.lower(), p.stem.lower(), lower_rel, rel_s.lower()) for r in plist_refs)
            |        prune = (not is_keep and not is_plist) and (
            |            (klow in dead_lower and klow not in live_lower) or
            |            (has_linkmap and matched is not None and klow not in live_lower)
            |        )
            |        if prune:
            |            sz = p.stat().st_size
            |            p.unlink()
            |            bytes_saved += sz
            |            removed_files.append((rel, sz))
            |            stripped_keys.add(key)
            |        else:
            |            kept_keys.add(key)
            |
            |kept_keys.update(live_keys)
            |for dk in dead_keys:
            |    if dk not in kept_keys:
            |        stripped_keys.add(dk)
            |
            |report_path.parent.mkdir(parents=True, exist_ok=True)
            |lines = [
            |    "=== GenericUI Apple Resource Usage Report ===",
            |    f"BYTES SAVED: {bytes_saved} bytes",
            |    f"KEPT R. SYMBOLS ({len(kept_keys)}):"
            |] + [f"  KEEP {k}" for k in sorted(kept_keys)] + [
            |    f"STRIPPED R. SYMBOLS ({len(stripped_keys)}):"
            |] + [f"  STRIP {k}" for k in sorted(stripped_keys)] + [
            |    f"REMOVED FILES ({len(removed_files)}):"
            |] + [f"  REMOVE {r} ({s} bytes)" for r, s in sorted(removed_files)]
            |report_path.write_text("\n".join(lines) + "\n", encoding="utf-8")
            |PYEOF
        """.trimMargin()
    }

    private fun extractResourceKeyFromSymbol(symbol: String): String? {
        val m = KN_RES_SYMBOL_REGEX.find(symbol) ?: OBJC_RES_SYMBOL_REGEX.find(symbol) ?: return null
        val rawType = m.groupValues[1].lowercase(Locale.US)
        val member = m.groupValues[2].trim()
        if (member.isEmpty() || member == "INSTANCE" || member == "Companion") return null
        val normType = when (rawType) {
            "image" -> "drawable"
            "styles" -> "style"
            else -> rawType
        }
        return "$normType/$member"
    }

    private fun isProtectedBundlePath(relPath: String, fileName: String, infoPlistRefs: Set<String>): Boolean {
        val lowerRel = relPath.lowercase(Locale.US)
        val lowerName = fileName.lowercase(Locale.US)
        if (lowerName == "info.plist" ||
            lowerName == "pkginfo" ||
            lowerName == "assets.car" ||
            lowerName == "embedded.mobileprovision"
        ) {
            return true
        }
        if (lowerRel.startsWith("_codesignature/") ||
            lowerRel.startsWith("frameworks/") ||
            lowerRel.contains(".lproj/") ||
            lowerRel.contains("appicon.appiconset/") ||
            lowerRel.contains("accentcolor.colorset/")
        ) {
            return true
        }
        if (infoPlistRefs.any { ref -> ref.equals(fileName, ignoreCase = true) || ref.equals(relPath, ignoreCase = true) }) {
            return true
        }
        return false
    }

    private fun inferResourceKeyFromPath(relStripped: String): String {
        val parts = relStripped.split('/').filter { it.isNotEmpty() }
        val category = if (parts.size >= 2) parts.first().lowercase(Locale.US) else "raw"
        val fileName = parts.lastOrNull().orEmpty()
        val stem = fileName.substringBeforeLast('.')
        return "$category/$stem"
    }

    private fun collectInfoPlistValues(infoPlistFile: File?): Set<String> {
        if (infoPlistFile == null || !infoPlistFile.isFile) return emptySet()
        val doc = try {
            val dbf = GenericUiBuiltinSvgToVectorConverter.createSecureDocumentBuilderFactory(namespaceAware = false)
            dbf.newDocumentBuilder().parse(infoPlistFile)
        } catch (_: SAXException) {
            return emptySet()
        } catch (_: IOException) {
            return emptySet()
        } catch (_: ParserConfigurationException) {
            return emptySet()
        }
        val values = linkedSetOf<String>()
        val root = doc.documentElement ?: return values
        fun walk(el: Element) {
            val children = el.childNodes
            for (i in 0 until children.length) {
                val child = children.item(i)
                when (child.nodeType) {
                    Node.ELEMENT_NODE -> {
                        val ce = child as Element
                        if (ce.tagName.equals("string", ignoreCase = true)) {
                            val txt = ce.textContent?.trim().orEmpty()
                            if (txt.isNotEmpty()) values.add(txt)
                        }
                        walk(ce)
                    }
                }
            }
        }
        walk(root)
        return values
    }

    private fun pruneEmptyBundleDirs(root: File) {
        if (!root.isDirectory) return
        root.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                pruneEmptyBundleDirs(child)
                val name = child.name.lowercase(Locale.US)
                if ((name == "gui" || name == "app" || child.invariantSeparatorsPath.contains("/gui/") || child.invariantSeparatorsPath.contains("/app/")) &&
                    child.listFiles().isNullOrEmpty()
                ) {
                    child.delete()
                }
            }
        }
    }
}
