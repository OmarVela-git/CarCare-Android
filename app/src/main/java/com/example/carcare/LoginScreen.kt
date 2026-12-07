package com.example.carcare

import android.util.Patterns
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit
) {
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
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_carcare),
                contentDescription = "Logo CarCare",
                modifier = Modifier
                    .height(130.dp)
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

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "Iniciar Sesión",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(20.dp))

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

            OutlinedTextField(
                value = password,
                onValueChange = { if (it.length <= 64) password = it },
                label = { Text("Contraseña") },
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

            // Recuperación de contraseña real vía Firebase Auth
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TextButton(
                    onClick = {
                        val cleanEmail = email.trim()
                        if (cleanEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                            Toast.makeText(
                                context,
                                "Escribe tu correo arriba para enviarte el enlace de recuperación.",
                                Toast.LENGTH_LONG
                            ).show()
                            return@TextButton
                        }
                        if (SecurityValidator.containsMaliciousPayload(cleanEmail)) {
                            Toast.makeText(context, "⚠️ Entrada no permitida.", Toast.LENGTH_SHORT).show()
                            return@TextButton
                        }
                        FirebaseAuth.getInstance().sendPasswordResetEmail(cleanEmail)
                            .addOnCompleteListener {
                                Toast.makeText(
                                    context,
                                    "Si el correo está registrado, recibirás un enlace para restablecer tu clave.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                    },
                    enabled = !isLoading
                ) {
                    Text(
                        text = "¿Olvidaste tu contraseña?",
                        color = Color(0xFF9CA3AF),
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (isLoading) return@Button

                    val validation = SecurityValidator.validateCredentials(email, password)
                    if (!validation.isValid) {
                        Toast.makeText(context, validation.errorMessage, Toast.LENGTH_LONG).show()
                        return@Button
                    }

                    isLoading = true
                    FirebaseAuth.getInstance()
                        .signInWithEmailAndPassword(email.trim(), password)
                        .addOnCompleteListener { task ->
                            isLoading = false
                            if (task.isSuccessful) {
                                onLoginSuccess()
                            } else {
                                Toast.makeText(
                                    context,
                                    "Acceso denegado: correo o contraseña incorrectos.",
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
                        text = if (isLoading) "VERIFICANDO..." else "INICIAR SESIÓN",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(
                onClick = onNavigateToRegister,
                enabled = !isLoading
            ) {
                Text(
                    text = "¿No tienes cuenta? Regístrate aquí",
                    color = Color(0xFF00C6FF),
                    fontSize = 14.sp
                )
            }
        }
    }
}