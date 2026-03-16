package com.assessment.productapi.controller

import com.assessment.productapi.model.ApplyDiscountRequest
import com.assessment.productapi.service.ProductService
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Route.productRoutes(productService: ProductService) {
    route("/products") {
        get {
            val products = productService.getProductsByCountry(call.request.queryParameters["country"])
            call.respond(products)
        }

        put("/{id}/discount") {
            val request = call.receive<ApplyDiscountRequest>()
            val serviceResult = productService.applyDiscount(call.parameters["id"], request)
            call.respond(serviceResult.status, serviceResult.response)
        }
    }
}
