package com.mirabelle.server.db.tables

import org.jetbrains.exposed.v1.core.Table

object ImagesTable : Table("images") {
    val id = varchar("id", 36)
    val relativePath = varchar("relative_path", 255)

    override val primaryKey = PrimaryKey(id)
}

object StepImagesTable : Table("step_images") {
    val stepId = varchar("step_id", 36).references(StepsTable.id)
    val imageId = varchar("image_id", 36).references(ImagesTable.id)
    val sortOrder = integer("sort_order")

    override val primaryKey = PrimaryKey(stepId, imageId, sortOrder)
}
