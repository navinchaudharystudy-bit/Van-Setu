package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface as AndroidSurface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrassLight
import com.example.ui.theme.CreamCanvas
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SosRed
import com.example.ui.theme.tabularNumericStyle
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CompassScreen(onBack: () -> Unit) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var azimuthDeg by remember { mutableFloatStateOf(0f) }
    var pitchDeg by remember { mutableFloatStateOf(0f) }
    var rollDeg by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val gravity = FloatArray(3)
        val geomag = FloatArray(3)
        val rMat = FloatArray(9)
        val remapped = FloatArray(9)
        val orient = FloatArray(3)

        fun updateFromRotationMatrix() {
            val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: AndroidSurface.ROTATION_0
            val (axisX, axisY) = when (rotation) {
                AndroidSurface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                AndroidSurface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                AndroidSurface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            SensorManager.remapCoordinateSystem(rMat, axisX, axisY, remapped)
            SensorManager.getOrientation(remapped, orient)
            azimuthDeg = ((Math.toDegrees(orient[0].toDouble()).toFloat()) + 360f) % 360f
            pitchDeg = Math.toDegrees(orient[1].toDouble()).toFloat()
            rollDeg = Math.toDegrees(orient[2].toDouble()).toFloat()
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rMat, event.values)
                        updateFromRotationMatrix()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        if (SensorManager.getRotationMatrix(rMat, null, gravity, geomag)) updateFromRotationMatrix()
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomag, 0, 3)
                        if (SensorManager.getRotationMatrix(rMat, null, gravity, geomag)) updateFromRotationMatrix()
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            accelSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
            magSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        }

        onDispose { sensorManager.unregisterListener(listener) }
    }

    val cardinal = when (((azimuthDeg + 22.5f) % 360f / 45f).toInt()) {
        0 -> "N (ઉત્તર)"
        1 -> "NE (ઈશાન)"
        2 -> "E (પૂર્વ)"
        3 -> "SE (અગ્નિ)"
        4 -> "S (દક્ષિણ)"
        5 -> "SW (નૈઋત્ય)"
        6 -> "W (પશ્ચિમ)"
        else -> "NW (વાયવ્ય)"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamCanvas)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Integrated Top Header Spirit Level (3 equal pills/modules)
        Surface(
            color = ForestDeep,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, RoyalGold),
            modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("સ્પિરિટ લેવલ (Spirit Level)", color = BrassLight, style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpiritPill("X-Roll", "${rollDeg.roundToInt()}°", Modifier.weight(1f))
                    SpiritPill("Y-Pitch", "${pitchDeg.roundToInt()}°", Modifier.weight(1f))
                    SpiritPill("Status", if (kotlin.math.abs(rollDeg) < 4 && kotlin.math.abs(pitchDeg) < 4) "LEVEL" else "TILT", Modifier.weight(1f))
                }
            }
        }

        // Main Organic Brass & Forest Green Compass Dial
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(2.dp, RoyalGold),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)

                    // Outer deep forest bezel
                    drawCircle(color = ForestDeep, radius = radius, center = center)
                    drawCircle(color = RoyalGold, radius = radius, center = center, style = Stroke(width = 10f))
                    drawCircle(color = BrassLight, radius = radius * 0.88f, center = center, style = Stroke(width = 3f))

                    // Rotating dial ticks
                    rotate(degrees = -azimuthDeg, pivot = center) {
                        for (deg in 0 until 360 step 5) {
                            val angleRad = Math.toRadians(deg.toDouble() - 90.0)
                            val isMajor = deg % 30 == 0
                            val inner = radius * if (isMajor) 0.72f else 0.80f
                            val outer = radius * 0.86f
                            drawLine(
                                color = if (deg == 0) SosRed else if (isMajor) BrassLight else PureWhite.copy(alpha = 0.55f),
                                start = Offset(center.x + inner * cos(angleRad).toFloat(), center.y + inner * sin(angleRad).toFloat()),
                                end = Offset(center.x + outer * cos(angleRad).toFloat(), center.y + outer * sin(angleRad).toFloat()),
                                strokeWidth = if (isMajor) 5f else 2f
                            )
                        }
                        // North crimson needle
                        val northPath = Path().apply {
                            moveTo(center.x, center.y - radius * 0.65f)
                            lineTo(center.x - 18f, center.y)
                            lineTo(center.x + 18f, center.y)
                            close()
                        }
                        drawPath(northPath, color = SosRed)
                        // South brass needle
                        val southPath = Path().apply {
                            moveTo(center.x, center.y + radius * 0.65f)
                            lineTo(center.x - 18f, center.y)
                            lineTo(center.x + 18f, center.y)
                            close()
                        }
                        drawPath(southPath, color = BrassLight)
                    }

                    // Center brass pin
                    drawCircle(color = RoyalGold, radius = 16f, center = center)
                    drawCircle(color = ForestDeep, radius = 7f, center = center)
                }
            }
        }

        // Tabular Degree & Coordinate Readout
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = ForestDeep),
            border = BorderStroke(1.5.dp, RoyalGold),
            modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${azimuthDeg.roundToInt()}°",
                    style = tabularNumericStyle(MaterialTheme.typography.displayLarge).copy(fontSize = 40.sp, fontWeight = FontWeight.Bold),
                    color = BrassLight
                )
                Text(text = cardinal, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Text("LAT 21.12430°N", style = tabularNumericStyle(MaterialTheme.typography.labelSmall), color = PureWhite.copy(alpha = 0.85f))
                    Text("LNG 70.82420°E", style = tabularNumericStyle(MaterialTheme.typography.labelSmall), color = PureWhite.copy(alpha = 0.85f))
                    Text("ACC ±4.5m", style = tabularNumericStyle(MaterialTheme.typography.labelSmall), color = BrassLight)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SpiritPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = PureWhite.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, color = BrassLight, style = MaterialTheme.typography.labelSmall)
            Text(value, color = PureWhite, style = tabularNumericStyle(MaterialTheme.typography.titleSmall))
        }
    }
}
