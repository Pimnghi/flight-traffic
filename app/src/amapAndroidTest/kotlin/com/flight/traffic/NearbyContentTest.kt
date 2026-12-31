package com.flight.traffic

import androidx.compose.ui.test.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.data.repository.SQLiteTransitRepository
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.feature.nearby.DeviceNearby
import com.flight.traffic.feature.nearby.NearbyViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flight.traffic.feature.home.LineViewModel
import com.flight.traffic.domain.model.BusRoute
import com.flight.traffic.domain.model.City
import com.flight.traffic.domain.model.SearchKind
import com.flight.traffic.domain.repository.LineSearch
import com.flight.traffic.domain.repository.StationInfo
import com.flight.traffic.domain.repository.StationPage
import org.junit.Assume.assumeTrue
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.model.Network
import com.flight.traffic.domain.model.StopKey
import com.flight.traffic.domain.repository.NearbyStatus
import com.flight.traffic.domain.repository.NearbyStop
import com.flight.traffic.feature.nearby.NearbyContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import com.flight.traffic.ui.StationAddressState

class NearbyContentTest {
    @Test
    fun disabledLocationUsesCenteredActionIcon() {
        compose.setContent { NearbyContent(NearbyStatus.LocationDisabled, onBack = {}) {} }
        compose.onNodeWithText("打开系统设置").assertDoesNotExist()
        val icon = compose.onNodeWithContentDescription("打开系统设置")
            .assertHasClickAction().fetchSemanticsNode().boundsInRoot
        val text = compose.onNodeWithText("系统定位已关闭，请开启后重试")
            .fetchSemanticsNode().boundsInRoot
        val center = compose.onRoot().fetchSemanticsNode().boundsInRoot.center
        assertEquals(center.x, icon.center.x, 1f)
        assertEquals(center.x, text.center.x, 1f)
        assertEquals(center.y, (icon.top + text.bottom) / 2, 1f)
    }

    @Test
    fun scrollingBackKeepsAddressAndDoesNotRepeatEmptyLookups() {
        val calls = mutableListOf<Double>()
        val addresses = StationAddressState {
            calls += it.latitude
            if (it.latitude == 22.0) "测试路" else null
        }
        compose.setContent {
            androidx.compose.foundation.lazy.LazyColumn {
                items(40) { index ->
                    val key = StopKey(Network("440400", "fixture"), index.toString())
                    val stop = BusStop(key, "站点$index", 1L, if (index == 0) 22.0 else 22.1, 113.5)
                    com.flight.traffic.feature.nearby.NearbyRow(
                        NearbyStop(stop, 100, emptyList()), addresses = addresses,
                    ) {}
                }
            }
        }
        compose.waitUntil(5000) { compose.onAllNodesWithText("测试路").fetchSemanticsNodes().isNotEmpty() }
        val list = compose.onNode(hasScrollToIndexAction())
        repeat(2) {
            list.performScrollToIndex(39)
            compose.onNodeWithText("测试路").assertDoesNotExist()
            list.performScrollToIndex(0)
            compose.onNodeWithText("测试路").assertIsDisplayed()
        }
        compose.runOnIdle {
            assertEquals(1, calls.count { it == 22.0 })
            assertEquals(1, calls.count { it == 22.1 })
        }
    }

    @Test
    fun distanceIsCenteredBesideNameAndAddress() {
        val stop = BusStop(StopKey(Network("440400", "fixture"), "1"), "测试站", 1L, 22.2, 113.5)
        compose.setContent {
            com.flight.traffic.feature.nearby.NearbyRow(
                row = NearbyStop(stop, 1000, emptyList()),
                addresses = androidx.compose.runtime.remember { StationAddressState { "金湾区 三灶镇 安基东路" } },
            ) {}
        }
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("金湾区 三灶镇 安基东路").fetchSemanticsNodes().isNotEmpty()
        }
        val row = compose.onNodeWithText("测试站").fetchSemanticsNode().boundsInRoot
        val distance = compose.onNodeWithText("1km", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(row.center.y, distance.center.y, 1f)
    }

