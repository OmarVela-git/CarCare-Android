package com.example.carcare

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.carcare.data.SecurityValidator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest

@Composable
fun RegisterScreen(
    onRegisterSuccess: () -> Unit,
    onBackToLogin: () -> Unit
) {
    var nombre by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF071223), Color(0xFF03070E))
                )
            )
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Logotipo de CarCare
            Image(
                painter = painterResource(id = R.drawable.logo_carcare),
                contentDescription = "Logo CarCare",
                modifier = Modifier
                    .height(110.dp)
                    .fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "TU VEHÍCULO, SIEMPRE EN BUENAS MANOS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFA5B4FC),
                letterSpacing = 1.5.sp
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Paso 3 de 3 • Registro",
                fontSize = 12.sp,
                color = Color.Gray
            )

            Text(
                text = "Crear Cuenta",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Campo Nombre (máximo 50 caracteres)
            OutlinedTextField(
                value = nombre,
                onValueChange = { if (it.length <= 50) nombre = it },
                label = { Text("Nombre Completo") },
                singleLine = true,
                enabled = !isLoading,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF00C6FF),
                    unfocusedBorderColor = Color(0x664BA3FE),
                    focusedLabelColor = Color(0xFF00C6FF),
                    unfocusedLabelColor = Color(0xFF9CA3AF),
                    cursorColor = Color(0xFF00C6FF)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Campo Correo Electrónico (máximo 100 caracteres)
            OutlinedTextField(
                value = email,
                onValueChange = { if (it.length <= 100) email = it },
                label = { Text("Correo Electrónico") },
                singleLine = true,
                enabled = !isLoading,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF00C6FF),
                    unfocusedBorderColor = Color(0x664BA3FE),
                    focusedLabelColor = Color(0xFF00C6FF),
                    unfocusedLabelColor = Color(0xFF9CA3AF),
                    cursorColor = Color(0xFF00C6FF)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Campo Contraseña (mínimo 6, máximo 64 caracteres)
            OutlinedTextField(
                value = password,
                onValueChange = { if (it.length <= 64) password = it },
                label = { Text("Contraseña (mínimo 6 caracteres)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                enabled = !isLoading,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF00C6FF),
                    unfocusedBorderColor = Color(0x664BA3FE),
                    focusedLabelColor = Color(0xFF00C6FF),
                    unfocusedLabelColor = Color(0xFF9CA3AF),
                    cursorColor = Color(0xFF00C6FF)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Botón Completar Registro blindado con SecurityValidator y Firebase
            Button(
                onClick = {
                    if (isLoading) return@Button

                    val nombreClean = nombre.trim()

                    // 1. Validación estricta del nombre contra inyección y caracteres inválidos
                    if (nombreClean.isEmpty()) {
                        Toast.makeText(context, "Ingresa tu nombre completo.", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (SecurityValidator.containsMaliciousPayload(nombreClean)) {
                        Toast.makeText(
                            context,
                            "⚠️ Alerta de seguridad: entrada maliciosa bloqueada.",
                            Toast.LENGTH_LONG
                        ).show()
                        return@Button
                    }
                    if (!nombreClean.matches(Regex("^[a-zA-ZáéíóúÁÉÍÓÚñÑ\\s]{2,50}$"))) {
                        Toast.makeText(
                            context,
                            "Nombre inválido (solo letras y espacios, 2 a 50 caracteres).",
                            Toast.LENGTH_LONG
                        ).show()
                        return@Button
                    }

                    // 2. Validación de correo y contraseña
                    val credValidation = SecurityValidator.validateCredentials(email, password)
                    if (!credValidation.isValid) {
                        Toast.makeText(context, credValidation.errorMessage, Toast.LENGTH_LONG).show()
                        return@Button
                    }

                    // 3. Creación de cuenta real en Firebase y guardado del nombre sanitizado
                    isLoading = true
                    val auth = FirebaseAuth.getInstance()
                    auth.createUserWithEmailAndPassword(email.trim(), password)
                        .addOnCompleteListener { task ->
                            if (task.isSuccessful) {
                                val profileUpdates = UserProfileChangeRequest.Builder()
                                    .setDisplayName(SecurityValidator.sanitizeInput(nombreClean))
                                    .build()

                                auth.currentUser?.updateProfile(profileUpdates)
                                    ?.addOnCompleteListener {
                                        isLoading = false
                                        Toast.makeText(context, "¡Cuenta creada con éxito!", Toast.LENGTH_SHORT).show()
                                        onRegisterSuccess()
                                    }
                            } else {
                                isLoading = false
                                Toast.makeText(
                                    context,
                                    "Error al registrar: ${task.exception?.localizedMessage ?: "verifica tus datos"}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFF0056B3), Color(0xFF00C6FF))
                            ),
                            shape = RoundedCornerShape(25.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isLoading) "CREANDO CUENTA..." else "COMPLETAR REGISTRO",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(
                onClick = onBackToLogin,
                enabled = !isLoading
            ) {
                Text(
                    text = "¿Ya tienes cuenta? Inicia sesión",
                    color = Color(0xFF00C6FF),
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}