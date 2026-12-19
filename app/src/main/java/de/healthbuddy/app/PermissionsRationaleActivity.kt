package de.healthbuddy.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Wird von Health Connect angezeigt, wenn man fragt, wofür die App die Daten nutzt. */
class PermissionsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().padding(24.dp)) {
                        Text("Datenschutz bei HealthBuddy", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "HealthBuddy liest Schritte, verbrannte Kalorien, Trainings, Gewicht und " +
                                "Ernährung aus Health Connect, um deine Kalorienbilanz und deinen " +
                                "Gewichtsverlauf anzuzeigen. Eigene Einträge (Essen, Sport, Gewicht) " +
                                "werden in Health Connect gespeichert. Die Daten bleiben auf deinem Handy.",
                            Modifier.padding(top = 16.dp),
                        )
                        Button(onClick = { finish() }, modifier = Modifier.padding(top = 24.dp)) {
                            Text("Schließen")
                        }
                    }
                }
            }
        }
    }
}
