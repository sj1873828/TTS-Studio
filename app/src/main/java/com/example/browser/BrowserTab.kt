package com.example.browser

import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val title: String = "Nueva Pestaña"
)
