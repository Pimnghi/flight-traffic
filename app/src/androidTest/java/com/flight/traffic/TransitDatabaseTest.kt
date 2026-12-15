package com.flight.traffic

import android.database.sqlite.SQLiteConstraintException
import androidx.test.platform.app.InstrumentationRegistry
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.data.repository.SQLiteTransitRepository
import com.flight.traffic.data.repository.TransitSearch
import com.flight.traffic.domain.repository.*
import com.flight.traffic.domain.model.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class TransitDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = "test-${UUID.randomUUID()}.db"
    private val helper = DatabaseHelper(context, file)
    private val repo = SQLiteTransitRepository(helper)
    private val network = Network("test", "fixture")
    private val route = BusRoute(RouteKey(network, "r", "out"), "测试线", 10, "123")
    private val a = BusStop(StopKey(network, "a"), "测试站", 10, 22.0, 113.0)
    private val b = BusStop(StopKey(network, "b"), "测试站", 10)
    private val loop = RouteDetail(route, listOf(a, b, a))

    @After
    fun cleanup() {
        helper.close()
        context.deleteDatabase(file)
    }

    @Test
    fun offlineChoiceAndFailedSearchStayInsideRealCityCache() = runBlocking {
        var calls = 0
        val failing = object : LineSearch {
            private fun failRequest(): Nothing {
                calls++
                throw LineFailure(LineIssue.NETWORK, 1806)
            }
            override suspend fun search(city: City, keyword: String, page: Int) = failRequest()
            override suspend fun stations(city: City, keyword: String, page: Int) = failRequest()
            override suspend fun detail(route: BusRoute) = failRequest()
        }
        val search = TransitSearch(failing, repo, City.ZHUHAI)
        val stop = a.copy(key = StopKey(search.network, "a"))
        val line = route.copy(key = RouteKey(search.network, "r", "out"))
        repo.saveRoute(RouteDetail(line, listOf(stop)))
        repo.saveStop(stop.copy(key = StopKey(search.network.copy(source = "demo"), "a")))
        val local = search.load(SearchKind.STOP, "测试", 1, true)
        assertEquals(0, calls)
        assertEquals(StationPage(listOf(StationInfo(stop, listOf(line))), false), local.result)
        val fallback = search.load(SearchKind.ROUTE, "123", 1, false)
        assertEquals(LineIssue.NETWORK, fallback.failure?.issue)
        assertTrue(fallback.local)
        assertEquals(LinePage(listOf(line), false), fallback.result)
        assertNull(search.load(SearchKind.ROUTE, "123", 2, false).result)
        assertEquals(2, calls)
    }

    @Test
    fun sameNameStationFavoriteKeepsCoordinatesAfterPartialRefresh() = runBlocking {
        repo.saveStop(a)
        repo.saveStop(b)
        repo.setFavorite(a.key, true)
        repo.saveStop(a.copy(updatedAt = 12, latitude = null, longitude = null))
        assertEquals(listOf(a.copy(updatedAt = 12)), repo.favoriteStops(network))
        assertEquals(b, repo.stop(b.key))
        repo.setFavorite(a.key, false)
        assertTrue(repo.favoriteStops(network).isEmpty())
    }

    @Test
    fun loopAndDirectionQueries() = runBlocking {
        repo.saveRoute(loop)
        val other = route.copy(key = route.key.copy(direction = "back"))
        repo.saveRoute(RouteDetail(other, listOf(a)))
        assertEquals(loop, repo.route(route.key))
        assertEquals(listOf(other, route), repo.routesAt(a.key))
        assertEquals(listOf(other, route), repo.directions(route.key))
        assertTrue(repo.directions(route.key.copy(network = network.copy(source = "other"))).isEmpty())
        assertTrue(repo.directions(route.key.copy(network = network.copy(city = "other"))).isEmpty())
        assertEquals(2, repo.searchRoutes(network, "123").size)
        assertEquals(2, repo.searchRoutes(network, "测试").size)
        assertEquals(listOf(a, b), repo.searchStops(network, "测试"))
        assertTrue(repo.searchStops(network, "%").isEmpty())
        assertNull(repo.route(route.key.copy(network = network.copy(city = "other"))))
        assertNull(repo.stop(a.key.copy(network = network.copy(source = "other"))))
    }

    @Test
    fun refreshPreservesFavoritesAcrossReopen() = runBlocking {
        repo.saveRoute(loop)
        repeat(2) {
            repo.setFavorite(a.key, true)
            repo.setFavorite(route.key, true)
        }
        val fresh = route.copy(updatedAt = 20, fare = "测试票价")
        repo.saveRoute(RouteDetail(fresh, listOf(b)))
        repo.saveRoute(loop)
        repo.saveStop(a.copy(name = "过期", updatedAt = 1))
        helper.close()
        assertEquals(listOf(fresh), repo.favoriteRoutes(network))
        assertEquals(listOf(a), repo.favoriteStops(network))
        assertEquals(listOf(b), repo.route(route.key)?.stops)
        repo.setFavorite(a.key, false)
        repo.setFavorite(route.key, false)
        assertTrue(repo.favoriteRoutes(network).isEmpty())
        assertTrue(repo.favoriteStops(network).isEmpty())
    }

    @Test
    fun invalidForeignKeyAndFailedRefreshRollBack() = runBlocking {
        val failure = runCatching { repo.setFavorite(a.key, true) }.exceptionOrNull()
        assertTrue(failure is SQLiteConstraintException)
        repo.saveRoute(loop)
        helper.writableDatabase.execSQL(
            """CREATE TEMP TRIGGER fail_insert BEFORE INSERT ON route_stops
               WHEN NEW.position = 1 BEGIN SELECT RAISE(ABORT, 'test'); END""",
        )
        val updated = RouteDetail(route.copy(updatedAt = 11), listOf(b, a))
        assertTrue(runCatching { repo.saveRoute(updated) }.isFailure)
        assertEquals(loop, repo.route(route.key))
        helper.readableDatabase.rawQuery("PRAGMA foreign_key_check", null).use {
            assertEquals(0, it.count)
        }
    }

    @Test
    fun historyIsScopedAndDeduplicated() = runBlocking {
        repo.recordSearch("A", SearchKind.ROUTE, " 测试 ")
        repo.recordSearch("A", SearchKind.STOP, "测试")
        repo.recordSearch("A", SearchKind.ROUTE, "测试")
        repo.recordSearch("B", SearchKind.ROUTE, "测试")
        val entries = repo.history("A")
        assertEquals(listOf(SearchKind.ROUTE, SearchKind.STOP), entries.map { it.kind })
        repo.deleteHistory("A", entries.first().id)
        assertEquals(entries.drop(1), repo.history("A"))
        repo.clearHistory("A")
        assertTrue(repo.history("A").isEmpty())
        assertEquals(1, repo.history("B").size)
    }
}
