package com.flight.traffic

import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import com.flight.traffic.data.remote.amap.*
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.*
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test

class ZhuhaiCoverageTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext
    private val city = City.ZHUHAI
    private var calls = 0
    private val failures = mutableListOf<String>()

    private fun report(message: String) {
        instrumentation.sendStatus(2, Bundle().apply { putString("coverage", message) })
    }

    private suspend fun <T> request(label: String, action: suspend () -> T): T? {
        check(++calls <= 20)
        return try {
            action()
        } catch (e: LineFailure) {
            report("$label ${e.issue} ${e.code}")
            if (e.issue == LineIssue.AUTH || e.issue == LineIssue.LIMIT) throw e
            failures += label
            null
        }
    }

    @Test
    fun stationAddresses() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("addressProbe") == "yes")
        check(BuildConfig.HAS_MAP_KEY)
        val source = StationAddresses(app)
        val match = AmapLineSearch(app, forTransfer = true).stations(city, "香", 1)
            .stations.first { it.stop.latitude != null && "香" in it.stop.name }.stop
        val point = GeoPoint(checkNotNull(match.latitude), checkNotNull(match.longitude))
        val nearby = AmapNearby(app).searchAround(match.key.network, NearbyStatus.Ready(emptyList(), point)) { true }
            as NearbyStatus.Ready
        for (stop in listOf(match, nearby.stops.last().stop)) {
            val address = source.lookup(GeoPoint(checkNotNull(stop.latitude), checkNotNull(stop.longitude)))
            check(!address.isNullOrBlank())
            report("${stop.name} $address")
        }
    }

    @Test
    fun sample() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("zhuhaiProbe") == "yes")
        check(BuildConfig.HAS_MAP_KEY)
        val source = AmapLineSearch(app)
        for (word in listOf("1路", "K1路", "B1路", "Z11路", "环线", "L1路")) {
            val rows = request(word) { source.search(city, word, 1) }?.routes ?: continue
            val match = rows.firstOrNull { it.name.matchesLineQuery(word) }
                ?: rows.firstOrNull { word == "环线" && it.origin != null && it.origin == it.destination }
            val reverse = match?.reverseIn(rows)
            if (word == "1路" && reverse == null) failures += "1路双向"
            if (word in listOf("K1路", "B1路", "Z11路") && match == null) failures += word
            report("$word results=${rows.size} match=${match?.name} reverse=${reverse != null}")
            if (match == null) continue
            val targets = listOfNotNull(match, reverse.takeIf { word == "1路" })
            for (route in targets) {
                val data = request(route.name) { source.detail(route) } ?: continue
                val stops = data.detail.stops
                val line = data.detail.route
                check(line.key == route.key && stops.size >= 2)
                report("${line.name} stops=${stops.size} path=${data.path.size} " +
                    "sameEnd=${stops.first().name == stops.last().name} " +
                    "first=${line.firstBus} last=${line.lastBus} fare=${line.fare}")
            }
        }
        val points = mutableMapOf<String, BusStop>()
        for (word in listOf("香洲", "青茂口岸总站", "珠海渔女", "横琴口岸")) {
            val rows = request(word) { source.stations(city, word, 1) }?.stations ?: continue
            val exact = rows.filter { it.stop.name.removeSuffix("(公交站)").removeSuffix("（公交站）") == word }
            val usable = exact.filter { it.stop.latitude != null }
            report("$word results=${rows.size} exact=${exact.size} located=${usable.size} lines=${usable.map { it.routes.size }}")
            usable.firstOrNull()?.let { points[word] = it.stop }
        }
        points["香洲"]?.let { stop ->
            val center = GeoPoint(checkNotNull(stop.latitude), checkNotNull(stop.longitude))
            val result = request("nearby") {
                AmapNearby(app).searchAround(stop.key.network, NearbyStatus.Ready(emptyList(), center)) { true }
            } as? NearbyStatus.Ready
            result?.let {
                val meters = it.stops.map { row -> row.meters }
                check(meters == meters.sorted() && meters.all { distance -> distance in 0..RADIUS })
                report("nearby count=${meters.size} range=${meters.firstOrNull()}..${meters.lastOrNull()}")
                if (meters.isEmpty()) failures += "nearby"
            }
        }
        for ((from, to) in listOf("香洲" to "青茂口岸总站", "珠海渔女" to "横琴口岸")) {
            val start = points[from]
            val end = points[to]
            if (start == null || end == null) {
                failures += "$from-$to missing endpoint"
                continue
            }
            val plans = request(from) { AmapTransitPlanner(app).plan(start, end) } ?: continue
            report("$from-$to plans=${plans.size} mapped=${plans.count { it.segments.isNotEmpty() }} " +
                "transfers=${plans.map { it.transfers }}")
            if (plans.isEmpty()) failures += "$from-$to"
        }
        report("calls=$calls failures=$failures")
        check(failures.isEmpty()) { failures.toString() }
    }
}
