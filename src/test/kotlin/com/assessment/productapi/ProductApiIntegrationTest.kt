package com.assessment.productapi

import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import java.util.UUID

class ProductApiIntegrationTest {
    @Test
    fun `concurrent duplicate discount requests persist exactly once`() = testApplication {
        environment {
            config = testConfig()
        }
        application {
            module()
        }

        val client = createClient {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }
        val discountId = "launch-sale-${UUID.randomUUID()}"

        val responses = coroutineScope {
            List(20) {
                async(Dispatchers.IO) {
                    client.put("/products/p-100/discount") {
                        contentType(ContentType.Application.Json)
                        setBody(DiscountRequest(discountId, 10.0))
                    }
                }
            }.awaitAll()
        }

        assertEquals(1, responses.count { it.status == HttpStatusCode.Created })
        assertEquals(19, responses.count { it.status == HttpStatusCode.OK })

        val productsAfter = client.get("/products?country=Sweden").body<List<ProductResponsePayload>>()
        val product = productsAfter.firstOrNull { it.id == "p-100" }
        assertNotNull(product)
        val discountCount = product!!.discounts.count { it.discountId == discountId }
        assertEquals(1, discountCount)

        val vatRate = when (product.country.lowercase()) {
            "sweden" -> 0.25
            "germany" -> 0.19
            "france" -> 0.20
            else -> 0.0
        }
        val discountTotal = product.discounts.sumOf { it.percent } / 100.0
        val expectedFinal = product.basePrice * (1 - discountTotal) * (1 + vatRate)
        assertEquals(expectedFinal, product.finalPrice, 0.01)
    }

    companion object {
        private fun testConfig(): MapApplicationConfig {
            val jdbcUrl = System.getenv("TEST_JDBC_URL") ?: "jdbc:postgresql://localhost:5432/products"
            val user = System.getenv("TEST_DB_USER") ?: "postgres"
            val password = System.getenv("TEST_DB_PASSWORD") ?: "postgres"
            return MapApplicationConfig(
                "database.jdbcUrl" to jdbcUrl,
                "database.user" to user,
                "database.password" to password,
                "database.maximumPoolSize" to "10",
            )
        }
    }
}

@Serializable
private data class DiscountRequest(
    val discountId: String,
    val percent: Double,
)

@Serializable
private data class ProductResponsePayload(
    val id: String,
    val name: String,
    val basePrice: Double,
    val country: String,
    val discounts: List<DiscountPayload>,
    val finalPrice: Double,
)

@Serializable
private data class DiscountPayload(
    val discountId: String,
    val percent: Double,
)
