package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.BatchRecord
import com.example.data.model.DailyBatchDto
import com.example.data.model.FaqItem
import com.example.data.model.ProductItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "StudioRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

class StudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "Usuário precisa estar conectado com o Google." }
        return uid
    }

    private val productSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy internal title of the product in English"),
            "recommendedPrice" to Schema.double(description = "Exact USD price between 9 and 29"),
            "anchorPrice" to Schema.double(description = "Higher strike-through price for conversion anchor"),
            "pricingTier" to Schema.string(description = "Must be one of: Impulse Toolkit $9–$12, Core System $15–$19, or Pro Bundle $24–$29"),
            "netPayoutDirect" to Schema.double(description = "Net payout after 10% + 0.50 fee"),
            "netPayoutDiscover" to Schema.double(description = "Net payout after 30% Discover fee"),
            "pricingRationale" to Schema.string(description = "1-line pricing rationale in English"),
            "practicalGuide" to Schema.string(description = "Detailed markdown practical guide in English with step-by-step execution without fluff"),
            "actionChecklists" to Schema.array(items = Schema.string(), description = "3 to 5 actionable checkboxes in English"),
            "frameworks" to Schema.string(description = "Structured decision or execution model in English markdown"),
            "templatesAndPrompts" to Schema.string(description = "Ready-to-use copy-paste templates and AI prompts in English"),
            "salesTitle" to Schema.string(description = "Catchy Gumroad announcement title in English"),
            "hook" to Schema.string(description = "Compelling sales hook in English"),
            "bulletBenefits" to Schema.array(items = Schema.string(), description = "4 to 5 bullet benefits in English"),
            "whatsIncluded" to Schema.array(items = Schema.string(), description = "3 to 4 items included in English"),
            "shortFaq" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(),
                        "answer" to Schema.string()
                    )
                ),
                description = "2 to 3 short FAQs in English"
            ),
            "gumroadTags" to Schema.array(items = Schema.string(), description = "5 to 8 Gumroad search tags in English")
        )
    )

    private val dailyBatchSchema = Schema.obj(
        properties = mapOf(
            "products" to Schema.array(
                items = productSchema,
                description = "Exactly 3 high-intent distinct infoproducts for Gumroad in English"
            )
        )
    )

    private fun studioConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = dailyBatchSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = studioConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = studioConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            return "429" in message || "503" in message || "unavailable" in message || "overloaded" in message
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateDailyProducts(
        userId: String,
        niche: String,
        focusKeyword: String,
        onProgress: (Int, String) -> Unit
    ): DailyBatchDto {
        val uid = requireUserId()
        check(uid == userId) { "Usuário autenticado mudou; operação cancelada." }

        onProgress(1, "Analisando dores de compradores no mercado global...")
        val prompt = buildString {
            append("You are an expert Gumroad infoproduct creator and top 1% digital entrepreneur. ")
            append("Generate exactly 3 distinct, high-intent digital infoproducts written 100% IN NATURAL, PERSUASIVE ENGLISH for international Gumroad buyers (US/Global market) ")
            append("in the niche: '$niche'. ")
            if (focusKeyword.isNotBlank()) {
                append("Specific focus keyword/angle: '$focusKeyword'. ")
            }
            append("Each product must be deeply practical, actionable, and structured with professional USD pricing ($9 to $29 USD), ")
            append("complete practical guides, action checklists, frameworks, copy-paste templates/prompts, and full Gumroad sales page copy with tags. ")
            append("Return valid JSON matching the provided schema.")
        }

        onProgress(2, "Criando 3 infoprodutos e faixas de preço inteligentes...")
        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        onProgress(3, "Salvando lote na nuvem e calculando repasses...")
        val products = parseProductsFromJson(jsonString).take(3)
        require(products.isNotEmpty()) { "Nenhum produto foi gerado pela IA." }

        val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))
        val dateStr = dateFormat.format(Date())
        val normalizedFocus = focusKeyword.trim().take(120).ifBlank { "Geral" }
        val normalizedNiche = niche.trim().take(120).ifBlank { "Geral" }

        val batchDto = DailyBatchDto(
            niche = normalizedNiche,
            focusKeyword = normalizedFocus,
            date = dateStr,
            products = products
        )

        saveBatchToFirestore(uid, batchDto).getOrThrow()
        return batchDto
    }

    private suspend fun saveBatchToFirestore(uid: String, batch: DailyBatchDto): Result<Unit> {
        var docPath = "users/$uid/batches"
        return try {
            val docRef = db.collection("users").document(uid).collection("batches").document()
            docPath = docRef.path

            val productMaps = batch.products.map { p ->
                mapOf(
                    "title" to p.title,
                    "recommendedPrice" to p.recommendedPrice,
                    "anchorPrice" to p.anchorPrice,
                    "pricingTier" to p.pricingTier,
                    "netPayoutDirect" to p.netPayoutDirect,
                    "netPayoutDiscover" to p.netPayoutDiscover,
                    "pricingRationale" to p.pricingRationale,
                    "practicalGuide" to p.practicalGuide,
                    "actionChecklists" to p.actionChecklists,
                    "frameworks" to p.frameworks,
                    "templatesAndPrompts" to p.templatesAndPrompts,
                    "salesTitle" to p.salesTitle,
                    "hook" to p.hook,
                    "bulletBenefits" to p.bulletBenefits,
                    "whatsIncluded" to p.whatsIncluded,
                    "shortFaq" to p.shortFaq.map { mapOf("question" to it.question, "answer" to it.answer) },
                    "gumroadTags" to p.gumroadTags
                )
            }

            val payload = mapOf(
                "userId" to uid,
                "date" to batch.date,
                "niche" to batch.niche,
                "focusKeyword" to batch.focusKeyword,
                "products" to productMaps,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeBatches(userId: String): Flow<List<BatchRecord>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/batches"
        emitAll(
            db.collection("users").document(userId).collection("batches")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BatchRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun deleteBatch(userId: String, batchId: String): Result<Unit> {
        var docPath = "users/$userId/batches/$batchId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Usuário autenticado mudou; operação cancelada." }
            require(batchId.isNotBlank()) { "ID do lote inválido." }
            val docRef = db.collection("users").document(uid).collection("batches").document(batchId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun parseProductsFromJson(jsonStr: String): List<ProductItem> {
        val root = JSONObject(jsonStr)
        val jsonArray = root.getJSONArray("products")
        val list = mutableListOf<ProductItem>()
        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            val recPrice = obj.optDouble("recommendedPrice", 19.0)
            val anchor = obj.optDouble("anchorPrice", 39.0)
            val netDir = (recPrice * 0.90) - 0.50
            val netDisc = recPrice * 0.70

            val checklistsArr = obj.optJSONArray("actionChecklists") ?: JSONArray()
            val checklists = (0 until checklistsArr.length()).map { checklistsArr.getString(it) }

            val benefitsArr = obj.optJSONArray("bulletBenefits") ?: JSONArray()
            val benefits = (0 until benefitsArr.length()).map { benefitsArr.getString(it) }

            val includedArr = obj.optJSONArray("whatsIncluded") ?: JSONArray()
            val included = (0 until includedArr.length()).map { includedArr.getString(it) }

            val faqArr = obj.optJSONArray("shortFaq") ?: JSONArray()
            val faqs = mutableListOf<FaqItem>()
            for (j in 0 until faqArr.length()) {
                val fObj = faqArr.getJSONObject(j)
                faqs.add(FaqItem(fObj.optString("question"), fObj.optString("answer")))
            }

            val tagsArr = obj.optJSONArray("gumroadTags") ?: JSONArray()
            val tags = (0 until tagsArr.length()).map { tagsArr.getString(it) }

            list.add(
                ProductItem(
                    title = obj.optString("title", "Product ${i + 1}"),
                    recommendedPrice = recPrice,
                    anchorPrice = anchor,
                    pricingTier = obj.optString("pricingTier", "Core System $15–$19"),
                    netPayoutDirect = netDir,
                    netPayoutDiscover = netDisc,
                    pricingRationale = obj.optString("pricingRationale", "High ROI execution template."),
                    practicalGuide = obj.optString("practicalGuide", "Step by step guide here..."),
                    actionChecklists = checklists,
                    frameworks = obj.optString("frameworks", "Framework details..."),
                    templatesAndPrompts = obj.optString("templatesAndPrompts", "Prompts here..."),
                    salesTitle = obj.optString("salesTitle", obj.optString("title")),
                    hook = obj.optString("hook", "Stop struggling with..."),
                    bulletBenefits = benefits,
                    whatsIncluded = included,
                    shortFaq = faqs,
                    gumroadTags = tags
                )
            )
        }
        return list
    }
}
