package com.example.carcare

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.carcare.data.SecurityValidator
import com.example.carcare.ui.theme.CarCareTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CarCareTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    val auth = FirebaseAuth.getInstance()

                    val startDestination = if (auth.currentUser != null) "add_vehicle" else "login"

                    NavHost(
                        navController = navController,
                        startDestination = startDestination
                    ) {
                        // 1. Pantalla de Ingreso (Login)
                        composable("login") {
                            val context = LocalContext.current
                            LoginScreen(
                                onLoginSuccess = {
                                    Toast.makeText(context, "¡Inicio de sesión verificado!", Toast.LENGTH_SHORT).show()
                                    navController.navigate("add_vehicle") {
                                        popUpTo("login") { inclusive = true }
                                    }
                                },
                                onNavigateToRegister = {
                                    navController.navigate("privacy")
                                }
                            )
                        }

                        // 2. Pantalla de Aviso de Privacidad y Consentimiento
                        composable("privacy") {
                            PrivacyScreen(
                                onAvisoAceptado = {
                                    navController.navigate("register")
                                }
                            )
                        }

                        // 3. Pantalla de Registro de Usuario
                        // 3. Pantalla de Registro de Usuario
                        composable("register") {
                            val context = LocalContext.current
                            RegisterScreen(
                                onRegisterSuccess = {
                                    auth.signOut()
                                    Toast.makeText(context, "¡Cuenta registrada! Ahora inicia sesión.", Toast.LENGTH_SHORT).show()
                                    navController.navigate("login") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                },
                                onBackToLogin = {
                                    navController.navigate("login") {
                                        popUpTo("login") { inclusive = true }
                                    }
                                }
                            )
                        }

                        // 4. Panel Principal (Garaje, Servicios PayPal y Talleres GPS)
                        composable("add_vehicle") {
                            val context = LocalContext.current
                            val currentUser = auth.currentUser

                            if (currentUser == null) {
                                LaunchedEffect(Unit) {
                                    navController.navigate("login") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                                return@composable
                            }

                            AddVehicleScreen(
                                userId = currentUser.uid,
                                onSaveVehicle = { marca, modelo, anio, placas, kilometraje, onClearFields ->
                                    val validation = SecurityValidator.validateVehicle(
                                        marca, modelo, anio, placas, kilometraje
                                    )
                                    if (!validation.isValid) {
                                        Toast.makeText(context, validation.errorMessage, Toast.LENGTH_LONG).show()
                                        return@AddVehicleScreen
                                    }

                                    val kmActual = kilometraje.trim().toInt()
                                    // Si el auto tiene más de 50,000 km sin registro previo, marca servicio próximo inmediato
                                    val kmProximo = if (kmActual >= 50000) kmActual else kmActual + 10000

                                    val vehiculo = hashMapOf(
                                        "userId" to currentUser.uid,
                                        "marca" to SecurityValidator.sanitizeInput(marca),
                                        "modelo" to SecurityValidator.sanitizeInput(modelo),
                                        "anio" to anio.trim(),
                                        "placas" to SecurityValidator.sanitizeInput(placas).uppercase(),
                                        "kilometraje" to kmActual,
                                        "kmProximoServicio" to kmProximo,
                                        "ultimoServicio" to "Sin servicios registrados",
                                        "timestamp" to System.currentTimeMillis()
                                    )

                                    val db = FirebaseFirestore.getInstance()
                                    db.collection("vehiculos")
                                        .add(vehiculo)
                                        .addOnSuccessListener {
                                            Toast.makeText(
                                                context,
                                                "¡Vehículo registrado en tu garaje!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            onClearFields()
                                        }
                                        .addOnFailureListener { e ->
                                            Toast.makeText(
                                                context,
                                                "Error de permisos o red: ${e.message}",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                },
                                onNavigateBack = {
                                    auth.signOut()
                                    Toast.makeText(context, "Sesión cerrada de forma segura", Toast.LENGTH_SHORT).show()
                                    navController.navigate("login") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                },
                                onNavigateToMap = {
                                    navController.navigate("map")
                                }
                            )
                        }

                        // 5. Ruta directa opcional al Mapa
                        composable("map") {
                            val currentUser = auth.currentUser
                            if (currentUser == null) {
                                LaunchedEffect(Unit) {
                                    navController.navigate("login") { popUpTo(0) { inclusive = true } }
                                }
                                return@composable
                            }
                            MapScreen()
                        }
                    }
                }
            }
        }
    }
}