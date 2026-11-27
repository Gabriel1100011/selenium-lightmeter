package com.selenium.lightmeter

import com.selenium.lightmeter.data.RollExporter
import com.selenium.lightmeter.data.db.FilmRollEntity
import com.selenium.lightmeter.data.db.LoggedFrameEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RollExporterTest {

    @Test
    fun csvEscapingHandlesCommasQuotesAndNewlines() {
        assertEquals("plain", RollExporter.escapeCsv("plain"))
        assertEquals("\"sunny, bright\"", RollExporter.escapeCsv("sunny, bright"))
        assertEquals("\"said \"\"cheese\"\"\"", RollExporter.escapeCsv("said \"cheese\""))
        assertEquals("\"line1\nline2\"", RollExporter.escapeCsv("line1\nline2"))
    }

    @Test
    fun formatRollAsCsvAndTextIncludeAllMetadata() {
        val roll = FilmRollEntity(
            id = 1L,
            name = "Autumn Walk #1",
            filmStock = "Kodak Portra 400",
            boxIso = 400,
            ratedIso = 200,
            formatKey = "35mm (36 exp)",
            maxFrames = 36,
            cameraBody = "Nikon FM"
        )
        val frames = listOf(
            LoggedFrameEntity(
                id = 10L,
                rollId = 1L,
                frameNumber = 1,
                timestampEpochMs = 1700000000000L,
                ev100 = 13.5,
                meteringMode = "REFLECTED",
                iso = 200,
                apertureLabel = "f/5.6",
                shutterLabel = "1/500",
                exposureCompEv = 0.5,
                focalLengthMm = 50,
                notes = "Golden hour, \"backlit\" trees",
                latitude = 37.7749,
                longitude = -122.4194
            )
        )

        val csv = RollExporter.formatRollAsCsv(roll, frames, useUtc = true)
        assertTrue(csv.contains("# Roll,Autumn Walk #1,Stock,Kodak Portra 400"))
        assertTrue(csv.contains("Frame,Timestamp,EV100,Mode,ISO,Aperture,Shutter,ExpComp"))
        assertTrue(csv.contains("f/5.6,1/500"))
        assertTrue(csv.contains("37.774900,-122.419400"))
        assertTrue(csv.contains("\"Golden hour, \"\"backlit\"\" trees\""))

        val txt = RollExporter.formatRollAsText(roll, frames, useUtc = true)
        assertTrue(txt.contains("SELENIUM FILM NOTEBOOK — Autumn Walk #1"))
        assertTrue(txt.contains("#01  f/5.6  1/500  ISO 200"))
        assertTrue(txt.contains("50mm"))
        assertTrue(txt.contains("GPS 37.77490, -122.41940"))
    }
}
