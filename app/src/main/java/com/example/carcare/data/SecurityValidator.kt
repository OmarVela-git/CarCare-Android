package com.example.carcare.data

import android.util.Patterns

data class ValidationResult(
    val isValid: Boolean,
    val errorMessage: String = ""
)

object SecurityValidator {

    private val maliciousPatterns = listOf(
        Regex("(?i)<script.*?>"),
        Regex("(?i)</script>"),
        Regex("(?i)(union\\s+select|select\\s+\\*|drop\\s+table|insert\\s+into|delete\\s+from|update\\s+.*set)"),
        Regex("(?i)('(\\s)*or(\\s)*'1'='1|--|;--|/\\*|\\*/)"),
        Regex("(\\x24where|\\x24ne|\\x24gt|\\x24lt|\\x24regex)"),
        Regex("(?i)javascript:")
    )

    fun containsMaliciousPayload(input: String): Boolean {
        return maliciousPatterns.any { it.containsMatchIn(input) }
    }

    fun sanitizeInput(input: String): String {
        return input.trim()
            .replace("<", "")
            .replace(">", "")
            .replace("\"", "")
            .replace("'", "")
            .replace(";", "")
    }

    fun validateVehicle(
        marca: String,
        modelo: String,
        anio: String,
        placas: String,
        kilometraje: String
    ): ValidationResult {
        val inputs = listOf(marca, modelo, anio, placas, kilometraje)

        if (inputs.any { it.isBlank() }) {
            return ValidationResult(false, "Todos los campos son obligatorios.")
        }

        if (inputs.any { containsMaliciousPayload(it) }) {
            return ValidationResult(false, "⚠️ Alerta de seguridad: se detectaron caracteres o código no permitido.")
        }

        val marcaClean = marca.trim()
        val modeloClean = modelo.trim()
        val anioClean = anio.trim()
        val placasClean = placas.trim().uppercase()
        val kmClean = kilometraje.trim()

        if (marcaClean.length !in 2..30 || !marcaClean.matches(Regex("^[a-zA-Z0-9áéíóúÁÉÍÓÚñÑ\\s-]+\$"))) {
            return ValidationResult(false, "Marca inválida (solo letras/números, máximo 30 caracteres).")
        }

        if (modeloClean.length !in 1..30 || !modeloClean.matches(Regex("^[a-zA-Z0-9áéíóúÁÉÍÓÚñÑ\\s-]+\$"))) {
            return ValidationResult(false, "Modelo inválido (solo letras/números, máximo 30 caracteres).")
        }

        val anioInt = anioClean.toIntOrNull()
        if (anioInt == null || anioInt !in 1950..2027) {
            return ValidationResult(false, "Año inválido. Ingresa un año real entre 1950 y 2027.")
        }

        if (!placasClean.matches(Regex("^[A-Z0-9-]{5,10}\$"))) {
            return ValidationResult(false, "Placas inválidas (5 a 10 caracteres alfanuméricos o guiones).")
        }

        val kmInt = kmClean.toIntOrNull()
        if (kmInt == null || kmInt !in 0..1500000) {
            return ValidationResult(false, "Kilometraje inválido (ingresa un valor numérico entre 0 y 1,500,000 km).")
        }

        return ValidationResult(true)
    }

    fun validateCredentials(email: String, password: String): ValidationResult {
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty() || password.isEmpty()) {
            return ValidationResult(false, "Llena todos los campos.")
        }
        if (containsMaliciousPayload(cleanEmail) || containsMaliciousPayload(password)) {
            return ValidationResult(false, "⚠️ Alerta de seguridad: entrada maliciosa bloqueada.")
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            return ValidationResult(false, "Formato de correo electrónico inválido.")
        }
        if (password.length < 6 || password.length > 64) {
            return ValidationResult(false, "La contraseña debe tener entre 6 y 64 caracteres.")
        }
        return ValidationResult(true)
    }
}