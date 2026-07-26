package com.mirabelle.server.db.tables

import org.jetbrains.exposed.v1.core.Table

object DinnersTable : Table("dinners") {
    val id = varchar("id", 36)
    val name = varchar("name", 255)
    val servings = integer("servings")
    val notes = text("notes").nullable()

    override val primaryKey = PrimaryKey(id)
}

object DinnerCoursesTable : Table("dinner_courses") {
    val id = varchar("id", 36)
    val dinnerId = varchar("dinner_id", 36).references(DinnersTable.id)
    val recipeId = varchar("recipe_id", 36).references(RecipesTable.id)
    val wineId = varchar("wine_id", 36).references(WinesTable.id).nullable()
    val position = integer("position")

    override val primaryKey = PrimaryKey(id)
}

object DinnerCourseWinesTable : Table("dinner_course_wines") {
    val id = varchar("id", 36)
    val courseId = varchar("course_id", 36).references(DinnerCoursesTable.id)
    val wineId = varchar("wine_id", 36).references(WinesTable.id)
    val position = integer("position")

    override val primaryKey = PrimaryKey(id)
}

object DinnerCourseDrinksTable : Table("dinner_course_drinks") {
    val id = varchar("id", 36)
    val courseId = varchar("course_id", 36).references(DinnerCoursesTable.id)
    val drinkId = varchar("drink_id", 36).references(DrinksTable.id)
    val position = integer("position")

    override val primaryKey = PrimaryKey(id)
}

object DinnerFreeItemsTable : Table("dinner_free_items") {
    val id = varchar("id", 36)
    val dinnerId = varchar("dinner_id", 36).references(DinnersTable.id)
    val name = varchar("name", 255)
    val kind = varchar("kind", 24)
    val position = integer("position")

    override val primaryKey = PrimaryKey(id)
}
