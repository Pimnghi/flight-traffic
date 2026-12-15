package com.flight.traffic

import androidx.test.platform.app.InstrumentationRegistry
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.data.repository.SQLiteTransitRepository
import com.flight.traffic.domain.model.Network
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.UUID

class UpgradeTest {
    @Test
    fun retainAcrossInstall() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val stage = args.getString("upgradeStage")
        assumeTrue(stage == "seed" || stage == "verify")
        val file = "upgrade-${UUID.fromString(args.getString("upgradeId"))}.db"
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.getDatabasePath(file).exists() == (stage == "verify"))
        DatabaseHelper(context, file).use { helper ->
            if (stage == "seed") {
                val db = helper.writableDatabase
                db.execSQL("INSERT INTO bus_stops(city,source,stop_id,name,updated_at) VALUES('A','test','1','站点',1)")
                db.execSQL("INSERT INTO favorite_stops VALUES('A','test','1',1)")
                db.execSQL("INSERT INTO search_history(city,kind,keyword,searched_at) VALUES('A','STOP','测试',1)")
            }
            val repo = SQLiteTransitRepository(helper)
            assertEquals("站点", repo.favoriteStops(Network("A", "test")).single().name)
            assertEquals("测试", repo.history("A").single().keyword)
        }
        if (stage == "verify") check(context.deleteDatabase(file))
    }
}
