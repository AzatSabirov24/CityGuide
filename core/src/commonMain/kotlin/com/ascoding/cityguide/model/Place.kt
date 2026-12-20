package com.ascoding.cityguide.model

import kotlinx.serialization.Serializable

@Serializable
data class Place(
    val id: String,
    val name: String,
    val category: Category,
    val lat: Double,
    val lon: Double,
    val address: String? = null,
)
