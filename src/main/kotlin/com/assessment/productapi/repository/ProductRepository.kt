package com.assessment.productapi.repository

import com.assessment.productapi.model.ApplyDiscountRequest
import com.assessment.productapi.model.Discount
import com.assessment.productapi.model.Product
import java.sql.Connection
import javax.sql.DataSource

class ProductRepository(private val dataSource: DataSource) {
    fun initialize() {
        dataSource.connection.use { connection ->
            try {
                connection.autoCommit = false
                connection.createStatement().use { statement ->
                    statement.execute(
                        """
                        CREATE TABLE IF NOT EXISTS products (
                            id VARCHAR(64) PRIMARY KEY,
                            name VARCHAR(255) NOT NULL,
                            base_price DOUBLE PRECISION NOT NULL CHECK (base_price >= 0),
                            country VARCHAR(64) NOT NULL
                        )
                        """.trimIndent(),
                    )
                    statement.execute(
                        """
                        CREATE TABLE IF NOT EXISTS product_discounts (
                            product_id VARCHAR(64) NOT NULL REFERENCES products(id) ON DELETE CASCADE,
                            discount_id VARCHAR(128) NOT NULL,
                            percent DOUBLE PRECISION NOT NULL CHECK (percent > 0 AND percent < 100),
                            created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            PRIMARY KEY (product_id, discount_id)
                        )
                        """.trimIndent(),
                    )
                }
                seedProducts(connection)
                connection.commit()
            } catch (ex: Exception) {
                connection.rollback()
                throw ex
            }
        }
    }

    fun findProductsByCountry(country: String): List<Product> = dataSource.connection.use { connection ->
        val products = connection.prepareStatement(
            """
            SELECT id, name, base_price, country
            FROM products
            WHERE LOWER(country) = LOWER(?)
            ORDER BY id
            """.trimIndent(),
        ).use { statement ->
            statement.setString(1, country)
            statement.executeQuery().use { rs ->
                buildList {
                    while (rs.next()) {
                        add(
                            Product(
                                id = rs.getString("id"),
                                name = rs.getString("name"),
                                basePrice = rs.getDouble("base_price"),
                                country = rs.getString("country"),
                                discounts = emptyList(),
                            ),
                        )
                    }
                }
            }
        }

        attachDiscounts(connection, products)
    }

    fun applyDiscount(productId: String, request: ApplyDiscountRequest): ApplyDiscountResult = dataSource.connection.use { connection ->
        try {
            connection.autoCommit = false
            val product = fetchProduct(connection, productId) ?: throw NoSuchElementException("Product '$productId' was not found")
            val inserted = connection.prepareStatement(
                """
                INSERT INTO product_discounts (product_id, discount_id, percent)
                VALUES (?, ?, ?)
                ON CONFLICT (product_id, discount_id) DO NOTHING
                """.trimIndent(),
            ).use { statement ->
                statement.setString(1, productId)
                statement.setString(2, request.discountId)
                statement.setDouble(3, request.percent)
                statement.executeUpdate() == 1
            }
            connection.commit()

            val updatedProduct = fetchProduct(connection, product.id)?.let { attachDiscounts(connection, listOf(it)).single() }
                ?: throw IllegalStateException("Product '$productId' disappeared during update")

            if (inserted) ApplyDiscountResult.Applied(updatedProduct) else ApplyDiscountResult.AlreadyApplied(updatedProduct)
        } catch (ex: Exception) {
            connection.rollback()
            throw ex
        }
    }

    private fun fetchProduct(connection: Connection, productId: String): Product? =
        connection.prepareStatement(
            """
            SELECT id, name, base_price, country
            FROM products
            WHERE id = ?
            """.trimIndent(),
        ).use { statement ->
            statement.setString(1, productId)
            statement.executeQuery().use { rs ->
                if (!rs.next()) {
                    null
                } else {
                    Product(
                        id = rs.getString("id"),
                        name = rs.getString("name"),
                        basePrice = rs.getDouble("base_price"),
                        country = rs.getString("country"),
                        discounts = emptyList(),
                    )
                }
            }
        }

    private fun attachDiscounts(connection: Connection, products: List<Product>): List<Product> {
        if (products.isEmpty()) return products

        val discountsByProduct = mutableMapOf<String, MutableList<Discount>>()
        connection.prepareStatement(
            """
            SELECT product_id, discount_id, percent
            FROM product_discounts
            WHERE product_id = ANY (?)
            ORDER BY created_at, discount_id
            """.trimIndent(),
        ).use { statement ->
            val productIds = connection.createArrayOf("VARCHAR", products.map { it.id }.toTypedArray())
            statement.setArray(1, productIds)
            statement.executeQuery().use { rs ->
                while (rs.next()) {
                    discountsByProduct.getOrPut(rs.getString("product_id")) { mutableListOf() }
                        .add(Discount(rs.getString("discount_id"), rs.getDouble("percent")))
                }
            }
        }

        return products.map { product ->
            product.copy(discounts = discountsByProduct[product.id].orEmpty())
        }
    }

    private fun seedProducts(connection: Connection) {
        val seedProducts = listOf(
            Product("p-100", "Nordic Chair", 120.0, "Sweden", emptyList()),
            Product("p-101", "Berlin Lamp", 80.0, "Germany", emptyList()),
            Product("p-102", "Paris Desk", 150.0, "France", emptyList()),
            Product("p-103", "Stockholm Shelf", 95.0, "Sweden", emptyList()),
        )

        connection.prepareStatement(
            """
            INSERT INTO products (id, name, base_price, country)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (id) DO NOTHING
            """.trimIndent(),
        ).use { statement ->
            seedProducts.forEach { product ->
                statement.setString(1, product.id)
                statement.setString(2, product.name)
                statement.setDouble(3, product.basePrice)
                statement.setString(4, product.country)
                statement.addBatch()
            }
            statement.executeBatch()
        }
    }
}

sealed class ApplyDiscountResult {
    data class Applied(val product: Product) : ApplyDiscountResult()
    data class AlreadyApplied(val product: Product) : ApplyDiscountResult()
}
