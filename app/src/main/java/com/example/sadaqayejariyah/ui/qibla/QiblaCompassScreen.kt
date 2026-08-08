package com.example.sadaqayejariyah.ui.qibla

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.sadaqayejariyah.core.localization.LocalAppStrings
import com.example.sadaqayejariyah.ui.components.AppFooter
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

private const val KAABA_LAT = 21.4225
private const val KAABA_LNG = 39.8262

fun qiblaBearing(lat: Double, lng: Double): Double {
    val phiK = Math.toRadians(KAABA_LAT)
    val lambdaK = Math.toRadians(KAABA_LNG)
    val phi = Math.toRadians(lat)
    val lambda = Math.toRadians(lng)
    val psi = atan2(
        sin(lambdaK - lambda),
        cos(phi) * tan(phiK) - sin(phi) * cos(lambdaK - lambda)
    )
    return (Math.toDegrees(psi) + 360) % 360
}

@Composable
fun QiblaCompassScreen(viewModel: QiblaViewModel = hiltViewModel()) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val location by viewModel.location.collectAsState()
    var azimuth by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rotationSensor == null) {
            hasSensor = false
            return@DisposableEffect onDispose { }
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rotationMatrix = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                val orientation = FloatArray(3)
                SensorManager.getOrientation(rotationMatrix, orientation)
                val degrees = Math.toDegrees(orientation[0].toDouble()).toFloat()
                azimuth = (degrees + 360) % 360
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensorManager.unregisterListener(listener) }
    }

    val qibla = remember(location) { qiblaBearing(location.latitude, location.longitude) }
    val needleRotation = (qibla - azimuth + 360).toFloat() % 360
    val isFacingQibla = needleRotation < 3 || needleRotation > 357

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(strings.qibla.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(location.cityName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(40.dp))

        if (!hasSensor) {
            Text(strings.qibla.sensorUnavailable, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.error)
        } else {
            Box(modifier = Modifier.size(280.dp), contentAlignment = Alignment.Center) {
                MinimalCompassDial(needleRotation = needleRotation, highlighted = isFacingQibla)
            }
            Spacer(Modifier.height(32.dp))
            if (isFacingQibla) {
                Text(strings.qibla.facingQibla, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            } else {
                Text("${needleRotation.roundToInt()}° ${strings.qibla.degreesFromNorth}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(24.dp))
            Text(strings.qibla.instructions, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(32.dp))
        AppFooter()
    }
}

@Composable
private fun MinimalCompassDial(needleRotation: Float, highlighted: Boolean) {
    val ringColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val accent = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Canvas(modifier = Modifier.fillMaxSize()) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(ringColor, radius = radius, center = center, style = Stroke(width = 2.dp.toPx()))
        for (i in 0 until 12) {
            val angle = Math.toRadians((i * 30).toDouble())
            val outer = Offset(center.x + (radius * sin(angle)).toFloat(), center.y - (radius * cos(angle)).toFloat())
            val inner = Offset(center.x + ((radius - 10.dp.toPx()) * sin(angle)).toFloat(), center.y - ((radius - 10.dp.toPx()) * cos(angle)).toFloat())
            drawLine(ringColor, inner, outer, strokeWidth = 2.dp.toPx())
        }
        rotate(degrees = needleRotation, pivot = center) {
            val tip = Offset(center.x, center.y - radius + 24.dp.toPx())
            val tail = Offset(center.x, center.y + radius * 0.3f)
            drawLine(accent, tail, tip, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(accent, radius = 9.dp.toPx(), center = tip)
        }
        drawCircle(accent, radius = 6.dp.toPx(), center = center)
    }
}
