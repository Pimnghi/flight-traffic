package com.flight.traffic.domain.model

enum class MapStyle { NORMAL, SATELLITE, NIGHT, NAVI, BUS, NAVI_NIGHT }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class City(val code: String, val label: String) {
    ZHUHAI("440400", "珠海市"),
}

data class AppSettings(
    val city: City = City.ZHUHAI,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val showRecent: Boolean = true,
    val mapStyle: MapStyle = MapStyle.BUS,
    val showMapStops: Boolean = true,
    val dynamicColor: Boolean = true,
    val presetColor: Int = DEFAULT_PRESET,
    val floatingNavigation: Boolean = false,
    val pureBlack: Boolean = false,
) {
    companion object {
        val DEFAULT_PRESET = 0xFF1976D2.toInt()
    }
}
