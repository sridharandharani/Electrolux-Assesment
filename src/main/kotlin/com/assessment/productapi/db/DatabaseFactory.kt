package com.assessment.productapi.db

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.server.config.ApplicationConfig
import javax.sql.DataSource

class DatabaseFactory(config: ApplicationConfig) {
    val dataSource: DataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = config.property("database.jdbcUrl").getString()
            username = config.property("database.user").getString()
            password = config.property("database.password").getString()
            maximumPoolSize = config.property("database.maximumPoolSize").getString().toInt()
            driverClassName = "org.postgresql.Driver"
            validate()
        },
    )
}

