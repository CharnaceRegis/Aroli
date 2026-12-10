package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WifiNetworksTest {
    private val wpa = "[WPA2-PSK-CCMP][ESS]"

    @Test
    fun `triés par signal, sans doublon ni nom vide`() {
        val result = visibleNetworks(
            listOf(
                ScannedNetwork("Box", -70, wpa),
                ScannedNetwork("Voisin", -60, wpa),
                ScannedNetwork("Box", -40, wpa),
                ScannedNetwork("", -10, wpa),
            ),
        )
        assertEquals(listOf(WifiNetwork("Box", -40, true), WifiNetwork("Voisin", -60, true)), result)
    }

    @Test
    fun `un réseau ouvert n'est pas fusionné avec un protégé de même nom`() {
        val result = visibleNetworks(
            listOf(ScannedNetwork("Box", -40, "[ESS]"), ScannedNetwork("Box", -50, wpa)),
        )
        assertEquals(listOf(false, true), result.map { it.secured })
    }

    @Test
    fun `les types non pris en charge sont exclus`() {
        val unsupported = listOf("[WPA2-EAP-CCMP]", "[RSN-SAE-CCMP]", "[WEP]", "[RSN-OWE-CCMP]")
        assertEquals(emptyList<WifiNetwork>(), visibleNetworks(unsupported.map { ScannedNetwork("x", -50, it) }))
        // Mode mixte WPA2/WPA3 : accessible par le mot de passe WPA2.
        assertEquals(1, visibleNetworks(listOf(ScannedNetwork("x", -50, "[RSN-PSK+SAE-CCMP]"))).size)
    }
}
