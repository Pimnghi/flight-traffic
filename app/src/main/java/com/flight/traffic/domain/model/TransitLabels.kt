package com.flight.traffic.domain.model

import java.time.LocalTime
import java.time.format.DateTimeParseException

fun List<BusStop>.duplicateNames(): Set<String> =
    groupingBy { it.name }.eachCount().filterValues { it > 1 }.keys

private val directionSeparator = Regex("--+|－－+|—+|→|->")

/** Only strip the final direction group. Stop names can themselves contain parentheses. */
fun String.routeDisplayName(): String {
    val name = trimEnd()
    if (!name.endsWith(')') && !name.endsWith('）')) return this
    var depth = 0
    for (i in name.indices.reversed()) {
        when (name[i]) {
            ')', '）' -> depth++
            '(', '（' -> {
                depth--
                if (depth != 0) continue
                val suffix = name.substring(i + 1, name.lastIndex)
                val stops = suffix.split(directionSeparator, limit = 2)
                if (stops.size != 2 || stops.any { it.isBlank() }) return this
                return name.substring(0, i).trimEnd().ifEmpty { this }
            }
        }
    }
    return this
}

private val routeCode = Regex("[A-Za-z]*[0-9]+[A-Za-z]*路?")

fun String.routeKeyword(): String {
    val half = trim().map {
        when (it) {
            in '０'..'９', in 'Ａ'..'Ｚ', in 'ａ'..'ｚ' -> it - 0xFEE0
            else -> it
        }
    }.joinToString("")
    val compact = half.filterNot { it.isWhitespace() }
    return if (routeCode.matches(compact)) compact.uppercase() else half
}

private fun String?.clockValue(): LocalTime? = try {
    this?.trim()?.let { LocalTime.parse(it) }
} catch (_: DateTimeParseException) {
    null
}

val BusRoute.firstLabel get() = firstBus?.trim()?.takeIf { it.isNotEmpty() }

val BusRoute.lastLabel: String?
    get() {
        val label = lastBus?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val first = firstBus.clockValue() ?: return label
        val last = label.clockValue() ?: return label
        return if (last < first) "$label（可能次日）" else label
    }

val BusRoute.sameTerminus get() = !origin.isNullOrBlank() && origin.trim() == destination?.trim()

val BusRoute.regionHint: Boolean
    get() = listOf("澳门", "澳門", "香港", "中山市", "江门市").any { place ->
        name.contains(place) || origin?.contains(place) == true || destination?.contains(place) == true
    }

val BusRoute.fareLabel: String?
    get() = if (regionHint) "币种待核实" else fare?.trim()?.takeIf { it.isNotEmpty() }

fun RouteDetail.viaLabel(): String? {
    if (!route.sameTerminus || stops.size < 3) return null
    val middle = stops.subList(1, stops.lastIndex).map { it.name }.filter { it != route.origin }.distinct()
    if (middle.isEmpty()) return null
    return "经 " + listOf(middle.first(), middle.last()).distinct().joinToString(" → ")
}
