package com.assessment.productapi.service

import com.assessment.productapi.model.ApplyDiscountRequest
import com.assessment.productapi.model.ApplyDiscountResponse
import com.assessment.productapi.model.CountryVat
import com.assessment.productapi.model.ProductResponse
import com.assessment.productapi.model.toResponse
import com.assessment.productapi.repository.ApplyDiscountResult
import com.assessment.productapi.repository.ProductRepository
import io.ktor.http.HttpStatusCode

data class DiscountApplicationResult(
    val status: HttpStatusCode,
    val response: ApplyDiscountResponse,
)

class ProductService(private val repository: ProductRepository) {
    fun getProductsByCountry(countryParam: String?): List<ProductResponse> {
        val country = countryParam ?: throw IllegalArgumentException("Query parameter 'country' is required")
        val vatCountry = CountryVat.from(country)
            ?: throw IllegalArgumentException("Unsupported country '$country'")

        return repository.findProductsByCountry(vatCountry.displayName)
            .map { it.toResponse() }
    }

    fun applyDiscount(productIdParam: String?, request: ApplyDiscountRequest): DiscountApplicationResult {
        val productId = productIdParam ?: throw IllegalArgumentException("Path parameter 'id' is required")
        request.validate()

        val result = repository.applyDiscount(productId, request)
        val product = when (result) {
            is ApplyDiscountResult.Applied -> result.product
            is ApplyDiscountResult.AlreadyApplied -> result.product
        }.toResponse()

        val discountApplied = result is ApplyDiscountResult.Applied
        val status = if (discountApplied) HttpStatusCode.Created else HttpStatusCode.OK

        return DiscountApplicationResult(
            status = status,
            response = ApplyDiscountResponse(
                discountApplied = discountApplied,
                product = product,
            ),
        )
    }
}