    @Test
    fun loadingIndicatorIsCenteredAcrossWholePage() {
        compose.setContent { NearbyContent(NearbyStatus.Loading, onBack = {}) {} }
        val page = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val progress = compose.onNode(
            SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo)
        ).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertEquals(page.center.x, progress.center.x, 1f)
        org.junit.Assert.assertEquals(page.center.y, progress.center.y, 1f)
        org.junit.Assert.assertEquals(progress.width, progress.height, 1f)
    }

    @get:Rule val compose = createComposeRule()

    @Test
    fun systemGrantImmediatelyQueriesFixture() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("isolatedPermissionTest") == "yes")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val automation = instrumentation.uiAutomation
        DatabaseHelper(instrumentation.targetContext, null).use { db ->
            val repository = SQLiteTransitRepository(db)
            val network = Network("440400", "fixture")
            var requests = 0
            val model = NearbyViewModel(SearchCatalog(repository, network, false), repository) {
                requests++
                val stop = BusStop(StopKey(network, "1"), "测试站", 1L)
                NearbyStatus.Ready(listOf(NearbyStop(stop, 120, emptyList())))
            }
            compose.setContent { DeviceNearby(model) {} }
            val buttonId = "com.android.permissioncontroller:id/permission_allow_one_time_button"
            compose.waitUntil(10000) {
                automation.rootInActiveWindow?.findAccessibilityNodeInfosByViewId(buttonId)?.isNotEmpty() == true
            }
            assertEquals(0, requests)
            automation.rootInActiveWindow.findAccessibilityNodeInfosByViewId(buttonId).first()
                .performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
            compose.waitUntil(10000) { compose.onAllNodesWithText("测试站").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("测试站").assertIsDisplayed()
            compose.runOnIdle { assertEquals(1, requests) }
        }
    }

    @Test
    fun tappingDistanceLoadsStationsWithoutAnotherPrompt() {
        val network = Network("440400", "amap")
        val stop = BusStop(StopKey(network, "fixture"), "测试站（公交站）", 1L)
        val ready = NearbyStatus.Ready(listOf(NearbyStop(stop, 120, emptyList())))
        val requests = mutableListOf<String>()
        val source = object : LineSearch {
            override suspend fun search(city: City, keyword: String, page: Int) = error("未使用")
            override suspend fun detail(route: BusRoute) = error("未使用")
            override suspend fun stations(city: City, keyword: String, page: Int): StationPage {
                requests.add(keyword)
                return StationPage(listOf(StationInfo(stop, emptyList())), false)
            }
        }
        DatabaseHelper(InstrumentationRegistry.getInstrumentation().targetContext, null).use { db ->
            val model = LineViewModel(source, SQLiteTransitRepository(db), SearchKind.STOP)
            compose.setContent {
                viewModel(key = "nearbyStation") { model }
                NearbyContent(ready, onBack = {}) {}
            }
            compose.onNodeWithText("120m").performTouchInput { click() }
            compose.onNodeWithText("同意并查询").assertDoesNotExist()
            compose.waitUntil(5000) { compose.onAllNodesWithTag("stationRow").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("stationRow").assertIsDisplayed()
            compose.runOnIdle { assertEquals(listOf("测试站"), requests) }
        }
    }

    @Test
    fun bottomButtonBoundsAndActionStates() {
        val locating = androidx.compose.runtime.mutableStateOf(false)
        var navigationHeight = 0f
        compose.setContent {
            navigationHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().value
            com.flight.traffic.feature.nearby.NearbyPage(
                locating.value, true, { locating.value = true }, {},
                mapContent = { Box(Modifier.fillMaxSize().testTag("nearbyCanvas")) },
            ) { _, _ -> }
        }
        val page = compose.onRoot().getUnclippedBoundsInRoot()
        val location = compose.onNodeWithContentDescription("重新定位").getUnclippedBoundsInRoot()
        val map = compose.onNodeWithContentDescription("附近地图").getUnclippedBoundsInRoot()
        assertEquals(16f, (location.left - page.left).value, 0.6f)
        assertEquals(16f, (page.right - map.right).value, 0.6f)
        val back = compose.onNodeWithContentDescription("返回").getUnclippedBoundsInRoot()
        val backCenter = (back.top + back.bottom) / 2 - page.top
        for (button in listOf(location, map)) {
            assertEquals(44f, (button.right - button.left).value, 0.6f)
            assertEquals(44f, (button.bottom - button.top).value, 0.6f)
            val centerFromBottom = page.bottom - (button.top + button.bottom) / 2
            assertEquals(backCenter.value + navigationHeight, centerFromBottom.value, 0.6f)
        }
        compose.onNodeWithContentDescription("附近地图").performClick()
        val header = compose.onNodeWithTag("mapSheetHeader").getUnclippedBoundsInRoot()
        val sheet = compose.onNodeWithTag("mapSheet")
        val half = sheet.getUnclippedBoundsInRoot()
        assertEquals(page.bottom, half.bottom)
        assertEquals((page.bottom - page.top).value / 2, (half.bottom - half.top).value, 0.6f)
        val canvas = compose.onNodeWithTag("nearbyCanvas")
        val initial = canvas.getUnclippedBoundsInRoot()
        compose.onNodeWithContentDescription("收起地图").performTouchInput {
            swipe(center, center.copy(y = -(page.bottom - header.bottom).toPx()))
        }
        assertEquals(header.bottom, sheet.getUnclippedBoundsInRoot().top)
        val full = canvas.getUnclippedBoundsInRoot()
        assertEquals(sheet.getUnclippedBoundsInRoot(), full)
        assertEquals((full.bottom - full.top).value, (initial.bottom - initial.top).value, 0.6f)
        compose.onNodeWithContentDescription("收起地图").performClick()
        compose.onNodeWithContentDescription("附近地图").performClick()
        assertEquals(half.top, sheet.getUnclippedBoundsInRoot().top)
        compose.onNodeWithContentDescription("收起地图").performClick()
        compose.onNodeWithContentDescription("附近地图").assertExists()
        compose.onNodeWithContentDescription("重新定位").performClick()
        compose.onNodeWithContentDescription("正在定位").assertIsNotEnabled()
        compose.runOnIdle { locating.value = false }
        compose.onNodeWithContentDescription("重新定位").assertIsEnabled()
    }

    @Test
    fun lastStopScrollsAboveMirroredBar() {
        val network = Network("440400", "fixture")
        val stops = (1..40).map {
            val stop = BusStop(StopKey(network, it.toString()), "测试站$it", 1L)
            NearbyStop(stop, it * 10, emptyList())
        }
        compose.setContent { NearbyContent(NearbyStatus.Ready(stops), onBack = {}) {} }
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(18)
        compose.onNodeWithText("测试站19").assertIsDisplayed()
        list.performScrollToIndex(stops.lastIndex)
        val last = compose.onNodeWithText("测试站40").assertIsDisplayed().getUnclippedBoundsInRoot()
        val page = compose.onRoot().getUnclippedBoundsInRoot()
        val back = compose.onNodeWithContentDescription("返回").getUnclippedBoundsInRoot()
        val barHeight = (back.top - page.top) + (back.bottom - page.top)
        check(last.bottom <= page.bottom - barHeight)
    }

    @Test
    fun resultsKeepActionsAndDistancesWithoutLocationSummary() {
        val stop = BusStop(StopKey(Network("440400", "fixture"), "1"), "测试站", 1L)
        val ready = NearbyStatus.Ready(listOf(NearbyStop(stop, 120, emptyList())), accuracy = 5, mock = true)
        var requests = 0
        compose.setContent { NearbyContent(ready, onBack = {}) { requests++ } }

        compose.onNodeWithText("测试站").assertIsDisplayed()
        compose.onNodeWithText("120m").assertIsDisplayed()
        compose.onNodeWithText("核对站台").assertDoesNotExist()
        val name = compose.onNodeWithTag("nearbyName", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val distance = compose.onNodeWithTag("nearbyMeters", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        check(distance.left > name.right)
        assertEquals(name.center.y, distance.center.y, 1f)
        compose.onNodeWithContentDescription("附近地图").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithContentDescription("重新定位").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, requests) }
        for (label in listOf("模拟位置", "精度约", "1 公里", "最多 25 条", "定位查站", "使用一次前台定位")) {
            compose.onNodeWithText(label, substring = true).assertDoesNotExist()
        }
    }
}
