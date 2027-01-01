package com.flight.traffic

import android.database.sqlite.SQLiteConstraintException
import androidx.test.platform.app.InstrumentationRegistry
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.data.local.sqlite.StationAddressStore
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

    @Test
    fun savedAddressesArePresentBeforeRowsAreDisplayed() = runBlocking {
        val source = Network("440400", "amap")
        val stop = a.copy(key = StopKey(source, "one"))
        repo.saveStop(stop)
        repo.setFavorite(stop.key, true)
        val store = StationAddressStore(helper)
        store.resolve(GeoPoint(22.0, 113.0)) { "测试路" }
        assertEquals("测试路", repo.favoriteStops(source).single().address)
        val rows = store.withAddresses(listOf(stop.copy(latitude = 22.1), stop, b))
        assertEquals(listOf(null, "测试路", null), rows.map { it.address })
    }

    @Test
    fun stationAddressesSurviveUpgradeCleanupAndReopen() = runBlocking {
        context.openOrCreateDatabase(file, 0, null).use { db ->
            helper.onUpgrade(db, 0, 4)
            db.version = 4
            db.execSQL("INSERT INTO search_history(city,kind,keyword,searched_at) VALUES('A','STOP','测试',1)")
        }
        val point = GeoPoint(22.123456, 113.456789)
        val store = StationAddressStore(helper)
        assertEquals("测试", repo.history("A").single().keyword)
        assertNull(store.resolve(point) { null })
        assertNull(store.resolve(point) { " " })
        assertEquals("测试路", store.resolve(point) { "测试路" })
        repo.clearCache(network, Cleanup.EXPIRED)
        repo.clearCache(network, Cleanup.ALL_UNUSED)
        helper.close()
        DatabaseHelper(context, file).use { reopened ->
            val addresses = StationAddressStore(reopened)
            assertEquals("测试路", addresses.resolve(point) { error("重复查询") })
            val moved = point.copy(latitude = 22.123457)
            assertEquals("新路", addresses.resolve(moved) { "新路" })
            assertEquals("测试路", addresses.read(point))
        }
    }

    @Test
    fun clockCorrectionAllowsRefreshButOlderUpdatesStayIgnored() = runBlocking {
        val now = System.currentTimeMillis()
        repo.saveStop(a.copy(updatedAt = now + CachePolicy.MAX_AGE_MS))
        val fixed = a.copy(name = "校正", updatedAt = now)
        repo.saveStop(fixed)
        repo.saveStop(a)
        assertEquals(fixed, repo.stop(a.key))
    }

    @Test
    fun recentHistoryUsesSameOrderWithoutTruncatingStorage() = runBlocking {
        repeat(50) { repo.recordSearch("A", SearchKind.STOP, "测试站$it") }
        repo.recordSearch("B", SearchKind.ROUTE, "其他城市")
        val recent = repo.history("A", 3)
        val all = repo.history("A")
        assertEquals(50, all.size)
        assertEquals(all.take(3), recent)
        repo.deleteHistory("A", recent.first().id)
        assertEquals(all.drop(1).take(3), repo.history("A", 3))
    }

    @Test
    fun fullWidthRouteQueryMatchesLocalCode() = runBlocking {
        val saved = route.copy(name = "K1路（测试）", number = "K1")
        repo.saveRoute(loop.copy(route = saved))
        assertEquals(listOf(saved), repo.searchRoutes(network, "ｋ １ 路"))
        assertTrue(repo.searchRoutes(network, "Ｋ１１").isEmpty())
    }

    @Test
    fun renamedAmapRoutePreservesFavoriteButReverseRemainsSeparate() = runBlocking {
        val scope = Network("440400", "amap")
        val original = route.copy(key = RouteKey(scope, "id", "甲 → 乙"), origin = "甲", destination = "乙")
        val stops = (1..5).map { BusStop(StopKey(scope, it.toString()), "测试站$it", 10) }
        repo.saveRoute(RouteDetail(original, stops))
        repo.setFavorite(original.key, true)
        val changed = original.copy(
            key = original.key.copy(direction = "甲 → 丙"), destination = "丙", name = "更名线路", updatedAt = 20,
        )
        val extended = stops.dropLast(1) + BusStop(StopKey(scope, "6"), "丙", 20)
        val stable = repo.saveRoute(RouteDetail(changed, extended))
        assertEquals(original.key, stable)
        repo.setFavorite(stable, true)
        val reverse = changed.copy(key = changed.key.copy(direction = "丙 → 甲"), origin = "丙", destination = "甲")
        assertEquals(reverse.key, repo.saveRoute(RouteDetail(reverse, extended.reversed())))
        helper.close()
        assertEquals(changed.copy(key = stable), repo.favoriteRoutes(scope).single())
        assertEquals(extended, repo.route(stable)?.stops)
        assertEquals(2, repo.directions(stable).size)
        repo.setFavorite(stable, false)
        assertTrue(repo.favoriteRoutes(scope).isEmpty())
    }

    @Test
    fun reverseFavoritePersistsBeforeReverseIsCached() = runBlocking {
        val scope = Network("440400", "amap")
        val out = route.copy(key = RouteKey(scope, "out", "甲 → 乙"), origin = "甲", destination = "乙")
        val back = RouteKey(scope, "back", "乙 → 甲")
        repo.saveRoute(RouteDetail(out, emptyList()))
        repo.setFavorite(out.key, true, back)
        helper.close()
        assertNull(repo.route(back))
        assertEquals(mapOf(out.key to back), repo.favorites(scope).reverseKeys)
        repo.setFavorite(back, false)
        assertTrue(repo.favoriteRoutes(scope).isEmpty())
    }

    @Test
    fun versionTwoDuplicateDirectionsShareOneFavorite() = runBlocking {
        context.openOrCreateDatabase(file, 0, null).use { db ->
            helper.onUpgrade(db, 0, 2)
            db.version = 2
            for ((id, start, end) in listOf(Triple("a", "甲", "乙"), Triple("b", "乙", "甲"))) {
                db.execSQL(
                    "INSERT INTO bus_routes(city,source,route_id,direction,name,origin,destination,updated_at) " +
                        "VALUES('440400','amap',?,?,'1路',?,?,1)",
                    arrayOf(id, id, start, end),
                )
                db.execSQL("INSERT INTO favorite_routes VALUES('440400','amap',?,?,1)", arrayOf(id, id))
            }
        }
        val scope = Network("440400", "amap")
        val saved = repo.favorites(scope)
        assertEquals(1, saved.routes.size)
        val reverse = saved.reverseKeys.getValue(saved.routes.single().key)
        repo.setFavorite(reverse, false)
        helper.close()
        assertTrue(repo.favoriteRoutes(scope).isEmpty())
        assertNotNull(repo.route(reverse))
    }

    @Test
    fun longHistoryUsesTimeIndexAndSurvivesReopen() = runBlocking {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.compileStatement("INSERT INTO search_history(city,kind,keyword,searched_at) VALUES('A','STOP',?,1)").use {
                for (i in 1..10000) {
                    it.bindString(1, "站$i")
                    it.executeInsert()
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        helper.close()
        val recent = repo.history("A", 51)
        assertEquals(51, recent.size)
        assertEquals("站10000", recent.first().keyword)
        assertEquals("站9950", recent.last().keyword)
        helper.readableDatabase.rawQuery(
            "EXPLAIN QUERY PLAN SELECT * FROM search_history WHERE city=? ORDER BY searched_at DESC,id DESC LIMIT ?",
            arrayOf("A", "51"),
        ).use {
            assertTrue(it.moveToFirst())
            assertTrue(it.getString(3).contains("history_by_time"))
        }
        assertEquals(10000, repo.history("A").size)
    }

    @After
    fun cleanup() {
        helper.close()
        context.deleteDatabase(file)
    }

    @Test
    fun cleanupProtectsFavoriteGraphsAndOtherScopes() = runBlocking {
        val other = network.copy(city = "other")
        val elsewhere = a.copy(key = StopKey(other, "a"))
        val remote = a.copy(key = StopKey(network.copy(source = "other"), "a"))
        repo.saveStop(elsewhere)
        repo.saveStop(remote)
        repo.saveRoute(loop)
        repo.setFavorite(route.key, true)
        val orphan = a.copy(key = StopKey(network, "c"))
        val preserved = b.copy(key = StopKey(network, "d"))
        val fresh = route.copy(key = route.key.copy(id = "fresh"), updatedAt = System.currentTimeMillis())
        repo.saveRoute(RouteDetail(fresh, listOf(orphan)))
        repo.saveRoute(RouteDetail(route.copy(key = route.key.copy(id = "old")), listOf(preserved)))
        repo.setFavorite(preserved.key, true)
        repo.recordSearch(network.city, SearchKind.STOP, "测试站")
        assertEquals(CacheStats(3, 4, 6), repo.cacheStats(network))
        assertEquals(1, repo.clearCache(network, Cleanup.EXPIRED))
        assertEquals(orphan, repo.stop(orphan.key))
        assertEquals(2, repo.clearCache(network, Cleanup.ALL_UNUSED))
        assertNull(repo.stop(orphan.key))
        assertEquals(loop, repo.route(route.key))
        assertEquals(listOf(route), repo.favoriteRoutes(network))
        assertEquals(listOf(preserved), repo.favoriteStops(network))
        assertEquals(elsewhere, repo.stop(elsewhere.key))
        assertEquals(remote, repo.stop(remote.key))
        assertEquals("测试站", repo.history(network.city).single().keyword)
        assertEquals(0, repo.clearCache(network, Cleanup.ALL_UNUSED))
    }

    @Test
    fun failedCleanupRestoresRouteAndSequence() = runBlocking {
        repo.saveRoute(loop)
        helper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_cleanup BEFORE DELETE ON bus_stops BEGIN SELECT RAISE(ABORT,'test'); END",
        )
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { repo.clearCache(network, Cleanup.ALL_UNUSED) }
        }
        assertEquals(loop, repo.route(route.key))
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
        assertEquals(Favorites(listOf(fresh), listOf(a)), repo.favorites(network))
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
