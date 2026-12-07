package com.example.recordatoriocontextuales.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.recordatoriocontextuales.ui.state.AuthUiState

@Composable
fun CampoCorreo(valor: String, onCambio: (String) -> Unit, habilitado: Boolean, siguiente: Boolean = true) {
    OutlinedTextField(value = valor, onValueChange = onCambio,
        label = { Text("Correo electrónico") }, singleLine = true, enabled = habilitado,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email,
            imeAction = if (siguiente) ImeAction.Next else ImeAction.Done),
        modifier = Modifier.fillMaxWidth())
}

@Composable
fun CampoPassword(valor: String, onCambio: (String) -> Unit, habilitado: Boolean,
                  etiqueta: String = "Contraseña", siguiente: Boolean = false) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(value = valor, onValueChange = onCambio,
        label = { Text(etiqueta) }, singleLine = true, enabled = habilitado,
        visualTransformation = if (visible && habilitado) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password,
            imeAction = if (siguiente) ImeAction.Next else ImeAction.Done),
        trailingIcon = {
            TextButton(onClick = { visible = !visible }, enabled = habilitado) {
                Text(if (visible) "Ocultar" else "Mostrar")
            }
        }, modifier = Modifier.fillMaxWidth())
}

@Composable
fun EstadoFormularioAuth(estado: AuthUiState) {
    estado.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    estado.mensaje?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
    if (estado.procesando) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text("Procesando solicitud...")
    }
}

@Composable
fun ContenedorAuth(titulo: String, subtitulo: String, modifier: Modifier = Modifier,
                   contenido: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(titulo, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(subtitulo, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            contenido()
        }
    }
}
