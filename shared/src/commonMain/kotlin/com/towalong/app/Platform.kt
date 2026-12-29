package com.towalong.app

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
