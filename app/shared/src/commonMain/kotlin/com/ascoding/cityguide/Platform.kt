package com.ascoding.cityguide

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
