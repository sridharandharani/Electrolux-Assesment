package com.assessment.productapi

import com.assessment.productapi.controller.productRoutes
import com.assessment.productapi.db.DatabaseFactory
import com.assessment.productapi.model.ErrorResponse
import com.assessment.productapi.repository.ProductRepository
import com.assessment.productapi.service.ProductService
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json

fun main(args: Array<String>) = io.ktor.server.netty.EngineMain.main(args)

fun Application.module() {
    install(ContentNegotiation) {
        json(Json {
            prettyPrint = true
            ignoreUnknownKeys = true
        })
    }
    install(StatusPages) {
        exception<IllegalArgumentException> { call, cause ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse(cause.message ?: "Invalid request"))
        }
        exception<NoSuchElementException> { call, cause ->
            call.respond(HttpStatusCode.NotFound, ErrorResponse(cause.message ?: "Resource not found"))
        }
    }

    val databaseFactory = DatabaseFactory(environment.config)
    val repository = ProductRepository(databaseFactory.dataSource)
    repository.initialize()
    val service = ProductService(repository)

    routing {
        productRoutes(service)
    }
}
