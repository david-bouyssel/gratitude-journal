package io.github.davidbouyssel.gratitude

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.github.davidbouyssel.gratitude.ui.GratitudeRoot
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val services = (application as GratitudeApp).services
        // Android forgets the alarms of an app that was force-stopped: plan them again at each launch.
        lifecycleScope.launch { services.reminders.reschedule() }
        setContent { GratitudeRoot(services) }
    }
}
