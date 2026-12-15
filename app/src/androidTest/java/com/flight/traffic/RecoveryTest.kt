package com.flight.traffic

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.data.repository.SQLiteTransitRepository
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.data.repository.TransitSearch
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.*
import com.flight.traffic.feature.nearby.NearbyViewModel
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class RecoveryTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun activityRecreationKeepsUnsubmittedStationInput() {
        compose.onNodeWithText("查站点").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("测试站点")
        compose.waitForIdle()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(5000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("查站点").assertIsSelected()
        compose.onNode(hasSetTextAction()).assertTextContains("测试站点")
    }

    @Test
    fun permissionLossCancelsPendingFixAndAllowsRetry() {
        DatabaseHelper(compose.activity, null).use { db ->
            val repo = SQLiteTransitRepository(db)
            val catalog = SearchCatalog(repo, Network("440400", "fixture"), false)
            var calls = 0
            var cancelled = false
            val model = NearbyViewModel(catalog, repo) {
                when (++calls) {
                    1 -> try { awaitCancellation() } finally { cancelled = true }
                    2 -> throw SecurityException()
                    else -> NearbyStatus.LocationDisabled
                }
            }
            compose.runOnIdle {
                model.refresh()
                model.refresh()
                assertEquals(1, calls)
                model.denied()
            }
            compose.runOnIdle {
                assertTrue(cancelled)
                assertEquals(NearbyStatus.PermissionRequired, model.state.value)
                model.refresh()
                assertEquals(NearbyStatus.PermissionRequired, model.state.value)
                model.refresh()
                assertEquals(NearbyStatus.LocationDisabled, model.state.value)
            }
        }
    }

    @Test
    fun networkFailureFallsBackToCacheOnlyOnFirstPage() = runBlocking {
        val source = object : LineSearch {
            override suspend fun search(city: City, keyword: String, page: Int): LinePage =
                throw LineFailure(LineIssue.NETWORK)
            override suspend fun stations(city: City, keyword: String, page: Int) = error("未使用")
            override suspend fun detail(route: BusRoute) = error("未使用")
        }
        DatabaseHelper(compose.activity, null).use { db ->
            val repo = SQLiteTransitRepository(db)
            val search = TransitSearch(source, repo, City.ZHUHAI)
            val key = RouteKey(search.network, "fixture", "out")
            val route = BusRoute(key, "测试线路", 100)
            repo.saveRoute(RouteDetail(route, emptyList()))
            val first = search.load(SearchKind.ROUTE, "测试", 1, false)
            assertTrue(first.local)
            assertEquals(LineIssue.NETWORK, first.failure?.issue)
            assertEquals(listOf(route), (first.result as LinePage).routes)
            val next = search.load(SearchKind.ROUTE, "测试", 2, false)
            assertNull(next.result)
            assertEquals(LineIssue.NETWORK, next.failure?.issue)
        }
    }
}
