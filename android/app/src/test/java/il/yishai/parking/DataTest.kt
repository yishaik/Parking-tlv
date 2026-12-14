package il.yishai.parking

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DataTest {
    @get:Rule val tmp = TemporaryFolder()

    /** The bundled zone snapshot puts both of the owner's addresses in zone 9 (same check as the TS tests). */
    @Test fun ownerAddressesAreInZone9() {
        val features = JSONObject(File("../../data/zones.json").readText()).getJSONArray("features")
        val zones = features.mapSafe { f ->
            val rings = f.getJSONObject("geometry").getJSONArray("rings")
            f.getJSONObject("attributes").getInt("ms_ezor") to (0 until rings.length()).map { r ->
                val ring = rings.getJSONArray(r)
                (0 until ring.length()).map { p -> doubleArrayOf(ring.getJSONArray(p).getDouble(0), ring.getJSONArray(p).getDouble(1)) }
            }
        }
        fun zoneAt(lat: Double, lon: Double) = zones.firstOrNull { Geo.pointInRings(lon, lat, it.second) }?.first
        assertEquals(9, zoneAt(32.0916827757229, 34.78161161459743)) // Nordau 86
        assertEquals(9, zoneAt(32.09500641606727, 34.77916908119569)) // Usishkin 54
        assertNull(zoneAt(32.09, 34.70)) // the sea
    }

    @Test fun mapSafeSkipsBadRows() {
        val a = JSONArray("""[{"id":"a","n":1},{"id":"b"},"not an object",{"id":"c","n":3}]""")
        assertEquals(listOf("a", "c"), a.mapSafe { o -> o.getInt("n"); o.getString("id") })
    }

    @Test fun unreadableFileIsKeptAsideNotWiped() {
        val f = File(tmp.root, "history.json").apply { writeText("{broken") }
        val store = JsonListFile(f)
        assertNull(store.read())
        assertTrue(File(tmp.root, "history.json.bad").readText() == "{broken")
        store.write(JSONArray().put(1))
        assertEquals(1, store.read()!!.length())
    }

    @Test fun parkingEventRoundTrip() {
        val e = ParkingEvent("id1", 32.09, 34.78, 1_700_000_000_000, "manual", 9, "נורדאו", "blue_white", "5")
        assertEquals(e, ParkingEvent.fromJson(e.toJson()))
        val noZone = e.copy(zone = null, street = null, type = null, search = null)
        assertEquals(noZone, ParkingEvent.fromJson(noZone.toJson()))
    }

    @Test fun parkingEventKeepsLotAndAddress() {
        val e = ParkingEvent("id2", 32.09, 34.78, 1_700_000_000_000, "bluetooth", 9, "נורדאו", "garage", null, address = "נורדאו 86", lot = "חניון אסותא")
        assertEquals(e, ParkingEvent.fromJson(e.toJson()))
        assertEquals("חניון אסותא · נורדאו 86", e.placeText())
        assertEquals("נורדאו", e.copy(address = null, lot = null).placeText())
    }

    /** Rows saved by 0.6.3 and earlier have no address or lot. */
    @Test fun oldHistoryRowsStillLoad() {
        val old = JSONObject("""{"id":"x","lat":32.09,"lon":34.78,"time":1,"source":"manual","zone":9,"street":"נורדאו","type":null,"search":null,"synced":true}""")
        val e = ParkingEvent.fromJson(old)
        assertNull(e.address); assertNull(e.lot); assertTrue(e.synced)
    }

    @Test fun lotNamesMatchAcrossLayers() {
        assertEquals("חניון אסותא", lotLabel("אסותא"))
        assertEquals("חניון אסותא", lotLabel("חניון אסותא"))
        assertTrue(Lots.sameName("אסותא", "חניון  אסותא"))
        val rows = listOf(
            ParkingLot("חניון אסותא", "", 32.09, 34.78, "קרוב לבית", 20.0),
            ParkingLot("אסותא", "ז'בוטינסקי 62", 32.0901, 34.7801, "אחוזות החוף", 30.0),
            ParkingLot("חניון", "", 32.0902, 34.7802, "חניון", 35.0), // unnamed OSM lot with no address: nothing to show
            ParkingLot("בזל", "בזל 31", 32.10, 34.79, "אחוזות החוף", 300.0),
        )
        val out = Lots.dedupe(rows)
        assertEquals(listOf("חניון אסותא", "בזל"), out.map { it.name })
        assertEquals("ז'בוטינסקי 62", out[0].address)
    }

    @Test fun addressPrefersTheCarsStreet() {
        val near = listOf("יוצ\"ר 5" to 12.0, "נורדאו 86" to 18.0, "נורדאו 84" to 25.0)
        org.junit.Assert.assertEquals("נורדאו 86", Address.pick(near, "נורדאו"))
        org.junit.Assert.assertEquals("יוצ\"ר 5", Address.pick(near, null))
        org.junit.Assert.assertEquals("יוצ\"ר 5", Address.pick(near, "בן יהודה"))
        org.junit.Assert.assertNull(Address.pick(emptyList(), "נורדאו"))
    }
}
