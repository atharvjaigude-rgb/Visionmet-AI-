package com.example

import com.example.model.AlertLanguage
import com.example.model.DetectionSensitivity
import com.example.model.ObstacleCategory
import com.example.model.VisionSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `multilingual obstacle phrases match supported languages`() {
        assertEquals("Chair ahead", ObstacleCategory.CHAIR.alertPhrase(AlertLanguage.ENGLISH))
        assertEquals("Table ahead", ObstacleCategory.TABLE.alertPhrase(AlertLanguage.ENGLISH))
        assertEquals("Person ahead", ObstacleCategory.PERSON.alertPhrase(AlertLanguage.ENGLISH))
        assertEquals("Obstacle ahead", ObstacleCategory.OTHER.alertPhrase(AlertLanguage.ENGLISH))

        assertEquals("आगे कुर्सी है", ObstacleCategory.CHAIR.alertPhrase(AlertLanguage.HINDI))
        assertEquals("आगे मेज़ है", ObstacleCategory.TABLE.alertPhrase(AlertLanguage.HINDI))
        assertEquals("आगे व्यक्ति है", ObstacleCategory.PERSON.alertPhrase(AlertLanguage.HINDI))
        assertEquals("आगे रुकावट है", ObstacleCategory.OTHER.alertPhrase(AlertLanguage.HINDI))

        assertEquals("समोर खुर्ची आहे", ObstacleCategory.CHAIR.alertPhrase(AlertLanguage.MARATHI))
        assertEquals("समोर टेबल आहे", ObstacleCategory.TABLE.alertPhrase(AlertLanguage.MARATHI))
        assertEquals("समोर व्यक्ती आहे", ObstacleCategory.PERSON.alertPhrase(AlertLanguage.MARATHI))
        assertEquals("समोर अडथळा आहे", ObstacleCategory.OTHER.alertPhrase(AlertLanguage.MARATHI))
    }

    @Test
    fun `sensitivity threshold mapping and category filters behave accurately`() {
        assertEquals(DetectionSensitivity.LOW, DetectionSensitivity.fromThresholdPercent(22))
        assertEquals(DetectionSensitivity.MEDIUM, DetectionSensitivity.fromThresholdPercent(12))
        assertEquals(DetectionSensitivity.HIGH, DetectionSensitivity.fromThresholdPercent(5))

        val settings = VisionSettings(enableChair = false, enableTable = true, enablePerson = true, enableOther = false)
        assertFalse(settings.isCategoryEnabled(ObstacleCategory.CHAIR))
        assertTrue(settings.isCategoryEnabled(ObstacleCategory.TABLE))
        assertTrue(settings.isCategoryEnabled(ObstacleCategory.PERSON))
        assertFalse(settings.isCategoryEnabled(ObstacleCategory.OTHER))
    }
}
