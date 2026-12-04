package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.squareup.moshi.JsonClass

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class FaqItem(
    val question: String = "",
    val answer: String = ""
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class ProductItem(
    val title: String = "",
    val recommendedPrice: Double = 15.0,
    val anchorPrice: Double = 29.0,
    val pricingTier: String = "",
    val netPayoutDirect: Double = 0.0,
    val netPayoutDiscover: Double = 0.0,
    val pricingRationale: String = "",
    val practicalGuide: String = "",
    val actionChecklists: List<String> = emptyList(),
    val frameworks: String = "",
    val templatesAndPrompts: String = "",
    val salesTitle: String = "",
    val hook: String = "",
    val bulletBenefits: List<String> = emptyList(),
    val whatsIncluded: List<String> = emptyList(),
    val shortFaq: List<FaqItem> = emptyList(),
    val gumroadTags: List<String> = emptyList()
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class DailyBatchDto(
    val niche: String = "",
    val focusKeyword: String = "",
    val date: String = "",
    val products: List<ProductItem> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class BatchRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val niche: String = "",
    val focusKeyword: String = "",
    val products: List<ProductItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
