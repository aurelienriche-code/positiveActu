package fr.positiveactu.app.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import fr.positiveactu.app.PositiveActuApplication
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Test d'intégration du Flash 5 : exécute le vrai worker (téléchargement des flux,
 * tri, notification). Nécessite un appareil ou émulateur connecté à Internet.
 */
@RunWith(AndroidJUnit4::class)
class FlashWorkerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private val flash = (context as PositiveActuApplication).container.flashNotifications
    private var wasEnabled = false

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        wasEnabled = flash.isEnabled()
        flash.enable()
        notificationManager.cancelAll()
    }

    /** Remet le réglage de l'utilisateur tel qu'il était avant le test. */
    @After
    fun tearDown() {
        if (wasEnabled) flash.enable() else flash.disable()
    }

    @Test
    fun doWork_postsFlashNotificationWithFiveHeadlines() = runBlocking {
        val worker = TestListenableWorkerBuilder<FlashWorker>(context).build()

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        val notification = notificationManager.activeNotifications
            .firstOrNull { it.id == 5 }
            ?.notification
        assertNotNull("Aucune notification Flash 5 publiée", notification)
        val extras = notification!!.extras
        assertEquals("Flash 5 : vos bonnes nouvelles du jour", extras.getString(Notification.EXTRA_TITLE))
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES).orEmpty()
        assertEquals(5, lines.size)
        assertTrue(lines.first().startsWith("1. "))
    }

    @Test
    fun doWork_whenDisabled_doesNothing() = runBlocking {
        flash.disable()
        val worker = TestListenableWorkerBuilder<FlashWorker>(context).build()

        assertEquals(ListenableWorker.Result.success(), worker.doWork())
        assertTrue(notificationManager.activeNotifications.none { it.id == 5 })
    }
}
