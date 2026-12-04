package com.example.ui.utils

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.MediaStore
import android.text.TextUtils
import android.webkit.WebView
import com.example.data.model.DailyBatchDto
import com.example.data.model.ProductItem
import java.text.NumberFormat

object ExportUtils {

    fun sanitizeFileName(name: String): String {
        val cleaned = name.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        return if (cleaned.isBlank()) "gumroad-product" else cleaned.take(50)
    }

    fun buildProductMarkdown(product: ProductItem, currencyFormatter: NumberFormat): String = buildString {
        appendLine("# ${product.title}")
        appendLine()
        appendLine("**Launch Price:** ${currencyFormatter.format(product.recommendedPrice)} (Anchor: ~~${currencyFormatter.format(product.anchorPrice)}~~)")
        appendLine("**Tier:** ${product.pricingTier}")
        appendLine("**Net Payout:** ~${currencyFormatter.format(product.netPayoutDirect)} (Direct) | ~${currencyFormatter.format(product.netPayoutDiscover)} (Discover)")
        appendLine("**Pricing Rationale:** ${product.pricingRationale}")
        appendLine()
        appendLine("---")
        appendLine()
        appendLine("## 1. Practical Guide")
        appendLine()
        appendLine(product.practicalGuide)
        appendLine()
        appendLine("## 2. Action Checklists")
        appendLine()
        product.actionChecklists.forEach { appendLine("- [ ] $it") }
        appendLine()
        appendLine("## 3. Frameworks")
        appendLine()
        appendLine(product.frameworks)
        appendLine()
        appendLine("## 4. Ready-to-Use Templates & Prompts")
        appendLine()
        appendLine("```")
        appendLine(product.templatesAndPrompts)
        appendLine("```")
        appendLine()
        appendLine("---")
        appendLine()
        appendLine("## 5. Gumroad Sales Page Copy")
        appendLine()
        appendLine("### ${product.salesTitle}")
        appendLine()
        appendLine(product.hook)
        appendLine()
        appendLine("**What's Included:**")
        product.whatsIncluded.forEach { appendLine("- $it") }
        appendLine()
        appendLine("**Key Benefits:**")
        product.bulletBenefits.forEach { appendLine("- $it") }
        appendLine()
        appendLine("**FAQ:**")
        product.shortFaq.forEach {
            appendLine("- **Q: ${it.question}**")
            appendLine("  A: ${it.answer}")
        }
        appendLine()
        appendLine("**Tags:** ${product.gumroadTags.joinToString(", ")}")
    }

    fun buildBatchMarkdown(batch: DailyBatchDto, currencyFormatter: NumberFormat): String = buildString {
        appendLine("# Gumroad 3x Daily Studio — ${batch.niche}")
        appendLine("**Date:** ${batch.date} | **Focus:** ${batch.focusKeyword}")
        appendLine()
        batch.products.forEachIndexed { idx, product ->
            appendLine("==================================================")
            appendLine("PRODUCT ${idx + 1} OF ${batch.products.size}")
            appendLine("==================================================")
            appendLine()
            append(buildProductMarkdown(product, currencyFormatter))
            appendLine()
        }
    }

