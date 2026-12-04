package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ProductItem
import com.example.ui.theme.*
import com.example.ui.utils.ExportUtils
import com.example.ui.viewmodel.StudioUiState
import com.example.ui.viewmodel.StudioViewModel
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedBatchesState by viewModel.savedBatchesState.collectAsStateWithLifecycle()

    var selectedNiche by remember { mutableStateOf("Templates Notion e Produtividade") }
    var focusKeyword by remember { mutableStateOf("") }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var activePdfProduct by remember { mutableStateOf<ProductItem?>(null) }
    var expandedProductIndex by remember { mutableStateOf<Int?>(0) }
    var pendingSaveContent by remember { mutableStateOf<String?>(null) }
    var pendingHtmlContent by remember { mutableStateOf<String?>(null) }
    var pendingZipBytes by remember { mutableStateOf<ByteArray?>(null) }

    val niches = listOf(
        "Templates Notion e Produtividade",
        "Prompts e Fluxos de IA",
        "Planilhas e Finanças",
        "Empreendedorismo Solo e Renda Extra",
        "Contratos e Sistemas Freelance"
    )

    val currencyFormatter = remember { NumberFormat.getCurrencyInstance(Locale.US) }

    val createMdLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val contentToSave = pendingSaveContent
        pendingSaveContent = null
        if (uri != null && contentToSave != null) {
            val saved = ExportUtils.writeTextToUri(context, uri, contentToSave)
            val msg = if (saved) "Arquivo salvo no celular!" else "Não foi possível salvar o arquivo."
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val createHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        val contentToSave = pendingHtmlContent
        pendingHtmlContent = null
        if (uri != null && contentToSave != null) {
            val saved = ExportUtils.writeTextToUri(context, uri, contentToSave)
            val msg = if (saved) "index.html salvo no celular!" else "Não foi possível salvar o index.html."
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val createZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val bytesToSave = pendingZipBytes
        pendingZipBytes = null
        if (uri != null && bytesToSave != null) {
            val saved = ExportUtils.writeBytesToUri(context, uri, bytesToSave)
            val msg = if (saved) "Arquivo .zip salvo no celular!" else "Não foi possível salvar o .zip."
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun downloadMarkdownFile(suggestedBaseName: String, content: String) {
        val fileName = "${ExportUtils.sanitizeFileName(suggestedBaseName)}.md"
        val savedDirect = ExportUtils.saveFileToDownloadsIfSupported(
            context = context,
            fileName = fileName,
            mimeType = "text/markdown",
            content = content
        )
        if (savedDirect) {
            Toast.makeText(
                context,
                "Baixado em Downloads/GumroadStudio/$fileName",
                Toast.LENGTH_LONG
            ).show()
        } else {
            pendingSaveContent = content
            createMdLauncher.launch(fileName)
        }
    }

    fun downloadHtmlFile(fileName: String, content: String) {
        val savedDirect = ExportUtils.saveFileToDownloadsIfSupported(
            context = context,
            fileName = fileName,
            mimeType = "text/html",
            content = content
        )
        if (savedDirect) {
            Toast.makeText(
                context,
                "Baixado em Downloads/GumroadStudio/$fileName",
                Toast.LENGTH_LONG
            ).show()
        } else {
            pendingHtmlContent = content
            createHtmlLauncher.launch(fileName)
        }
    }

    fun downloadZipFile(suggestedBaseName: String, bytes: ByteArray) {
        val fileName = "${ExportUtils.sanitizeFileName(suggestedBaseName)}.zip"
        val savedDirect = ExportUtils.saveBytesToDownloadsIfSupported(
            context = context,
            fileName = fileName,
            mimeType = "application/zip",
            bytes = bytes
        )
        if (savedDirect) {
            Toast.makeText(
                context,
                "Baixado em Downloads/GumroadStudio/$fileName (com index.html)",
                Toast.LENGTH_LONG
            ).show()
        } else {
            pendingZipBytes = bytes
            createZipLauncher.launch(fileName)
        }
    }

    if (uiState is StudioUiState.Success || uiState is StudioUiState.Error) {
        BackHandler {
            viewModel.resetToIdle()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Gumroad 3x Dia Studio",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Ferramenta de lançamento mobile rápido",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showHistoryDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("history_button")
                    ) {
                        Icon(Icons.Default.History, contentDescription = "Histórico", tint = GumroadPink)
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sair da conta",
                            tint = TextSecondary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
            )
        },
        containerColor = DarkBackground
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val state = uiState) {
                is StudioUiState.Idle -> {
                    GeneratorForm(
                        niches = niches,
                        selectedNiche = selectedNiche,
                        onNicheSelected = { selectedNiche = it },
                        focusKeyword = focusKeyword,
                        onFocusKeywordChanged = { focusKeyword = it },
                        onGenerate = {
                            viewModel.generateProducts(selectedNiche, focusKeyword)
                        }
                    )
                }

                is StudioUiState.Generating -> {
                    GeneratingView(step = state.step, message = state.message)
                }

                is StudioUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Erro de Geração",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = { viewModel.resetToIdle() },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("retry_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = GumroadPink)
                        ) {
                            Text("Tentar Novamente", color = DarkBackground, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                is StudioUiState.Success -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        contentPadding = PaddingValues(vertical = 16.dp)
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Os 3 Infoprodutos de Hoje",
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = TextPrimary
                                        )
                                        Text(
                                            "${state.batch.niche} • ${state.batch.date}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.resetToIdle() },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("new_batch_button"),
                                        border = BorderStroke(1.dp, BorderColor),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Novo Lote", fontSize = 12.sp)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val md = ExportUtils.buildBatchMarkdown(state.batch, currencyFormatter)
                                            downloadMarkdownFile("gumroad-lote-${state.batch.niche}", md)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("download_batch_button"),
                                        colors = ButtonDefaults.buttonColors(containerColor = CardSurfaceVariant),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, GumroadPink.copy(alpha = 0.5f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp)
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, tint = GumroadPink, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            "Baixar Lote (.md)",
                                            color = TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            val html = ExportUtils.buildBatchHtml(state.batch, currencyFormatter)
                                            downloadHtmlFile("index.html", html)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("download_batch_html_button"),
                                        colors = ButtonDefaults.buttonColors(containerColor = CardSurfaceVariant),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, GumroadPink),
                                        contentPadding = PaddingValues(horizontal = 10.dp)
                                    ) {
                                        Icon(Icons.Default.Code, contentDescription = null, tint = GumroadPink, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            "Baixar index.html",
                                            color = TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        val zipBytes = ExportUtils.buildBatchZipBytes(state.batch, currencyFormatter)
                                        downloadZipFile("gumroad-studio-${state.batch.niche}", zipBytes)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("download_batch_zip_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = GumroadPink),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.FolderZip, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "Baixar Pacote ZIP (com index.html)",
                                        color = DarkBackground,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        items(state.batch.products.size) { index ->
                            val product = state.batch.products[index]
                            val isExpanded = expandedProductIndex == index

                            ProductCard(
                                product = product,
                                index = index + 1,
                                isExpanded = isExpanded,
                                onToggleExpand = {
                                    expandedProductIndex = if (isExpanded) null else index
                                },
                                onCopyDescription = {
                                    val copyText = buildString {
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
                                    clipboardManager.setText(AnnotatedString(copyText))
                                    Toast.makeText(
                                        context,
                                        "Descrição da página de vendas copiada para a área de transferência!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onCopyTags = {
                                    val tagsText = product.gumroadTags.joinToString(", ")
                                    clipboardManager.setText(AnnotatedString(tagsText))
                                    Toast.makeText(
                                        context,
                                        "Tags do Gumroad copiadas para a área de transferência!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onViewPdf = {
                                    activePdfProduct = product
                                },
                                onDownloadMd = {
                                    val md = ExportUtils.buildProductMarkdown(product, currencyFormatter)
                                    downloadMarkdownFile(product.title, md)
                                },
                                currencyFormatter = currencyFormatter
                            )
                        }

                        item {
                            Spacer(modifier = Modifier.height(32.dp))
                        }
                    }
                }
            }
        }
    }

    if (showHistoryDialog) {
        HistoryDialog(
            batchesState = savedBatchesState,
            onDismiss = { showHistoryDialog = false },
            onSelect = { batchRecord ->
                viewModel.loadBatch(batchRecord)
                showHistoryDialog = false
            },
            onDelete = { id ->
                viewModel.deleteBatch(id)
            }
        )
    }

    activePdfProduct?.let { product ->
        PdfPrintDialog(
            product = product,
            onDismiss = { activePdfProduct = null },
            currencyFormatter = currencyFormatter
        )
    }
}

@Composable
fun GeneratorForm(
    niches: List<String>,
    selectedNiche: String,
    onNicheSelected: (String) -> Unit,
    focusKeyword: String,
    onFocusKeywordChanged: (String) -> Unit,
    onGenerate: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, BorderColor)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(GumroadPink.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.FlashOn, contentDescription = null, tint = GumroadPink)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                "Gerador Diário de 3 Produtos",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                "Necessidades de compradores reais geradas por IA",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        "SELECIONAR NICHO",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = GumroadPink
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    niches.forEach { niche ->
                        val isSelected = niche == selectedNiche
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) CardSurfaceVariant else DarkBackground)
                                .border(1.dp, if (isSelected) GumroadPink else BorderColor, RoundedCornerShape(10.dp))
                                .clickable { onNicheSelected(niche) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                niche,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isSelected) TextPrimary else TextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            RadioButton(
                                selected = isSelected,
                                onClick = { onNicheSelected(niche) },
                                colors = RadioButtonDefaults.colors(selectedColor = GumroadPink)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        "PALAVRA-CHAVE / ÂNGULO OPCIONAL",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = GumroadPink
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = focusKeyword,
                        onValueChange = onFocusKeywordChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("focus_keyword_input"),
                        placeholder = {
                            Text(
                                "ex. CRM para Freelancer, Copywriting de IA, Modelo Financeiro SaaS",
                                color = TextSecondary,
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GumroadPink,
                            unfocusedBorderColor = BorderColor,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = GumroadPink,
                            focusedContainerColor = DarkBackground,
                            unfocusedContainerColor = DarkBackground
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = onGenerate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("generate_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = GumroadPink),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = DarkBackground)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "⚡ Gerar 3 Produtos de Hoje",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkBackground
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GeneratingView(step: Int, message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(
            color = GumroadPink,
            strokeWidth = 4.dp,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            "Gerando Produto $step/3",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        LinearProgressIndicator(
            progress = { step.toFloat() / 3.0f },
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = GumroadPink,
            trackColor = CardSurfaceVariant
        )
    }
}

@Composable
fun ProductCard(
    product: ProductItem,
    index: Int,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onCopyDescription: () -> Unit,
    onCopyTags: () -> Unit,
    onViewPdf: () -> Unit,
    onDownloadMd: () -> Unit,
    currencyFormatter: NumberFormat
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (isExpanded) GumroadPink else BorderColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PriceGreen.copy(alpha = 0.12f))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            currencyFormatter.format(product.recommendedPrice),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = PriceGreen
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            currencyFormatter.format(product.anchorPrice),
                            style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        "Repasse Líquido: ~${currencyFormatter.format(product.netPayoutDirect)} (Direto) | ~${currencyFormatter.format(product.netPayoutDiscover)} (Discover)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    color = PriceGreen,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        product.pricingTier,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = DarkBackground
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                "Produto #$index: ${product.title}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                "💡 Justificativa: ${product.pricingRationale}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onCopyDescription,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_description_button_$index"),
                        colors = ButtonDefaults.buttonColors(containerColor = CardSurfaceVariant),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = GumroadPink, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copiar Descrição", fontSize = 12.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Button(
                        onClick = onCopyTags,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_tags_button_$index"),
                        colors = ButtonDefaults.buttonColors(containerColor = CardSurfaceVariant),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Default.Tag, contentDescription = null, tint = GumroadPink, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copiar Tags", fontSize = 12.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDownloadMd,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("download_md_button_$index"),
                        colors = ButtonDefaults.buttonColors(containerColor = CardSurfaceVariant),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GumroadPink.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = GumroadPink, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Baixar (.md)", fontSize = 12.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Button(
                        onClick = onViewPdf,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_pdf_button_$index"),
                        colors = ButtonDefaults.buttonColors(containerColor = GumroadPink),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salvar PDF", fontSize = 12.sp, color = DarkBackground, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onToggleExpand,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("toggle_content_button_$index"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BorderColor),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
            ) {
                Text(if (isExpanded) "Ocultar Conteúdo do Infoproduto ▲" else "Ver Conteúdo do Infoproduto ▼", fontSize = 13.sp)
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    HorizontalDivider(color = BorderColor)
                    Spacer(modifier = Modifier.height(16.dp))

                    Text("📖 GUIA PRÁTICO", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = GumroadPink)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(product.practicalGuide, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)

                    Spacer(modifier = Modifier.height(16.dp))
                    Text("☑️ CHECKLISTS DE AÇÃO", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = GumroadPink)
                    Spacer(modifier = Modifier.height(6.dp))
                    product.actionChecklists.forEach { item ->
                        Row(modifier = Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            var checked by remember { mutableStateOf(false) }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { checked = it },
                                colors = CheckboxDefaults.colors(checkedColor = GumroadPink)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(item, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text("⚙️ FRAMEWORKS", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = GumroadPink)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(product.frameworks, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)

                    Spacer(modifier = Modifier.height(16.dp))
                    Text("🧩 TEMPLATES E PROMPTS", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = GumroadPink)
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkBackground),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderColor)
                    ) {
                        Text(
                            product.templatesAndPrompts,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text("🚀 PÁGINA DE VENDAS (GUMROAD)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = GumroadPink)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(product.salesTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(product.hook, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(8.dp))
                    product.bulletBenefits.forEach { benefit ->
                        Text("• $benefit", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text("🏷️ TAGS DO GUMROAD", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = GumroadPink)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(product.gumroadTags.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
    }
}
