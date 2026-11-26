package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.AlertLanguage
import com.example.model.DetectionSensitivity
import com.example.model.ObstacleCategory
import com.example.model.VisionSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("VISION-AI", appName)
    }

    @Test
    fun `multilingual obstacle phrases match supported languages`() {
        assertEquals("Chair ahead", ObstacleCategory.CHAIR.alertPhrase(AlertLanguage.ENGLISH))
        assertEquals("आगे मेज़ है", ObstacleCategory.TABLE.alertPhrase(AlertLanguage.HINDI))
        assertEquals("समोर व्यक्ती आहे", ObstacleCategory.PERSON.alertPhrase(AlertLanguage.MARATHI))
        assertEquals("समोर अडथळा आहे", ObstacleCategory.OTHER.alertPhrase(AlertLanguage.MARATHI))
    }

    @Test
    fun `sensitivity threshold mapping and category filters behave accurately`() {
        assertEquals(DetectionSensitivity.LOW, DetectionSensitivity.fromThresholdPercent(22))
        assertEquals(DetectionSensitivity.MEDIUM, DetectionSensitivity.fromThresholdPercent(12))
        assertEquals(DetectionSensitivity.HIGH, DetectionSensitivity.fromThresholdPercent(5))

        val settings = VisionSettings(enableChair = false, enablePerson = true)
        assertFalse(settings.isCategoryEnabled(ObstacleCategory.CHAIR))
        assertTrue(settings.isCategoryEnabled(ObstacleCategory.PERSON))
    }
}
