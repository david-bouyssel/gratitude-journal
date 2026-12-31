package io.github.davidbouyssel.gratitude

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import io.github.davidbouyssel.gratitude.ui.GratitudeRoot

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val services = (application as GratitudeApp).services
        setContent { GratitudeRoot(services) }
    }
}
