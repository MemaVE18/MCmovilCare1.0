package com.example.mcmovilcare.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun PerfilDialog(
    nombreActual: String,
    correoActual: String,
    rolActual: String,
    onDismiss: () -> Unit,
    onGuardar: (nuevoNombre: String, nuevaPassword: String) -> Unit
) {
    var nombre by remember { mutableStateOf(nombreActual) }
    var nuevaPassword by remember { mutableStateOf("") }
    var errorNombre by remember { mutableStateOf<String?>(null) }
    var errorPass by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Mi Perfil", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text("$correoActual • $rolActual", style = MaterialTheme.typography.bodySmall)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = {
                        nombre = it
                        errorNombre = if (it.isBlank()) "El nombre no puede estar vacío" else null
                    },
                    label = { Text("Nombre completo") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    trailingIcon = {
                        if (errorNombre != null) Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    isError = errorNombre != null,
                    supportingText = errorNombre?.let { { Text(it) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = nuevaPassword,
                    onValueChange = {
                        nuevaPassword = it
                        errorPass = if (it.isNotEmpty() && it.length < 4) "Mínimo 4 caracteres" else null
                    },
                    label = { Text("Nueva contraseña (opcional)") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        if (errorPass != null) Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    isError = errorPass != null,
                    supportingText = errorPass?.let { { Text(it) } },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val errN = if (nombre.isBlank()) "El nombre no puede estar vacío" else null
                    val errP = if (nuevaPassword.isNotEmpty() && nuevaPassword.length < 4) "Mínimo 4 caracteres" else null
                    errorNombre = errN
                    errorPass = errP
                    if (errN == null && errP == null) {
                        onGuardar(nombre.trim(), nuevaPassword)
                    }
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Guardar cambios")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}