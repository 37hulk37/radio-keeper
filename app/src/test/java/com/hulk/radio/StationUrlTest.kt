package com.hulk.radio

import com.hulk.radio.station.isStationUrl
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StationUrlTest {
    @Test
    fun acceptsPublicAndPersonalStations() {
        val valid = listOf(
            "https://music.apple.com/tr/station/apple-music-chill/ra.1740614260?l=tr",
            "https://music.apple.com/us/station/discovery-station/ra.example",
            "https://music.apple.com/station/ra.978194965"
        )
        valid.forEach { assertTrue(it, isStationUrl(it)) }
    }

    @Test
    fun rejectsInvalidAndUnsupportedLinks() {
        val invalid = listOf(
            "",
            "https://broken URL",
            "http://music.apple.com/us/station/apple-music-1/ra.978194965",
            "https://music.apple.com/us/album/example/123",
            "https://music.apple.com.example.org/us/station/ra.978194965",
            "https://music.apple.com@other.example/us/station/ra.978194965",
            "https://user@music.apple.com/us/station/ra.978194965",
            "https://music.apple.com:444/us/station/ra.978194965",
            "https://music.apple.com/us/station"
        )
        invalid.forEach { assertFalse(it, isStationUrl(it)) }
    }
}
