package com.mirabelle.shared.repository

class RecipeInUseException(val dinnerNames: List<String>) :
    RuntimeException("Recipe is used in ${dinnerNames.size} dinner(s)")

class WineInUseException(val dinnerNames: List<String>) :
    RuntimeException("Wine is used in ${dinnerNames.size} dinner(s)")

class DrinkInUseException(val dinnerNames: List<String>) :
    RuntimeException("Drink is used in ${dinnerNames.size} dinner(s)")
