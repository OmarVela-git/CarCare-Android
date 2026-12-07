package com.example.carcare

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class VehiculoItem(
    val id: String,
    val marca: String,
    val modelo: String,
    val anio: String,
    val placas: String,
    val kilometraje: Int,
    val kmProximoServicio: Int,
    val ultimoServicio: String
)

data class ServicioAutomotriz(
    val nombre: String,
    val descripcion: String,
    val tiempoEstimado: String,
    val monto: Double
)

data class PagoItem(
    val id: String,
    val transactionId: String,
    val servicio: String,
    val vehiculo: String,
    val monto: Double,
    val fecha: String
)

@Composable
fun AddVehicleScreen(
    userId: String,
    onSaveVehicle: (String, String, String, String, String, () -> Unit) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToMap: () -> Unit
) {
    // Pestaña activa: 0 = Garaje, 1 = Servicios/PayPal, 2 = Talleres GPS
    var tabSeleccionada by remember { mutableIntStateOf(0) }

    // Estados del formulario de registro vehicular
    var mostrarFormulario by remember { mutableStateOf(false) }
    var marca by remember { mutableStateOf("") }
    var modelo by remember { mutableStateOf("") }
    var anio by remember { mutableStateOf("") }
    var placas by remember { mutableStateOf("") }
    var kilometraje by remember { mutableStateOf("") }
    var evidenciaBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Listas sincronizadas en tiempo real desde Firestore
    var listaVehiculos by remember { mutableStateOf<List<VehiculoItem>>(emptyList()) }
    var listaPagos by remember { mutableStateOf<List<PagoItem>>(emptyList()) }

    // Estados del Checkout PayPal Sandbox
    var mostrarPayPalDialog by remember { mutableStateOf(false) }
    var procesandoPago by remember { mutableStateOf(false) }
    var autoSeleccionadoParaPago by remember { mutableStateOf<VehiculoItem?>(null) }

    // Estados para confirmación de eliminación y Derechos ARCO (Borrado Total)
    var autoAEliminar by remember { mutableStateOf<VehiculoItem?>(null) }
    var pagoAEliminar by remember { mutableStateOf<PagoItem?>(null) }
    var mostrarGestionDatosDialog by remember { mutableStateOf(false) }
    var eliminandoDatos by remember { mutableStateOf(false) }

    val serviciosDisponibles = remember {
        listOf(
            ServicioAutomotriz(
                "Diagnóstico con Escáner OBD2",
                "Lectura de códigos de falla en computadora, sensores y batería.",
                "45 min",
                450.00
            ),
            ServicioAutomotriz(
                "Cambio de Aceite Sintético y Filtros",
                "Aceite sintético multigrado, filtro de aceite, aire y revisión de niveles.",
                "1 hora",
                850.00
            ),
            ServicioAutomotriz(
                "Servicio de Frenos y Balatas",
                "Revisión de discos, cambio de balatas delanteras y purga de líquido.",
                "2 horas",
                1300.00
            ),
            ServicioAutomotriz(
                "Afinación Mayor Completa",
                "Bujías, lavado de inyectores, cuerpo de aceleración, aceite y filtros.",
                "3 horas",
                1850.00
            )
        )
    }
    var servicioSeleccionado by remember { mutableStateOf(serviciosDisponibles[0]) }

    val context = LocalContext.current
    val db = remember { FirebaseFirestore.getInstance() }
    val auth = remember { FirebaseAuth.getInstance() }
    val currentUser = remember { auth.currentUser }
    val nombreUsuario = remember {
        currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Conductor"
    }

    // Función atómica (WriteBatch) para borrar todos los registros del usuario en Firestore
    fun eliminarTodosLosDatosUsuario(eliminarCuentaAuth: Boolean) {
        if (eliminandoDatos) return
        eliminandoDatos = true

        db.collection("vehiculos").whereEqualTo("userId", userId).get()
            .addOnSuccessListener { vehiculosSnap ->
                db.collection("pagos").whereEqualTo("userId", userId).get()
                    .addOnSuccessListener { pagosSnap ->
                        val batch = db.batch()
                        vehiculosSnap.documents.forEach { batch.delete(it.reference) }
                        pagosSnap.documents.forEach { batch.delete(it.reference) }

                        batch.commit()
                            .addOnSuccessListener {
                                evidenciaBitmap = null
                                if (eliminarCuentaAuth) {
                                    auth.currentUser?.delete()
                                        ?.addOnCompleteListener { task ->
                                            eliminandoDatos = false
                                            mostrarGestionDatosDialog = false
                                            if (task.isSuccessful) {
                                                Toast.makeText(
                                                    context,
                                                    "Cuenta y todos tus datos eliminados permanentemente.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    "Datos borrados. Por seguridad, vuelve a iniciar sesión para eliminar la cuenta.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                            onNavigateBack()
                                        }
                                } else {
                                    eliminandoDatos = false
                                    mostrarGestionDatosDialog = false
                                    Toast.makeText(
                                        context,
                                        "Se eliminaron ${vehiculosSnap.size()} vehículos y ${pagosSnap.size()} comprobantes.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                            .addOnFailureListener { e ->
                                eliminandoDatos = false
                                Toast.makeText(
                                    context,
                                    "Error al depurar datos: ${e.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                    }
                    .addOnFailureListener { e ->
                        eliminandoDatos = false
                        Toast.makeText(context, "Error al consultar pagos: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener { e ->
                eliminandoDatos = false
                Toast.makeText(context, "Error al consultar vehículos: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // Lanzador real de cámara
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            evidenciaBitmap = bitmap
            Toast.makeText(context, "Evidencia fotográfica capturada.", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            takePictureLauncher.launch(null)
        } else {
            Toast.makeText(context, "Permiso de cámara denegado.", Toast.LENGTH_SHORT).show()
        }
    }

    // Escucha en tiempo real los vehículos del usuario
    DisposableEffect(userId) {
        val listener = db.collection("vehiculos")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error == null && snapshot != null) {
                    val autos = snapshot.documents.map { doc ->
                        val km = (doc.getLong("kilometraje") ?: 0L).toInt()
                        val kmProx = (doc.getLong("kmProximoServicio") ?: (km + 10000L)).toInt()
                        VehiculoItem(
                            id = doc.id,
                            marca = doc.getString("marca") ?: "",
                            modelo = doc.getString("modelo") ?: "",
                            anio = doc.getString("anio") ?: "",
                            placas = doc.getString("placas") ?: "",
                            kilometraje = km,
                            kmProximoServicio = kmProx,
                            ultimoServicio = doc.getString("ultimoServicio") ?: "Sin servicios registrados"
                        )
                    }
                    listaVehiculos = autos
                    if (autos.isEmpty()) {
                        mostrarFormulario = true
                        autoSeleccionadoParaPago = null
                    } else if (autoSeleccionadoParaPago == null || autos.none { it.id == autoSeleccionadoParaPago?.id }) {
                        autoSeleccionadoParaPago = autos[0]
                    }
                }
            }
        onDispose { listener.remove() }
    }

    // Escucha en tiempo real los comprobantes PayPal del usuario
    DisposableEffect(userId) {
        val paymentListener = db.collection("pagos")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error == null && snapshot != null) {
                    listaPagos = snapshot.documents.map { doc ->
                        PagoItem(
                            id = doc.id,
                            transactionId = doc.getString("transactionId") ?: "",
                            servicio = doc.getString("servicio") ?: "",
                            vehiculo = doc.getString("vehiculo") ?: "",
                            monto = doc.getDouble("monto") ?: 0.0,
                            fecha = doc.getString("fecha") ?: ""
                        )
                    }
                }
            }
        onDispose { paymentListener.remove() }
    }

    // =========================================================================
    // DIÁLOGO 1: CONFIRMACIÓN PARA ELIMINAR VEHÍCULO INDIVIDUAL
    // =========================================================================
    autoAEliminar?.let { auto ->
        AlertDialog(
            onDismissRequest = { autoAEliminar = null },
            containerColor = Color(0xFF0F172A),
            title = {
                Text("Eliminar Vehículo", color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "¿Seguro que deseas eliminar el ${auto.marca} ${auto.modelo} (${auto.placas}) de tu garaje en la nube? Esta acción no se puede deshacer.",
                    color = Color(0xFFE2E8F0),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        db.collection("vehiculos").document(auto.id).delete()
                            .addOnSuccessListener {
                                Toast.makeText(context, "Vehículo eliminado de la nube", Toast.LENGTH_SHORT).show()
                            }
                            .addOnFailureListener { e ->
                                Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        autoAEliminar = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("Sí, Eliminar", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { autoAEliminar = null }) {
                    Text("Cancelar", color = Color(0xFF9CA3AF))
                }
            }
        )
    }

    // =========================================================================
    // DIÁLOGO 2: CONFIRMACIÓN PARA ELIMINAR COMPROBANTE DE PAGO INDIVIDUAL
    // =========================================================================
    pagoAEliminar?.let { pago ->
        AlertDialog(
            onDismissRequest = { pagoAEliminar = null },
            containerColor = Color(0xFF0F172A),
            title = {
                Text("Eliminar Comprobante", color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "¿Deseas eliminar el registro de pago ${pago.transactionId} (${pago.servicio}) de tu historial?",
                    color = Color(0xFFE2E8F0),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        db.collection("pagos").document(pago.id).delete()
                            .addOnSuccessListener {
                                Toast.makeText(context, "Comprobante eliminado", Toast.LENGTH_SHORT).show()
                            }
                            .addOnFailureListener { e ->
                                Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        pagoAEliminar = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("Eliminar", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pagoAEliminar = null }) {
                    Text("Cancelar", color = Color(0xFF9CA3AF))
                }
            }
        )
    }

    // =========================================================================
    // DIÁLOGO 3: CENTRO DE PRIVACIDAD Y BORRADO TOTAL (DERECHOS ARCO)
    // =========================================================================
    if (mostrarGestionDatosDialog) {
        AlertDialog(
            onDismissRequest = { if (!eliminandoDatos) mostrarGestionDatosDialog = false },
            containerColor = Color(0xFF0F172A),
            title = {
                Text(
                    text = "Gestión de Datos y Privacidad",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "En cumplimiento con tus Derechos ARCO (Cancelación), puedes depurar tus registros almacenados en Cloud Firestore:",
                        color = Color(0xFFA5B4FC),
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Resumen de registros actuales del usuario en la nube
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF071223), RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0x334BA3FE), RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Datos vinculados a tu cuenta:",
                            color = Color(0xFF9CA3AF),
                            fontSize = 11.sp
                        )
                        Text(
                            text = "• Vehículos registrados: ${listaVehiculos.size}",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "• Comprobantes de pago: ${listaPagos.size}",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Acción 1: Borrar todos los registros pero conservar la cuenta
                    Button(
                        onClick = { eliminarTodosLosDatosUsuario(eliminarCuentaAuth = false) },
                        enabled = !eliminandoDatos && (listaVehiculos.isNotEmpty() || listaPagos.isNotEmpty()),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (eliminandoDatos) "DEPURANDO..." else "🧹 Vaciar Vehículos y Pagos",
                            color = Color(0xFFFBBF24),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Acción 2: Derecho al olvido completo (borra datos + cuenta Firebase Auth)
                    Button(
                        onClick = { eliminarTodosLosDatosUsuario(eliminarCuentaAuth = true) },
                        enabled = !eliminandoDatos,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF991B1B)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (eliminandoDatos) "ELIMINANDO CUENTA..." else "⚠️ Eliminar Cuenta y Todos los Datos",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { mostrarGestionDatosDialog = false },
                    enabled = !eliminandoDatos
                ) {
                    Text("Cerrar", color = Color(0xFF00C6FF))
                }
            }
        )
    }

    // =========================================================================
    // DIÁLOGO 4: MODAL DE CHECKOUT PAYPAL SANDBOX
    // =========================================================================
    if (mostrarPayPalDialog) {
        val nombreAutoPago = autoSeleccionadoParaPago?.let {
            "${it.marca} ${it.modelo} (${it.placas})"
        } ?: "Vehículo General"

        AlertDialog(
            onDismissRequest = { if (!procesandoPago) mostrarPayPalDialog = false },
            containerColor = Color(0xFF0F172A),
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PayPal Checkout",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF0070BA), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "SANDBOX",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Comercio: CarCare Servicios Automotrices",
                        color = Color(0xFFA5B4FC),
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Vehículo: $nombreAutoPago",
                        color = Color(0xFF00C6FF),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Servicio seleccionado:",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${servicioSeleccionado.nombre} (${servicioSeleccionado.tiempoEstimado})",
                        color = Color(0xFFE2E8F0),
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF071223), RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0x334BA3FE), RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Cuenta Comprador Sandbox:",
                            color = Color(0xFF9CA3AF),
                            fontSize = 11.sp
                        )
                        Text(
                            text = "sb-buyer@personal.example.com",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Método: Saldo PayPal / Visa Sandbox •••• 4242",
                            color = Color(0xFFA5B4FC),
                            fontSize = 11.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total a pagar:", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(
                            text = "$${String.format(Locale.US, "%.2f", servicioSeleccionado.monto)} MXN",
                            color = Color(0xFF34D399),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(
                        onClick = {
                            try {
                                val itemEncoded = Uri.encode("CarCare - ${servicioSeleccionado.nombre}")
                                val amountFormatted = String.format(Locale.US, "%.2f", servicioSeleccionado.monto)
                                val sandboxWebUrl =
                                    "https://www.sandbox.paypal.com/cgi-bin/webscr?cmd=_xclick" +
                                            "&business=carcare-merchant@business.example.com" +
                                            "&item_name=$itemEncoded" +
                                            "&amount=$amountFormatted" +
                                            "&currency_code=MXN"
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(sandboxWebUrl)))
                            } catch (_: Exception) {
                                Toast.makeText(context, "No se encontró navegador web", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = !procesandoPago,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Abrir orden en servidor web PayPal Sandbox ↗",
                            color = Color(0xFF00C6FF),
                            fontSize = 11.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (procesandoPago) return@Button
                        procesandoPago = true

                        val txId = "PAYID-" + UUID.randomUUID().toString()
                            .replace("-", "")
                            .take(12)
                            .uppercase()
                        val fechaActual = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                            .format(Date())

                        val reciboPago = hashMapOf(
                            "userId" to userId,
                            "transactionId" to txId,
                            "servicio" to servicioSeleccionado.nombre,
                            "vehiculo" to nombreAutoPago,
                            "monto" to servicioSeleccionado.monto,
                            "moneda" to "MXN",
                            "estado" to "COMPLETED_SANDBOX",
                            "fecha" to fechaActual,
                            "timestamp" to System.currentTimeMillis()
                        )

                        db.collection("pagos")
                            .add(reciboPago)
                            .addOnSuccessListener {
                                autoSeleccionadoParaPago?.let { auto ->
                                    db.collection("vehiculos").document(auto.id)
                                        .update(
                                            mapOf(
                                                "ultimoServicio" to "${servicioSeleccionado.nombre} ($fechaActual)",
                                                "kmProximoServicio" to (auto.kilometraje + 10000)
                                            )
                                        )
                                }

                                procesandoPago = false
                                mostrarPayPalDialog = false
                                Toast.makeText(
                                    context,
                                    "Pago aprobado ($txId). Estado del auto actualizado.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            .addOnFailureListener { e ->
                                procesandoPago = false
                                Toast.makeText(
                                    context,
                                    "Error al registrar pago: ${e.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                    },
                    enabled = !procesandoPago,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0070BA))
                ) {
                    Text(
                        text = if (procesandoPago) "PROCESANDO..." else "CONFIRMAR PAGO",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { mostrarPayPalDialog = false },
                    enabled = !procesandoPago
                ) {
                    Text("Cancelar", color = Color(0xFF9CA3AF))
                }
            }
        )
    }

    Scaffold(
        containerColor = Color(0xFF03070E),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF071223))
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CarCare",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = "Hola, $nombreUsuario",
                        fontSize = 11.sp,
                        color = Color(0xFF00C6FF),
                        maxLines = 1
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Botón de Auxilio Vial (ACTION_DIAL sin permiso CALL_PHONE)
                    OutlinedButton(
                        onClick = {
                            try {
                                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:078"))
                                context.startActivity(dialIntent)
                            } catch (_: Exception) {
                                Toast.makeText(context, "Marcador telefónico no disponible", Toast.LENGTH_SHORT).show()
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            text = "🆘 078",
                            fontSize = 11.sp,
                            color = Color(0xFFFBBF24),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Botón de Gestión de Datos / Borrado Total (Derechos ARCO)
                    OutlinedButton(
                        onClick = { mostrarGestionDatosDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            text = "🗑️ Datos",
                            fontSize = 11.sp,
                            color = Color(0xFFA5B4FC),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(
                        onClick = onNavigateBack,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            text = "Salir",
                            fontSize = 11.sp,
                            color = Color(0xFFF87171),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF071223),
                contentColor = Color.White
            ) {
                NavigationBarItem(
                    selected = tabSeleccionada == 0,
                    onClick = { tabSeleccionada = 0 },
                    icon = { Text("🚗", fontSize = 18.sp) },
                    label = { Text("Mi Garaje", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedTextColor = Color(0xFF00C6FF),
                        unselectedTextColor = Color(0xFF9CA3AF),
                        indicatorColor = Color(0xFF1E293B)
                    )
                )
                NavigationBarItem(
                    selected = tabSeleccionada == 1,
                    onClick = { tabSeleccionada = 1 },
                    icon = { Text("💳", fontSize = 18.sp) },
                    label = { Text("Servicios", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedTextColor = Color(0xFF00C6FF),
                        unselectedTextColor = Color(0xFF9CA3AF),
                        indicatorColor = Color(0xFF1E293B)
                    )
                )
                NavigationBarItem(
                    selected = tabSeleccionada == 2,
                    onClick = { tabSeleccionada = 2 },
                    icon = { Text("📍", fontSize = 18.sp) },
                    label = { Text("Talleres GPS", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedTextColor = Color(0xFF00C6FF),
                        unselectedTextColor = Color(0xFF9CA3AF),
                        indicatorColor = Color(0xFF1E293B)
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF071223), Color(0xFF03070E))
                    )
                )
        ) {
            when (tabSeleccionada) {
                // =========================================================
                // PESTAÑA 1: MI GARAJE DIGITAL Y REGISTRO DE VEHÍCULOS
                // =========================================================
                0 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Mi Garaje (${listaVehiculos.size})",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Control de kilometraje y mantenimiento",
                                    fontSize = 12.sp,
                                    color = Color(0xFFA5B4FC)
                                )
                            }

                            Button(
                                onClick = { mostrarFormulario = !mostrarFormulario },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (mostrarFormulario) Color(0xFF1E293B) else Color(0xFF0056B3)
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Text(
                                    text = if (mostrarFormulario) "Ocultar" else "+ Nuevo Auto",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        // Formulario desplegable para agregar vehículo
                        if (mostrarFormulario) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF0F172A), RoundedCornerShape(16.dp))
                                    .border(1.dp, Color(0x4400C6FF), RoundedCornerShape(16.dp))
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = "Registrar Nuevo Vehículo",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF00C6FF)
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = marca,
                                    onValueChange = { if (it.length <= 30) marca = it },
                                    label = { Text("Marca (ej. Nissan, Chevrolet)") },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = Color(0xFF00C6FF),
                                        unfocusedBorderColor = Color(0x664BA3FE),
                                        focusedLabelColor = Color(0xFF00C6FF),
                                        unfocusedLabelColor = Color(0xFF9CA3AF)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = modelo,
                                    onValueChange = { if (it.length <= 30) modelo = it },
                                    label = { Text("Modelo (ej. Versa, Onix)") },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = Color(0xFF00C6FF),
                                        unfocusedBorderColor = Color(0x664BA3FE),
                                        focusedLabelColor = Color(0xFF00C6FF),
                                        unfocusedLabelColor = Color(0xFF9CA3AF)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = anio,
                                        onValueChange = { input ->
                                            if (input.length <= 4 && input.all { it.isDigit() }) {
                                                anio = input
                                            }
                                        },
                                        label = { Text("Año") },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = Color(0xFF00C6FF),
                                            unfocusedBorderColor = Color(0x664BA3FE),
                                            focusedLabelColor = Color(0xFF00C6FF),
                                            unfocusedLabelColor = Color(0xFF9CA3AF)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )

                                    OutlinedTextField(
                                        value = placas,
                                        onValueChange = { if (it.length <= 10) placas = it.uppercase() },
                                        label = { Text("Placas") },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = Color(0xFF00C6FF),
                                            unfocusedBorderColor = Color(0x664BA3FE),
                                            focusedLabelColor = Color(0xFF00C6FF),
                                            unfocusedLabelColor = Color(0xFF9CA3AF)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = kilometraje,
                                    onValueChange = { input ->
                                        if (input.length <= 7 && input.all { it.isDigit() }) {
                                            kilometraje = input
                                        }
                                    },
                                    label = { Text("Kilometraje actual (ej. 35000)") },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = Color(0xFF00C6FF),
                                        unfocusedBorderColor = Color(0x664BA3FE),
                                        focusedLabelColor = Color(0xFF00C6FF),
                                        unfocusedLabelColor = Color(0xFF9CA3AF)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Button(
                                    onClick = {
                                        onSaveVehicle(marca, modelo, anio, placas, kilometraje) {
                                            marca = ""
                                            modelo = ""
                                            anio = ""
                                            placas = ""
                                            kilometraje = ""
                                            mostrarFormulario = false
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                                    contentPadding = PaddingValues(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                brush = Brush.horizontalGradient(
                                                    colors = listOf(Color(0xFF0056B3), Color(0xFF00C6FF))
                                                ),
                                                shape = RoundedCornerShape(24.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "GUARDAR EN MI GARAJE",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Tarjetas detalladas de cada vehículo registrado
                        if (listaVehiculos.isEmpty()) {
                            Text(
                                text = "Aún no tienes vehículos registrados. Completa el formulario superior para comenzar.",
                                fontSize = 13.sp,
                                color = Color(0xFF9CA3AF)
                            )
                        } else {
                            listaVehiculos.forEach { auto ->
                                val requiereServicio = auto.kilometraje >= auto.kmProximoServicio
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                        .background(Color(0xFF0F172A), RoundedCornerShape(14.dp))
                                        .border(
                                            1.dp,
                                            if (requiereServicio) Color(0x66FBBF24) else Color(0x4400C6FF),
                                            RoundedCornerShape(14.dp)
                                        )
                                        .padding(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${auto.marca} ${auto.modelo} (${auto.anio})",
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "Placas: ${auto.placas} • ${String.format(Locale.US, "%,d", auto.kilometraje)} km",
                                                fontSize = 13.sp,
                                                color = Color(0xFF00C6FF),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }

                                        // Botones rápidos: +5,000 km y Eliminar (con confirmación)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            TextButton(
                                                onClick = {
                                                    val nuevoKm = auto.kilometraje + 5000
                                                    db.collection("vehiculos").document(auto.id)
                                                        .update("kilometraje", nuevoKm)
                                                        .addOnSuccessListener {
                                                            Toast.makeText(
                                                                context,
                                                                "Odómetro actualizado: ${String.format(Locale.US, "%,d", nuevoKm)} km",
                                                                Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "+5,000 km",
                                                    color = Color(0xFF34D399),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }

                                            TextButton(
                                                onClick = { autoAEliminar = auto },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text("Eliminar", color = Color(0xFFF87171), fontSize = 12.sp)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Indicador inteligente de mantenimiento
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                if (requiereServicio) Color(0x26FBBF24) else Color(0x2634D399),
                                                RoundedCornerShape(8.dp)
                                            )
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = if (requiereServicio) {
                                                "⚠️ Servicio preventivo recomendado (${String.format(Locale.US, "%,d", auto.kmProximoServicio)} km)"
                                            } else {
                                                "✅ Estado óptimo • Próximo servicio: ${String.format(Locale.US, "%,d", auto.kmProximoServicio)} km"
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (requiereServicio) Color(0xFFFBBF24) else Color(0xFF34D399)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Último: ${auto.ultimoServicio}",
                                            fontSize = 11.sp,
                                            color = Color(0xFF9CA3AF),
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = {
                                                autoSeleccionadoParaPago = auto
                                                tabSeleccionada = 1
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) {
                                            Text(
                                                text = "Agendar Servicio →",
                                                fontSize = 11.sp,
                                                color = Color(0xFF00C6FF),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Módulo de Inspección Visual con Cámara
                        Button(
                            onClick = {
                                val tieneCamara = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED

                                if (tieneCamara) {
                                    takePictureLauncher.launch(null)
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(
                                text = "📸 INSPECCIÓN VISUAL / EVIDENCIA CON CÁMARA",
                                fontSize = 13.sp,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        evidenciaBitmap?.let { foto ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF0F172A), RoundedCornerShape(12.dp))
                                    .border(1.dp, Color(0x6600C6FF), RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Evidencia Fotográfica del Vehículo",
                                        color = Color(0xFF00C6FF),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    TextButton(onClick = { evidenciaBitmap = null }) {
                                        Text("Quitar", color = Color(0xFFF87171), fontSize = 12.sp)
                                    }
                                }
                                Image(
                                    bitmap = foto.asImageBitmap(),
                                    contentDescription = "Evidencia del vehículo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                        }
                    }
                }

                // =========================================================
                // PESTAÑA 2: CATÁLOGO DE SERVICIOS Y PAGOS PAYPAL SANDBOX
                // =========================================================
                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Servicios de Mantenimiento",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Selecciona tu vehículo y liquida con PayPal Sandbox",
                            fontSize = 12.sp,
                            color = Color(0xFFA5B4FC)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Selector de vehículo para aplicar el servicio
                        if (listaVehiculos.isNotEmpty()) {
                            Text(
                                text = "Vehículo a atender:",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            listaVehiculos.forEach { auto ->
                                val esElegido = auto.id == autoSeleccionadoParaPago?.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .background(
                                            if (esElegido) Color(0xFF1E3A5F) else Color(0xFF0F172A),
                                            RoundedCornerShape(10.dp)
                                        )
                                        .border(
                                            1.dp,
                                            if (esElegido) Color(0xFF00C6FF) else Color(0x334BA3FE),
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { autoSeleccionadoParaPago = auto }
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${auto.marca} ${auto.modelo} (${auto.placas})",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (esElegido) "Seleccionado ✓" else "Elegir",
                                        color = Color(0xFF00C6FF),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Tarjetas del catálogo de servicios
                        serviciosDisponibles.forEach { servicio ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .background(Color(0xFF0F172A), RoundedCornerShape(14.dp))
                                    .border(1.dp, Color(0x3300C6FF), RoundedCornerShape(14.dp))
                                    .padding(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = servicio.nombre,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "$${String.format(Locale.US, "%.2f", servicio.monto)}",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF34D399)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = servicio.descripcion,
                                    fontSize = 12.sp,
                                    color = Color(0xFF9CA3AF)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "⏱ Duración: ${servicio.tiempoEstimado}",
                                        fontSize = 11.sp,
                                        color = Color(0xFFA5B4FC)
                                    )
                                    Button(
                                        onClick = {
                                            servicioSeleccionado = servicio
                                            mostrarPayPalDialog = true
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0070BA)),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Text(
                                            text = "Pagar con PayPal",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // Comprobantes emitidos con opción de eliminación individual
                        if (listaPagos.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(20.dp))
                            Text(
                                text = "Comprobantes PayPal (${listaPagos.size})",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            listaPagos.forEach { pago ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp)
                                        .background(Color(0xFF0F172A), RoundedCornerShape(12.dp))
                                        .border(1.dp, Color(0x4434D399), RoundedCornerShape(12.dp))
                                        .padding(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = pago.servicio,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "$${String.format(Locale.US, "%.2f", pago.monto)} MXN",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF34D399)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Vehículo: ${pago.vehiculo}",
                                        fontSize = 12.sp,
                                        color = Color(0xFFA5B4FC)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "ID: ${pago.transactionId} • ${pago.fecha}",
                                            fontSize = 11.sp,
                                            color = Color(0xFF00C6FF),
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = { pagoAEliminar = pago },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Text("Eliminar", color = Color(0xFFF87171), fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // =========================================================
                // PESTAÑA 3: MAPA EN TIEMPO REAL Y TALLERES GOOGLE MAPS
                // =========================================================
                2 -> {
                    MapScreen()
                }
            }
        }
    }
}