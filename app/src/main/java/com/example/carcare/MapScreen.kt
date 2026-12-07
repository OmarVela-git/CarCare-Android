package com.example.carcare

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import java.util.Locale

data class TallerMecanico(
    val nombre: String,
    val zona: String,
    val especialidad: String,
    val ubicacion: LatLng
)

@SuppressLint("MissingPermission")
@Composable
fun MapScreen() {
    val context = LocalContext.current
    val ubicacionDefaultAgs = LatLng(21.8853, -102.2916)

    // Centros de servicio automotriz reales en Aguascalientes
    val talleres = remember {
        listOf(
            TallerMecanico(
                "Bosch Car Service Aguascalientes",
                "Norte / Colosio",
                "Diagnóstico electrónico, frenos y afinación",
                LatLng(21.9238, -102.3015)
            ),
            TallerMecanico(
                "Goodyear Autocare Independencia",
                "Av. Independencia",
                "Suspensión, alineación, balanceo y llantas",
                LatLng(21.9112, -102.2974)
            ),
            TallerMecanico(
                "Servicio Automotriz Segundo Anillo",
                "Av. Aguascalientes Sur",
                "Mecánica general y cambio de aceite",
                LatLng(21.8574, -102.2948)
            ),
            TallerMecanico(
                "Taller Mecánico y Eléctrico Centro",
                "Zona Centro",
                "Sistema eléctrico, batería y alternadores",
                LatLng(21.8825, -102.2921)
            )
        )
    }

    var tallerSeleccionado by remember { mutableStateOf(talleres[0]) }
    var ubicacionRealUsuario by remember { mutableStateOf<LatLng?>(null) }
    var direccionActual by remember { mutableStateOf("Obteniendo ubicación GPS...") }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(ubicacionDefaultAgs, 13f)
    }

    var tieneUbicacionActiva by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        val concedido = permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        tieneUbicacionActiva = concedido

        if (!concedido) {
            direccionActual = "Permiso de ubicación denegado"
            Toast.makeText(context, "Activa el GPS para detectar talleres cercanos.", Toast.LENGTH_SHORT).show()
        }
    }

    // Solicita el permiso de ubicación al abrir el mapa
    LaunchedEffect(Unit) {
        if (!tieneUbicacionActiva) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Escucha el sensor GPS real del teléfono cuando el permiso está concedido
    DisposableEffect(tieneUbicacionActiva) {
        if (!tieneUbicacionActiva) return@DisposableEffect onDispose {}

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

        // Obtiene la última ubicación conocida de inmediato
        try {
            val ultimaUbicacion = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (ultimaUbicacion != null) {
                ubicacionRealUsuario = LatLng(ultimaUbicacion.latitude, ultimaUbicacion.longitude)
            }
        } catch (_: Exception) { }

        val gpsListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                ubicacionRealUsuario = LatLng(location.latitude, location.longitude)
            }
        }

        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    4000L,
                    10f,
                    gpsListener
                )
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    4000L,
                    10f,
                    gpsListener
                )
            }
        } catch (_: Exception) { }

        onDispose {
            try {
                locationManager.removeUpdates(gpsListener)
            } catch (_: Exception) { }
        }
    }

    // Centra el mapa en tu ubicación física real y obtiene tu dirección con Geocoder
    LaunchedEffect(ubicacionRealUsuario) {
        ubicacionRealUsuario?.let { pos ->
            cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(pos, 15f))
            try {
                @Suppress("DEPRECATION")
                val geocoder = Geocoder(context, Locale.getDefault())
                val resultados = geocoder.getFromLocation(pos.latitude, pos.longitude, 1)
                direccionActual = if (!resultados.isNullOrEmpty()) {
                    resultados[0].getAddressLine(0) ?: "Ubicación GPS verificada"
                } else {
                    "GPS: ${String.format(Locale.US, "%.4f", pos.latitude)}, ${String.format(Locale.US, "%.4f", pos.longitude)}"
                }
            } catch (_: Exception) {
                direccionActual = "GPS: ${String.format(Locale.US, "%.4f", pos.latitude)}, ${String.format(Locale.US, "%.4f", pos.longitude)}"
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = MapProperties(isMyLocationEnabled = tieneUbicacionActiva),
            uiSettings = MapUiSettings(myLocationButtonEnabled = tieneUbicacionActiva)
        ) {
            talleres.forEach { taller ->
                Marker(
                    state = MarkerState(position = taller.ubicacion),
                    title = taller.nombre,
                    snippet = "${taller.zona} • ${taller.especialidad}",
                    onClick = {
                        tallerSeleccionado = taller
                        false
                    }
                )
            }
        }

        // Tarjeta superior mostrando tu ubicación GPS real detectada
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(16.dp)
                .background(Color(0xE6071223), RoundedCornerShape(12.dp))
                .border(1.dp, Color(0x6600C6FF), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "📍 Tu ubicación GPS actual",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF00C6FF)
                )
                Text(
                    text = direccionActual,
                    fontSize = 12.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Panel inferior conectado a la aplicación real de Google Maps
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp)
                .background(Color(0xF2071223), RoundedCornerShape(16.dp))
                .border(1.dp, Color(0x6600C6FF), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            // Botón principal: abre la APP OFICIAL de Google Maps buscando talleres reales cerca de ti
            Button(
                onClick = {
                    val base = ubicacionRealUsuario ?: ubicacionDefaultAgs
                    val searchUri = Uri.parse("geo:${base.latitude},${base.longitude}?q=taller+mecanico")
                    val mapsAppIntent = Intent(Intent.ACTION_VIEW, searchUri).apply {
                        setPackage("com.google.android.apps.maps")
                    }
                    try {
                        context.startActivity(mapsAppIntent)
                    } catch (_: Exception) {
                        // Respaldo si el dispositivo no tiene instalada la app de Google Maps
                        val webUri = Uri.parse(
                            "https://www.google.com/maps/search/taller+mecanico/@${base.latitude},${base.longitude},15z"
                        )
                        context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C6FF)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text(
                    text = "🔍 ABRIR TALLERES CERCANOS EN GOOGLE MAPS",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF03070E)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Selector rápido de centros de servicio en Aguascalientes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                talleres.forEach { taller ->
                    val seleccionado = taller == tallerSeleccionado
                    Button(
                        onClick = {
                            tallerSeleccionado = taller
                            cameraPositionState.position = CameraPosition.fromLatLngZoom(taller.ubicacion, 15f)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (seleccionado) Color(0xFF0056B3) else Color(0xFF1E293B)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            text = taller.zona,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = tallerSeleccionado.nombre,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = tallerSeleccionado.especialidad,
                fontSize = 12.sp,
                color = Color(0xFFA5B4FC)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Botón secundario: inicia navegación GPS giro a giro en la app oficial de Google Maps
            Button(
                onClick = {
                    val lat = tallerSeleccionado.ubicacion.latitude
                    val lng = tallerSeleccionado.ubicacion.longitude
                    val navUri = Uri.parse("google.navigation:q=$lat,$lng&mode=d")
                    val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
                        setPackage("com.google.android.apps.maps")
                    }
                    try {
                        context.startActivity(navIntent)
                    } catch (_: Exception) {
                        val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng")
                        context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
            ) {
                Text(
                    text = "🧭 INICIAR RUTA GPS EN GOOGLE MAPS",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}