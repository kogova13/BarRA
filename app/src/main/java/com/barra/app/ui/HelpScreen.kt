package com.barra.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun HelpScreenDialog(
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("BarRa · Help") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HelpBlock("1. What is BarRa", "BarRa helps with barometric altitude, floor navigation, and rope/RA workflows.")
                HelpBlock("2. RA screen", "RA shows floor and altitude limbs, target distance, and quick controls P1..P4.")
                HelpBlock("3. Creating buildings", "Use New building to set name, GPS/address, and calibration markers.")
                HelpBlock("4. Calibration", "Use \"I am here\" or floor/ground/roof calibration to align local model.")
                HelpBlock("5. Targets", "You can keep multiple targets, select active one, and set short names.")
                HelpBlock("6. Voice/Beep", "First callout says full distance, next callouts follow half-distance steps.")
                HelpBlock("7. On-site", "Arrival triggers when distance is below the configured arrival threshold.")
                HelpBlock("8. GPS & address", "GPS coordinates and address are stored separately from building name.")
                HelpBlock("9. Troubleshooting", "If floor or target feels wrong, recalibrate current floor and check markers.")
                HelpBlock("10. Buttons", "P1: building menu, P2: here/calibrate, P3: power mode, P4: target control.")
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("Close") }
        },
    )
}

@Composable
private fun HelpBlock(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(bottom = 2.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

