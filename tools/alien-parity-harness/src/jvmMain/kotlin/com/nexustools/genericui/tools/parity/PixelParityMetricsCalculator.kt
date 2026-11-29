package com.nexustools.genericui.tools.parity

import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageColorSpace
import com.nexustools.genericui.image.ImageEncodeOptions
import com.nexustools.genericui.image.ImageFormat
import com.nexustools.genericui.image.ImageLoader
import com.nexustools.genericui.image.PixelFormat
import java.io.File
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Computes pixel parity metrics (`exactMatch%`, `tolerantMatch%`, `RMSE`, `PSNR dB`, 8x8-window `SSIM`)
 * and DOM box IoU comparisons between Headless Chrome and Alien WebView renders, emitting visual
 * side-by-side PNGs, RGBA diff heatmaps, and structured `diff-report.json` files into `build/parity-reports/<caseId>/`.
 */
object PixelParityMetricsCalculator {

    data class DomBoxDiff(
        val selectorHint: String,
        val iou: Double,
        val chromeBox: HeadlessChromeCdpRunner.LayoutBox,
        val alienBox: HeadlessChromeCdpRunner.LayoutBox?
    )

    data class ParityReport(
        val caseId: String,
        val width: Int,
        val height: Int,
        val exactMatchPercent: Double,
        val tolerantMatchPercent: Double,
        val rmse: Double,
        val psnrDb: Double,
        val ssim: Double,
        val domBoxCountChrome: Int,
        val domBoxCountAlien: Int,
        val domIouMean: Double,
        val unmatchedChromeBoxes: Int,
        val unmatchedAlienBoxes: Int,
        val reportDirPath: String
    )

