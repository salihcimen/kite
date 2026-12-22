package io.github.salihcimen.kite.data

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The phone and the bridge must agree on the pairing link and the sealed frame format.
 * The vectors below were produced by packages/bridge/src/relay.js (pairingUri, seal).
 */
class RelayTest {
    private val key = "t_6FHvJI4Cx0y79T57std69DibV1Uo68pSalSvCz_Hg"
    private val uri = "kite://pair?d=eyJ2IjoxLCJuIjoiVGVzdCBQQyIsInIiOiJyb29tLWFiYyIsImsiOiJ0XzZGSHZKSTRDeDB5NzlUNTdzdGQ2OURpYlYxVW82OHBTYWxTdkN6X0hnIiwidyI6ImtpdGUtcmVsYXkua2l0ZWFwcC53b3JrZXJzLmRldiIsImwiOlsiMTkyLjE2OC4xLjUiXSwicCI6Mjg3NzAsInBpbiI6IjEyMzQ1NiJ9"
    private val frame = "/eJ5uKTdiMv1OWIRkl8kTsOg0DKEmeH/wXobpd/CL+RIoqIwwB6YPjJawyUNJxznE3AIe4Y+OsoL1tepb3wuYyjoCmY="

    @Test fun parsesThePairingLinkFromTheBridge() {
        val p = Pairing.parse(uri)!!
        assertEquals("Test PC", p.name)
        assertEquals("room-abc", p.room)
        assertEquals(key, p.key)
        assertEquals("kite-relay.kiteapp.workers.dev", p.relayHost)
        assertEquals(listOf("192.168.1.5"), p.lan)
        assertEquals(28770, p.port)
        assertEquals("123456", p.pin)
    }

    @Test fun rejectsBrokenLinks() {
        assertNull(Pairing.parse("kite://pair?d="))
        assertNull(Pairing.parse("hello"))
    }

    @Test fun opensAFrameSealedByTheBridge() {
        Relay.use(Pairing.parse(uri)!!)
        assertEquals("""{"t":"res","id":"x1","s":200,"b":"aGk="}""", Relay.open(frame))
    }

    @Test fun sealThenOpenRoundTripsWithAFreshIv() {
        Relay.use(Pairing.parse(uri)!!)
        val msg = buildJsonObject { put("t", "ping"); put("ts", 1) }
        val a = Relay.seal(msg)
        assertNotEquals(a, Relay.seal(msg))
        assertEquals(msg.toString(), Relay.open(a))
    }

    @Test(expected = Exception::class) fun refusesATamperedFrame() {
        Relay.use(Pairing.parse(uri)!!)
        val bytes = java.util.Base64.getDecoder().decode(frame).also { it[20] = (it[20].toInt() xor 1).toByte() }
        Relay.open(java.util.Base64.getEncoder().encodeToString(bytes))
    }
}
