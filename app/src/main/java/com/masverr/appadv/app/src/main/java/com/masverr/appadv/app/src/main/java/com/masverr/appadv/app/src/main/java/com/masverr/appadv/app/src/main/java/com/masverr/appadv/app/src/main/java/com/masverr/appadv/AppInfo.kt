package com.masverr.appadv

data class AppInfo(
    val name: String,
    val packageName: String,
    var selected: Boolean = false,
    var order: Int = -1
)

data class AppSet(
    val name: String,
    val packages: List<String>,
    val intervalSeconds: Int
)
