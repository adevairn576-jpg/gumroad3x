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
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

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

    fun buildBatchHtml(batch: DailyBatchDto, currencyFormatter: NumberFormat): String = buildString {
        val esc: (String) -> String = { TextUtils.htmlEncode(it) }
        append("<!DOCTYPE html><html lang='pt-BR'><head><meta charset='utf-8'>")
        append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>")
        append("<title>Gumroad 3x Dia Studio — ${esc(batch.niche)}</title>")
        append("<style>")
        append(":root{--bg:#0f1115;--surface:#181b22;--variant:#222631;--border:#2e3342;--pink:#ff90e8;--green:#22c55e;--text:#f8fafc;--muted:#94a3b8;}")
        append("*{box-sizing:border-box;} body{margin:0;padding:16px;background:var(--bg);color:var(--text);font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;line-height:1.6;}")
        append(".wrap{max-width:680px;margin:0 auto;} .header{padding:14px 0 18px;border-bottom:1px solid var(--border);margin-bottom:18px;}")
        append("h1{margin:0;font-size:20px;color:var(--pink);} .sub{margin:4px 0 0;color:var(--muted);font-size:13px;}")
        append(".card{background:var(--surface);border:1px solid var(--border);border-radius:16px;padding:18px;margin-bottom:20px;}")
        append(".price-bar{background:rgba(34,197,94,0.12);border:1px solid rgba(34,197,94,0.28);border-radius:10px;padding:12px;margin-bottom:14px;}")
        append(".price{font-size:19px;font-weight:800;color:var(--green);} .anchor{text-decoration:line-through;color:var(--muted);margin-left:8px;font-size:13px;}")
        append(".tier{display:inline-block;background:var(--green);color:#0f1115;font-weight:800;font-size:11px;padding:3px 8px;border-radius:6px;margin-top:6px;}")
        append(".payout{font-size:12px;color:var(--muted);margin-top:4px;}")
        append("h2{font-size:17px;margin:10px 0 6px;} h3{font-size:14px;color:var(--pink);margin:16px 0 6px;text-transform:uppercase;letter-spacing:0.04em;}")
        append("p,li{font-size:14px;color:var(--text);} ul{padding-left:18px;} pre{background:var(--bg);border:1px solid var(--border);padding:12px;border-radius:10px;white-space:pre-wrap;word-break:break-word;font-size:13px;}")
        append(".actions{display:grid;grid-template-columns:1fr 1fr;gap:8px;margin:12px 0;} .btn{min-height:46px;border-radius:10px;border:1px solid var(--border);background:var(--variant);color:var(--text);font-weight:700;font-size:13px;cursor:pointer;padding:10px;}")
        append(".btn-primary{background:var(--pink);color:#0f1115;border-color:var(--pink);grid-column:1 / -1;}")
        append("@media print{body{background:#fff !important;color:#111827 !important;} .card{background:#fff !important;border:1px solid #d1d5db !important;break-inside:avoid;} .no-print{display:none !important;} p,li,h2{color:#111827 !important;} pre{background:#f3f4f6 !important;color:#111827 !important;border:1px solid #d1d5db !important;}}")
        append("</style></head><body><div class='wrap'>")
        append("<div class='header'><h1>⚡ Gumroad 3x Dia Studio</h1><p class='sub'>${esc(batch.niche)} • ${esc(batch.focusKeyword)} • ${esc(batch.date)}</p></div>")

        batch.products.forEachIndexed { idx, product ->
            val descText = buildString {
                appendLine(product.salesTitle)
                appendLine()
                appendLine(product.hook)
                appendLine()
                appendLine("--- What's Included ---")
                product.whatsIncluded.forEach { appendLine("• $it") }
                appendLine()
                appendLine("--- Key Benefits ---")
                product.bulletBenefits.forEach { appendLine("• $it") }
                appendLine()
                appendLine("--- FAQ ---")
                product.shortFaq.forEach {
                    appendLine("Q: ${it.question}")
                    appendLine("A: ${it.answer}")
                }
            }
            val tagsText = product.gumroadTags.joinToString(", ")

            append("<article class='card'>")
            append("<div class='price-bar'>")
            append("<div><span class='price'>${esc(currencyFormatter.format(product.recommendedPrice))} USD</span><span class='anchor'>${esc(currencyFormatter.format(product.anchorPrice))}</span></div>")
            append("<div class='payout'>Repasse Líquido: ~${esc(currencyFormatter.format(product.netPayoutDirect))} (Direto) | ~${esc(currencyFormatter.format(product.netPayoutDiscover))} (Discover)</div>")
            append("<span class='tier'>${esc(product.pricingTier)}</span>")
            append("</div>")
            append("<h2>Produto #${idx + 1}: ${esc(product.title)}</h2>")
            append("<p style='color:var(--muted);'>${esc(product.pricingRationale)}</p>")
            append("<textarea id='desc-$idx' style='display:none;'>${esc(descText)}</textarea>")
            append("<textarea id='tags-$idx' style='display:none;'>${esc(tagsText)}</textarea>")
            append("<div class='actions no-print'>")
            append("<button type='button' class='btn' onclick=\"copyFrom('desc-$idx','Descrição copiada!')\">📋 Copiar Descrição</button>")
            append("<button type='button' class='btn' onclick=\"copyFrom('tags-$idx','Tags copiadas!')\">🏷️ Copiar Tags</button>")
            append("<button type='button' class='btn btn-primary' onclick='window.print()'>📄 Salvar / Imprimir PDF</button>")
            append("</div>")
            append("<h3>Practical Guide</h3><p>${esc(product.practicalGuide).replace("\n", "<br>")}</p>")
            append("<h3>Action Checklists</h3><ul>")
            product.actionChecklists.forEach { append("<li>&#9744; ${esc(it)}</li>") }
            append("</ul>")
            append("<h3>Frameworks</h3><p>${esc(product.frameworks).replace("\n", "<br>")}</p>")
            append("<h3>Templates &amp; Prompts</h3><pre>${esc(product.templatesAndPrompts)}</pre>")
            append("<h3>Gumroad Sales Page</h3><p><strong>${esc(product.salesTitle)}</strong></p><p>${esc(product.hook)}</p>")
            if (product.whatsIncluded.isNotEmpty()) {
                append("<p><strong>What's Included:</strong></p><ul>")
                product.whatsIncluded.forEach { append("<li>${esc(it)}</li>") }
                append("</ul>")
            }
            if (product.bulletBenefits.isNotEmpty()) {
                append("<p><strong>Key Benefits:</strong></p><ul>")
                product.bulletBenefits.forEach { append("<li>${esc(it)}</li>") }
                append("</ul>")
            }
            if (product.shortFaq.isNotEmpty()) {
                append("<p><strong>FAQ:</strong></p><ul>")
                product.shortFaq.forEach { append("<li><strong>Q: ${esc(it.question)}</strong><br>A: ${esc(it.answer)}</li>") }
                append("</ul>")
            }
            append("<p><strong>Tags:</strong> ${esc(tagsText)}</p>")
            append("</article>")
        }

        append("</div><script>")
        append("function copyFrom(id,msg){var el=document.getElementById(id);if(!el)return;if(navigator.clipboard){navigator.clipboard.writeText(el.value).then(function(){alert(msg);});}else{el.style.display='block';el.select();document.execCommand('copy');el.style.display='none';alert(msg);}}")
        append("</script></body></html>")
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

    fun buildBatchZipBytes(batch: DailyBatchDto, currencyFormatter: NumberFormat): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun addEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            addEntry("index.html", buildBatchHtml(batch, currencyFormatter))
            addEntry("lote-completo.md", buildBatchMarkdown(batch, currencyFormatter))

            batch.products.forEachIndexed { idx, product ->
                val slug = sanitizeFileName(product.title)
                addEntry("produto-${idx + 1}-$slug.md", buildProductMarkdown(product, currencyFormatter))
                addEntry("produto-${idx + 1}-$slug.html", buildProductHtml(product, currencyFormatter))
            }
        }
        return baos.toByteArray()
    }

    fun saveFileToDownloadsIfSupported(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String
    ): Boolean = saveBytesToDownloadsIfSupported(
        context = context,
        fileName = fileName,
        mimeType = mimeType,
        bytes = content.toByteArray(Charsets.UTF_8)
    )

    fun saveBytesToDownloadsIfSupported(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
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
                outputStream.write(bytes)
            } ?: return false
            true
        } catch (_: Exception) {
            false
        }
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Boolean =
        writeBytesToUri(context, uri, content.toByteArray(Charsets.UTF_8))

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(bytes)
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
