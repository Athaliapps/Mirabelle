package com.mirabelle.server.routes

import com.mirabelle.server.db.dao.ShoppingDao
import com.mirabelle.shared.dto.MergeRequestDto
import com.mirabelle.shared.dto.ShoppingStateDto
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Routing.shoppingRoutes(shoppingDao: ShoppingDao) {
    route("/api/shopping") {
        post("/merge") {
            val request = call.receive<MergeRequestDto>()
            call.respond(
                shoppingDao.mergeSelections(request.recipes, request.cocktails, request.wines)
            )
        }

        get("/state") { call.respond(shoppingDao.getState()) }

        put("/state") {
            val state = call.receive<ShoppingStateDto>()
            call.respond(shoppingDao.saveState(state))
        }
    }
}