    fun compareAndWriteReport(
        caseId: String,
        chrome: HeadlessChromeCdpRunner.ChromeCaptureResult,
        alien: AlienHeadlessRenderer.AlienCaptureResult,
        reportRootDir: File = File("build/parity-reports")
    ): ParityReport {
        val w = minOf(chrome.width, alien.width)
        val h = minOf(chrome.height, alien.height)
        val totalPixels = (w * h).coerceAtLeast(1)

        var exactMatches = 0L
        var tolerantMatches = 0L
        var sqErrSum = 0.0
        val heatmapRgba = ByteArray(w * h * 4)
        val lumChrome = DoubleArray(w * h)
        val lumAlien = DoubleArray(w * h)

        for (y in 0 until h) {
            for (x in 0 until w) {
                val pIdx = y * w + x
                val cOff = (y * chrome.width + x) * 4
                val aOff = (y * alien.width + x) * 4
                val cr = (chrome.rgbaBytes.getOrNull(cOff)?.toInt() ?: 0) and 0xFF
                val cg = (chrome.rgbaBytes.getOrNull(cOff + 1)?.toInt() ?: 0) and 0xFF
                val cb = (chrome.rgbaBytes.getOrNull(cOff + 2)?.toInt() ?: 0) and 0xFF
                val ar = (alien.rgbaBytes.getOrNull(aOff)?.toInt() ?: 0) and 0xFF
                val ag = (alien.rgbaBytes.getOrNull(aOff + 1)?.toInt() ?: 0) and 0xFF
                val ab = (alien.rgbaBytes.getOrNull(aOff + 2)?.toInt() ?: 0) and 0xFF

                val dr = abs(cr - ar)
                val dg = abs(cg - ag)
                val db = abs(cb - ab)
                val maxDiff = max(dr, max(dg, db))
                if (maxDiff == 0) exactMatches++
                if (maxDiff <= 8) tolerantMatches++
                sqErrSum += (dr * dr + dg * dg + db * db).toDouble()

                lumChrome[pIdx] = 0.299 * cr + 0.587 * cg + 0.114 * cb
                lumAlien[pIdx] = 0.299 * ar + 0.587 * ag + 0.114 * ab

                val hOff = pIdx * 4
                val norm = (maxDiff / 255.0).coerceIn(0.0, 1.0)
                if (maxDiff == 0) {
                    // Dim grayscale reference when pixel matches identically
                    val g = ((lumChrome[pIdx] * 0.25).roundToInt()).coerceIn(0, 255)
                    heatmapRgba[hOff] = g.toByte()
                    heatmapRgba[hOff + 1] = g.toByte()
                    heatmapRgba[hOff + 2] = g.toByte()
                    heatmapRgba[hOff + 3] = 255.toByte()
                } else {
                    val hr = (norm * 255.0).roundToInt().coerceIn(0, 255)
                    val hg = ((1.0 - abs(norm - 0.5) * 2.0) * 200.0).roundToInt().coerceIn(0, 255)
                    val hb = ((1.0 - norm) * 255.0).roundToInt().coerceIn(0, 255)
                    heatmapRgba[hOff] = hr.toByte()
                    heatmapRgba[hOff + 1] = hg.toByte()
                    heatmapRgba[hOff + 2] = hb.toByte()
                    heatmapRgba[hOff + 3] = 255.toByte()
                }
            }
        }

        val mse = sqErrSum / (totalPixels * 3.0)
        val rmse = sqrt(mse)
        val psnr = if (rmse <= 1e-9) 99.0 else 20.0 * log10(255.0 / rmse)
        val ssim = computeWindowedSsim(lumChrome, lumAlien, w, h)
        val exactPct = (exactMatches * 100.0) / totalPixels
        val tolerantPct = (tolerantMatches * 100.0) / totalPixels

        val (boxDiffs, domIouMean, unmatchedAlien) = computeDomBoxDiffs(chrome.layoutBoxes, alien.layoutBoxes)
        val unmatchedChrome = boxDiffs.count { it.alienBox == null }

        val safeCaseId = caseId.replace(Regex("""[^A-Za-z0-9._-]"""), "_")
        val caseDir = File(reportRootDir, safeCaseId).apply { mkdirs() }

        if (chrome.pngBytes.isNotEmpty()) {
            File(caseDir, "chrome.png").writeBytes(chrome.pngBytes)
        }
        if (alien.pngBytes.isNotEmpty()) {
            File(caseDir, "alien.png").writeBytes(alien.pngBytes)
        }
        val heatPng = ImageLoader.encode(
            ImageBuffer(w, h, PixelFormat.RGBA_8888, ImageColorSpace.SRGB, heatmapRgba),
            ImageEncodeOptions(format = ImageFormat.PNG)
        )
        File(caseDir, "diff-heatmap.png").writeBytes(heatPng)

        val sideBySideW = w * 2 + 4
        val sbsRgba = ByteArray(sideBySideW * h * 4)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val cOff = (y * chrome.width + x) * 4
                val aOff = (y * alien.width + x) * 4
                val leftOff = (y * sideBySideW + x) * 4
                val rightOff = (y * sideBySideW + (w + 4 + x)) * 4
                for (k in 0..3) {
                    sbsRgba[leftOff + k] = chrome.rgbaBytes.getOrNull(cOff + k) ?: 0
                    sbsRgba[rightOff + k] = alien.rgbaBytes.getOrNull(aOff + k) ?: 0
                }
            }
            for (dx in 0 until 4) {
                val divOff = (y * sideBySideW + w + dx) * 4
                sbsRgba[divOff] = 128.toByte()
                sbsRgba[divOff + 1] = 128.toByte()
                sbsRgba[divOff + 2] = 128.toByte()
                sbsRgba[divOff + 3] = 255.toByte()
            }
        }
        val sbsPng = ImageLoader.encode(
            ImageBuffer(sideBySideW, h, PixelFormat.RGBA_8888, ImageColorSpace.SRGB, sbsRgba),
            ImageEncodeOptions(format = ImageFormat.PNG)
        )
        File(caseDir, "side-by-side.png").writeBytes(sbsPng)

        val report = ParityReport(
            caseId = safeCaseId,
            width = w,
            height = h,
            exactMatchPercent = exactPct,
            tolerantMatchPercent = tolerantPct,
            rmse = rmse,
            psnrDb = psnr,
            ssim = ssim,
            domBoxCountChrome = chrome.layoutBoxes.size,
            domBoxCountAlien = alien.layoutBoxes.size,
            domIouMean = domIouMean,
            unmatchedChromeBoxes = unmatchedChrome,
            unmatchedAlienBoxes = unmatchedAlien,
            reportDirPath = caseDir.absolutePath
        )

        val jsonText = buildDiffReportJson(report, boxDiffs, chrome.finalUrl, alien.finalUrl, alien.jsErrors)
        File(caseDir, "diff-report.json").writeText(jsonText)
        return report
    }

    private fun computeWindowedSsim(a: DoubleArray, b: DoubleArray, w: Int, h: Int): Double {
        val win = 8
        val c1 = (0.01 * 255.0) * (0.01 * 255.0)
        val c2 = (0.03 * 255.0) * (0.03 * 255.0)
        var ssimSum = 0.0
        var windows = 0
        var y = 0
        while (y + win <= h) {
            var x = 0
            while (x + win <= w) {
                var meanA = 0.0
                var meanB = 0.0
                for (wy in 0 until win) {
                    val rowOff = (y + wy) * w + x
                    for (wx in 0 until win) {
                        meanA += a[rowOff + wx]
                        meanB += b[rowOff + wx]
                    }
                }
                val n = (win * win).toDouble()
                meanA /= n
                meanB /= n
                var varA = 0.0
                var varB = 0.0
                var cov = 0.0
                for (wy in 0 until win) {
                    val rowOff = (y + wy) * w + x
                    for (wx in 0 until win) {
                        val da = a[rowOff + wx] - meanA
                        val db = b[rowOff + wx] - meanB
                        varA += da * da
                        varB += db * db
                        cov += da * db
                    }
                }
                varA /= (n - 1.0)
                varB /= (n - 1.0)
                cov /= (n - 1.0)
                val num = (2.0 * meanA * meanB + c1) * (2.0 * cov + c2)
                val den = (meanA * meanA + meanB * meanB + c1) * (varA + varB + c2)
                ssimSum += if (den == 0.0) 1.0 else (num / den)
                windows++
                x += win
            }
            y += win
        }
        return if (windows == 0) 1.0 else ssimSum / windows
    }

    private fun computeDomBoxDiffs(
        chromeBoxes: List<HeadlessChromeCdpRunner.LayoutBox>,
        alienBoxes: List<HeadlessChromeCdpRunner.LayoutBox>
    ): Triple<List<DomBoxDiff>, Double, Int> {
        val usedAlien = BooleanArray(alienBoxes.size)
        val diffs = ArrayList<DomBoxDiff>(chromeBoxes.size)
        var iouSum = 0.0
        for (cBox in chromeBoxes) {
            var bestIdx = -1
            var bestScore = -1.0
            var bestIou = 0.0
            for (j in alienBoxes.indices) {
                if (usedAlien[j]) continue
                val aBox = alienBoxes[j]
                if (aBox.tagName != cBox.tagName) continue
                val iou = boxIou(cBox, aBox)
                val idBonus = if (cBox.id.isNotEmpty() && cBox.id == aBox.id) 2.0 else 0.0
                val clsBonus = if (cBox.classes.isNotEmpty() && cBox.classes == aBox.classes) 0.5 else 0.0
                val score = iou + idBonus + clsBonus
                if (score > bestScore) {
                    bestScore = score
                    bestIdx = j
                    bestIou = iou
                }
            }
            val matched = if (bestIdx >= 0) {
                usedAlien[bestIdx] = true
                alienBoxes[bestIdx]
            } else {
                null
            }
            val hint = buildString {
                append(cBox.tagName)
                if (cBox.id.isNotEmpty()) append('#').append(cBox.id)
                else if (cBox.classes.isNotEmpty()) append('.').append(cBox.classes.split(' ').first())
            }
            diffs.add(DomBoxDiff(hint, bestIou, cBox, matched))
            iouSum += bestIou
        }
        val meanIou = if (chromeBoxes.isEmpty()) 1.0 else iouSum / chromeBoxes.size
        val unmatchedAlien = usedAlien.count { !it }
        return Triple(diffs, meanIou, unmatchedAlien)
    }

    private fun boxIou(a: HeadlessChromeCdpRunner.LayoutBox, b: HeadlessChromeCdpRunner.LayoutBox): Double {
        val ix0 = max(a.x, b.x)
        val iy0 = max(a.y, b.y)
        val ix1 = min(a.x + a.width, b.x + b.width)
        val iy1 = min(a.y + a.height, b.y + b.height)
        val iw = (ix1 - ix0).coerceAtLeast(0.0)
        val ih = (iy1 - iy0).coerceAtLeast(0.0)
        val inter = iw * ih
        val areaA = (a.width * a.height).coerceAtLeast(0.0)
        val areaB = (b.width * b.height).coerceAtLeast(0.0)
        val union = areaA + areaB - inter
        return if (union <= 0.0) 0.0 else inter / union
    }

    private fun buildDiffReportJson(
        report: ParityReport,
        diffs: List<DomBoxDiff>,
        chromeFinalUrl: String,
        alienFinalUrl: String,
        jsErrors: List<String>
    ): String = buildString {
        fun esc(s: String): String = s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        fun fmt(d: Double): String = ((d * 10000.0).roundToInt() / 10000.0).toString()
        append("{\n")
        append("""  "caseId": "${esc(report.caseId)}",${'\n'}""")
        append("""  "chromeFinalUrl": "${esc(chromeFinalUrl)}",${'\n'}""")
        append("""  "alienFinalUrl": "${esc(alienFinalUrl)}",${'\n'}""")
        append("""  "viewport": { "width": ${report.width}, "height": ${report.height} },${'\n'}""")
        append("""  "metrics": {${'\n'}""")
        append("""    "exactMatchPercent": ${fmt(report.exactMatchPercent)},${'\n'}""")
        append("""    "tolerantMatchPercent": ${fmt(report.tolerantMatchPercent)},${'\n'}""")
        append("""    "rmse": ${fmt(report.rmse)},${'\n'}""")
        append("""    "psnrDb": ${fmt(report.psnrDb)},${'\n'}""")
        append("""    "ssim": ${fmt(report.ssim)},${'\n'}""")
        append("""    "domIouMean": ${fmt(report.domIouMean)},${'\n'}""")
        append("""    "domBoxCountChrome": ${report.domBoxCountChrome},${'\n'}""")
        append("""    "domBoxCountAlien": ${report.domBoxCountAlien},${'\n'}""")
        append("""    "unmatchedChromeBoxes": ${report.unmatchedChromeBoxes},${'\n'}""")
        append("""    "unmatchedAlienBoxes": ${report.unmatchedAlienBoxes}${'\n'}""")
        append("""  },${'\n'}""")
        append("""  "alienJsErrorCount": ${jsErrors.size},${'\n'}""")
        val topMismatches = diffs.sortedBy { it.iou }.take(15)
        append("""  "lowestIouBoxes": [${'\n'}""")
        topMismatches.forEachIndexed { idx, d ->
            append("""    { "selector": "${esc(d.selectorHint)}", "iou": ${fmt(d.iou)}, "chrome": [${fmt(d.chromeBox.x)}, ${fmt(d.chromeBox.y)}, ${fmt(d.chromeBox.width)}, ${fmt(d.chromeBox.height)}]""")
            if (d.alienBox != null) {
                append(""", "alien": [${fmt(d.alienBox.x)}, ${fmt(d.alienBox.y)}, ${fmt(d.alienBox.width)}, ${fmt(d.alienBox.height)}] }""")
            } else {
                append(""", "alien": null }""")
            }
            if (idx < topMismatches.lastIndex) append(',')
            append('\n')
        }
        append("  ]\n")
        append("}\n")
    }
}
