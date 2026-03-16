package com.assessment.productapi.model

import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.serialization.Serializable

@Serializable
data class DiscountDto(
    val discountId: String,
    val percent: Double,
)

data class Discount(
    val discountId: String,
    val percent: Double,
)

data class Product(
    val id: String,
    val name: String,
    val basePrice: Double,
    val country: String,
    val discounts: List<Discount>,
)

@Serializable
data class ProductResponse(
    val id: String,
    val name: String,
    val basePrice: Double,
    val country: String,
    val discounts: List<DiscountDto>,
    val finalPrice: Double,
)

@Serializable
data class ApplyDiscountResponse(
    val discountApplied: Boolean,
    val product: ProductResponse,
)

@Serializable
data class ApplyDiscountRequest(
    val discountId: String,
    val percent: Double,
) {
    fun validate() {
        require(discountId.isNotBlank()) { "discountId must not be blank" }
        require(percent > 0.0 && percent < 100.0) { "percent must be greater than 0 and less than 100" }
    }
}

@Serializable
data class ErrorResponse(val message: String)

enum class CountryVat(val displayName: String, val vatRate: Double) {
    SWEDEN("Sweden", 0.25),
    GERMANY("Germany", 0.19),
    FRANCE("France", 0.20),
    ;

    companion object {
        fun from(value: String): CountryVat? = entries.firstOrNull { it.displayName.equals(value.trim(), ignoreCase = true) }
    }
}

fun Product.toResponse(): ProductResponse {
    val totalDiscountFraction = discounts.sumOf { it.percent } / 100.0
    val vatRate = CountryVat.from(country)?.vatRate
        ?: error("Unsupported country '$country' stored in database")
    val finalPrice = BigDecimal.valueOf(basePrice)
        .multiply(BigDecimal.valueOf(1 - totalDiscountFraction))
        .multiply(BigDecimal.valueOf(1 + vatRate))
        .setScale(2, RoundingMode.HALF_UP)
        .toDouble()

    return ProductResponse(
        id = id,
        name = name,
        basePrice = basePrice,
        country = country,
        discounts = discounts.map { DiscountDto(it.discountId, it.percent) },
        finalPrice = finalPrice,
    )
}
