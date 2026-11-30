package app.pollinate.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSessionAuthorizationTest {

    @Test
    fun `own app and system media controllers are allowed`() {
        assertTrue(isControllerAllowed("app.pollinate", "app.pollinate", false, false, false))
        assertTrue(isControllerAllowed("com.android.systemui", "app.pollinate", false, false, false))
        assertTrue(isControllerAllowed("com.google.android.projection.gearhead", "app.pollinate", false, false, false))
    }

    @Test
    fun `automotive and trusted controllers keep working`() {
        assertTrue(isControllerAllowed("vendor.car", "app.pollinate", false, true, false))
        assertTrue(isControllerAllowed("vendor.companion", "app.pollinate", false, false, true))
        assertTrue(isControllerAllowed("vendor.trusted", "app.pollinate", true, false, false))
    }

    @Test
    fun `an unknown third-party app is rejected`() {
        assertFalse(isControllerAllowed("com.example.malware", "app.pollinate", false, false, false))
    }
}
