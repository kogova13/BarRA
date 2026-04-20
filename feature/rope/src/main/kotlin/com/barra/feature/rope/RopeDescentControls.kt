package com.barra.feature.rope

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.barra.core.model.AltitudeSample
import com.barra.core.model.RopeDescentSessionParams
import com.barra.core.model.RopeSessionController
import com.barra.core.model.RopeWorkStartMarkerType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun RopeDescentControls(
    altitudeSample: AltitudeSample?,
    activeSessionId: String?,
    ropeSessionController: RopeSessionController,
    selectedBuildingId: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ropeLengthText by remember { mutableStateOf("60") }
    var reserveText by remember { mutableStateOf("0") }
    var startType by remember { mutableStateOf(RopeWorkStartMarkerType.GROUND) }
    var floorText by remember { mutableStateOf("") }
    var descentParams by remember { mutableStateOf<RopeDescentSessionParams?>(null) }
    var descentStartAlt by remember { mutableDoubleStateOf(Double.NaN) }
    var firedThresholds by remember(activeSessionId) { mutableStateOf(setOf<Int>()) }
    var lastVisualWarning by remember { mutableStateOf<String?>(null) }
    var soundOn by remember { mutableStateOf(true) }
    var vibrateOn by remember { mutableStateOf(true) }
    var visualOn by remember { mutableStateOf(true) }

    val toneGen = remember { ToneGenerator(AudioManager.STREAM_ALARM, 92) }
    DisposableEffect(Unit) {
        onDispose { toneGen.release() }
    }

    LaunchedEffect(activeSessionId) {
        if (activeSessionId == null) {
            descentParams = null
            descentStartAlt = Double.NaN
            firedThresholds = emptySet()
            lastVisualWarning = null
        }
    }

    val ropeM = descentParams?.ropeLengthM
    val reserveM = descentParams?.ropeReserveM ?: 0.0
    val curAlt = altitudeSample?.altitudeMeters

    LaunchedEffect(curAlt, activeSessionId, ropeM, descentStartAlt, soundOn, vibrateOn, visualOn) {
        val params = descentParams
        val rope = ropeM
        if (activeSessionId == null || params == null || rope == null || rope <= 0.0) return@LaunchedEffect
        val startAlt = descentStartAlt
        if (startAlt.isNaN() || curAlt == null) return@LaunchedEffect
        val effective = (rope - reserveM).coerceAtLeast(0.0)
        val descended = (startAlt - curAlt).coerceAtLeast(0.0)
        val remaining = effective - descended
        val thr = when {
            remaining <= 5 && 5 !in firedThresholds -> 5
            remaining <= 10 && 10 !in firedThresholds -> 10
            remaining <= 20 && 20 !in firedThresholds -> 20
            else -> null
        }
        if (thr != null) {
            firedThresholds = firedThresholds + thr
            val msg = context.getString(R.string.rope_descent_warn_m, thr)
            if (visualOn) lastVisualWarning = msg
            if (soundOn) toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 280)
            if (vibrateOn) vibratePulse(context, thr)
            delay(350)
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.rope_descent_section_title), style = MaterialTheme.typography.titleMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = startType == RopeWorkStartMarkerType.GROUND,
                onClick = { startType = RopeWorkStartMarkerType.GROUND },
                label = { Text(stringResource(R.string.rope_start_ground)) },
            )
            FilterChip(
                selected = startType == RopeWorkStartMarkerType.ROOF,
                onClick = { startType = RopeWorkStartMarkerType.ROOF },
                label = { Text(stringResource(R.string.rope_start_roof)) },
            )
            FilterChip(
                selected = startType == RopeWorkStartMarkerType.FLOOR,
                onClick = { startType = RopeWorkStartMarkerType.FLOOR },
                label = { Text(stringResource(R.string.rope_start_floor)) },
            )
        }
        if (startType == RopeWorkStartMarkerType.FLOOR) {
            OutlinedTextField(
                value = floorText,
                onValueChange = { floorText = it.filter { c -> c.isDigit() || c == '-' } },
                label = { Text(stringResource(R.string.rope_floor_number_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedTextField(
            value = ropeLengthText,
            onValueChange = { ropeLengthText = it },
            label = { Text(stringResource(R.string.rope_rope_length_m)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = reserveText,
            onValueChange = { reserveText = it },
            label = { Text(stringResource(R.string.rope_rope_reserve_m)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.rope_alert_sound), style = MaterialTheme.typography.bodySmall)
            Switch(soundOn, onCheckedChange = { soundOn = it })
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.rope_alert_vibrate), style = MaterialTheme.typography.bodySmall)
            Switch(vibrateOn, onCheckedChange = { vibrateOn = it })
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.rope_alert_visual), style = MaterialTheme.typography.bodySmall)
            Switch(visualOn, onCheckedChange = { visualOn = it })
        }

        if (activeSessionId != null && ropeM != null && ropeM > 0 && !descentStartAlt.isNaN() && curAlt != null) {
            val effective = (ropeM - reserveM).coerceAtLeast(0.0)
            val descended = (descentStartAlt - curAlt).coerceAtLeast(0.0)
            val remaining = (effective - descended).coerceAtLeast(0.0)
            Text(
                stringResource(R.string.rope_descent_remaining_format, remaining, descended),
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        if (visualOn && lastVisualWarning != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    lastVisualWarning!!,
                    modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val alt = altitudeSample?.altitudeMeters ?: return@Button
                    val r = ropeLengthText.replace(',', '.').toDoubleOrNull() ?: return@Button
                    if (r <= 0) return@Button
                    val res = reserveText.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val floorNum = if (startType == RopeWorkStartMarkerType.FLOOR) {
                        floorText.toIntOrNull()
                    } else {
                        null
                    }
                    if (startType == RopeWorkStartMarkerType.FLOOR && floorNum == null) return@Button
                    val params = RopeDescentSessionParams(
                        buildingId = selectedBuildingId,
                        ropeLengthM = r,
                        ropeReserveM = res,
                        startMarkerType = startType,
                        startFloorNumber = floorNum,
                        notes = null,
                    )
                    descentParams = params
                    descentStartAlt = alt
                    firedThresholds = emptySet()
                    scope.launch {
                        ropeSessionController.startDescentSession(params)
                    }
                },
                enabled = activeSessionId == null,
            ) {
                Text(stringResource(R.string.rope_descent_start))
            }
            Button(
                onClick = {
                    scope.launch { ropeSessionController.endSession() }
                },
                enabled = activeSessionId != null,
            ) {
                Text(stringResource(R.string.rope_descent_stop))
            }
        }
    }
}

private fun vibratePulse(context: Context, thresholdM: Int) {
    val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    if (vibrator == null || !vibrator.hasVibrator()) return
    val ms = when (thresholdM) {
        20 -> 220L
        10 -> 320L
        else -> 450L
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(ms)
    }
}
