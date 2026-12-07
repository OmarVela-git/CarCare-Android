package com.example.carcare

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PrivacyScreen(
    onAvisoAceptado: () -> Unit
) {
    var isAccepted by remember { mutableStateOf(false) }

    // Fondo degradado azul noche profundo y negro (Premium)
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
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Logotipo de CarCare (Carga la imagen desde drawable)
            Image(
                painter = painterResource(id = R.drawable.logo_carcare),
                contentDescription = "Logo CarCare",
                modifier = Modifier
                    .height(120.dp)
                    .fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Subtexto / Eslogan
            Text(
                text = "TU VEHÍCULO, SIEMPRE EN BUENAS MANOS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFA5B4FC), // Azul/plateado claro
                letterSpacing = 1.5.sp
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Indicador de progreso
            Text(
                text = "Paso 2 de 3 • Consentimiento",
                fontSize = 12.sp,
                color = Color.Gray
            )

            // Título
            Text(
                text = "Aviso de Privacidad",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Tarjeta de privacidad "Glassmorphic" con borde iluminado
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(
                        color = Color(0x1AFFFFFF), // Blanco muy translúcido
                        shape = RoundedCornerShape(16.dp)
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0x334BA3FE), Color(0x11000000))
                        ),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Para ofrecerte el servicio de CarCare, recopilaremos datos como el modelo, marca y placas de tus vehículos, así como tu historial de gastos y fotografías de reparaciones o facturas. Toda esta información y los archivos multimedia se almacenan de forma local en la memoria y base de datos (SQLite) de tu propio dispositivo. No compartimos tus datos con terceros ni con talleres externos.",
                        fontSize = 14.sp,
                        color = Color(0xFFD1D5DB), // Gris claro para lectura premium
                        lineHeight = 22.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Casilla de verificación (Checkbox)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Checkbox(
                    checked = isAccepted,
                    onCheckedChange = { isAccepted = it },
                    colors = CheckboxDefaults.colors(
                        checkedColor = Color(0xFF007BFF), // Azul premium
                        uncheckedColor = Color.Gray,
                        checkmarkColor = Color.White
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "He leído y acepto el aviso de privacidad y el uso local de mis datos.",
                    fontSize = 12.sp,
                    color = Color(0xFF9CA3AF)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Botón continuar con degradado de color (Cian-Azul)
            Button(
                onClick = { if (isAccepted) onAvisoAceptado() },
                enabled = isAccepted,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent, // Se usa el fondo del Box para el degradado
                    disabledContainerColor = Color(0x33007BFF)
                ),
                contentPadding = PaddingValues(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = if (isAccepted) {
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFF0056B3), Color(0xFF00C6FF))
                                )
                            } else {
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0x330056B3), Color(0x3300C6FF))
                                )
                            },
                            shape = RoundedCornerShape(25.dp) // Totalmente redondeado
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "CONTINUAR",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isAccepted) Color.White else Color.Gray
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}