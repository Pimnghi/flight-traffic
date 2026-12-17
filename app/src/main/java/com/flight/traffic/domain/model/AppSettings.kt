package com.flight.traffic.domain.model

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class City(val code: String, val label: String) {
    ZHUHAI("440400", "珠海市"),
}

data class AppSettings(
    val city: City = City.ZHUHAI,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val showRecent: Boolean = true,
    val showMapStops: Boolean = true,
    val dynamicColor: Boolean = true,
    val presetColor: Int = DEFAULT_PRESET,
    val transferConsent: Boolean = false,
    val floatingNavigation: Boolean = false,
) {
    companion object {
        val DEFAULT_PRESET = 0xFF1976D2.toInt()
    }
}