    fun buildProductHtml(product: ProductItem, currencyFormatter: NumberFormat): String = buildString {
        val esc: (String) -> String = { TextUtils.htmlEncode(it) }
        append("<!DOCTYPE html><html><head><meta charset='utf-8'>")
        append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>")
        append("<style>")
        append("body { font-family: sans-serif; padding: 24px; color: #111827; background: #ffffff; line-height: 1.6; }")
        append("h1 { color: #d946ef; font-size: 22px; margin-bottom: 6px; }")
        append(".badge { display: inline-block; background: #22c55e; color: #ffffff; padding: 6px 12px; border-radius: 6px; font-weight: bold; font-size: 13px; margin-bottom: 14px; }")
        append("h2 { color: #111827; font-size: 17px; margin-top: 22px; border-bottom: 2px solid #e5e7eb; padding-bottom: 6px; }")
        append("h3 { color: #1f2937; font-size: 15px; margin-top: 14px; }")
        append("p, li { font-size: 14px; color: #374151; }")
        append("ul { padding-left: 18px; }")
        append("li, .checklist-item { display: block; margin-bottom: 6px; }")
        append(".prompt-box { background: #f3f4f6; border: 1px solid #d1d5db; padding: 12px; border-radius: 8px; font-family: monospace; font-size: 13px; white-space: pre-wrap; word-break: break-word; color: #111827; }")

        append("@media print {")
        append("  @page { margin: 12mm; }")
        append("  body { background: #ffffff !important; color: #111827 !important; overflow: visible !important; }")
        append("  .no-print, button, header, nav { display: none !important; }")
        append("  h1, h2, h3, h4 { break-after: avoid !important; page-break-after: avoid !important; }")
        append("  pre, code, .prompt-box, li, .checklist-item, tr { break-inside: avoid !important; page-break-inside: avoid !important; }")
        append("  pre, .prompt-box { white-space: pre-wrap !important; word-break: break-word !important; background: #f3f4f6 !important; color: #111827 !important; border: 1px solid #d1d5db !important; }")
        append("}")

        append("</style></head><body>")
        append("<h1>${esc(product.title)}</h1>")
        append("<div class='badge'>${esc(currencyFormatter.format(product.recommendedPrice))} USD (Anchor: ${esc(currencyFormatter.format(product.anchorPrice))}) • ${esc(product.pricingTier)}</div>")
        append("<p><strong>Pricing Rationale:</strong> ${esc(product.pricingRationale)}</p>")

        append("<h2>1. Practical Guide</h2>")
        append("<p>${esc(product.practicalGuide).replace("\n", "<br>")}</p>")

        append("<h2>2. Action Checklists</h2>")
        append("<ul>")
        product.actionChecklists.forEach { append("<li class='checklist-item'>&#9744; ${esc(it)}</li>") }
        append("</ul>")

        append("<h2>3. Frameworks</h2>")
        append("<p>${esc(product.frameworks).replace("\n", "<br>")}</p>")

        append("<h2>4. Ready-to-Use Templates &amp; Prompts</h2>")
        append("<pre class='prompt-box'>${esc(product.templatesAndPrompts)}</pre>")

        append("<h2>5. Gumroad Sales Page Announcement</h2>")
        append("<h3>${esc(product.salesTitle)}</h3>")
        append("<p><strong>Hook:</strong> ${esc(product.hook)}</p>")
        if (product.whatsIncluded.isNotEmpty()) {
            append("<p><strong>What's Included:</strong></p><ul>")
            product.whatsIncluded.forEach { append("<li>&bull; ${esc(it)}</li>") }
            append("</ul>")
        }
        if (product.bulletBenefits.isNotEmpty()) {
            append("<p><strong>Key Benefits:</strong></p><ul>")
            product.bulletBenefits.forEach { append("<li>&#10003; ${esc(it)}</li>") }
            append("</ul>")
        }
        if (product.shortFaq.isNotEmpty()) {
            append("<p><strong>Short FAQ:</strong></p><ul>")
            product.shortFaq.forEach { faq ->
                append("<li><strong>Q: ${esc(faq.question)}</strong><br>A: ${esc(faq.answer)}</li>")
            }
            append("</ul>")
        }
        append("<p><strong>Tags:</strong> ${esc(product.gumroadTags.joinToString(", "))}</p>")
        append("</body></html>")
    }

    fun printWebViewAsPdf(context: Context, webView: WebView, title: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "${sanitizeFileName(title)}-gumroad-studio"
        val printAdapter = webView.createPrintDocumentAdapter(jobName)
        printManager.print(
            jobName,
            printAdapter,
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .build()
        )
    }

    fun saveFileToDownloadsIfSupported(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return try {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/GumroadStudio")
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues) ?: return false
            resolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(content.toByteArray(Charsets.UTF_8))
            } ?: return false
            true
        } catch (_: Exception) {
            false
        }
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(content.toByteArray(Charsets.UTF_8))
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareText(context: Context, title: String, content: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, content)
        }
        context.startActivity(Intent.createChooser(intent, "Compartilhar infoproduto"))
    }
}
