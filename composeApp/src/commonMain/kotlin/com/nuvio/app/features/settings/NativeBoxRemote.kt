package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Parameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*

/** Pairing URL is a bearer credential. Do not persist, log, sync or follow redirects. */
internal fun boxRemoteBase(value: String): String? {
    val input = value.trim().trimEnd('/')
    val pattern = Regex("https://[A-Za-z0-9](?:[A-Za-z0-9.-]*[A-Za-z0-9])?(?::[0-9]{1,5})?/[a-zA-Z0-9_-]{10,128}")
    if (!pattern.matches(input)) return null
    val port = input.substringAfter("https://").substringBefore('/').substringAfter(':', "")
    if (port.isNotEmpty() && (port.toIntOrNull() ?: 0) !in 1..65535) return null
    return input
}

@Composable
internal fun NativeBoxRemoteRow(isTablet: Boolean) {
    var visible by remember { mutableStateOf(false) }
    SettingsGroupDivider(isTablet)
    SettingsNavigationRow(
        title = "Nuvio Box",
        description = "Control your paired TV",
        isTablet = isTablet,
        onClick = { visible = true },
    )
    if (visible) NativeBoxRemoteDialog { visible = false }
}

@Composable
private fun NativeBoxRemoteDialog(onClose: () -> Unit) {
    var address by remember { mutableStateOf("") }
    var connected by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val client = remember {
        HttpClient {
            followRedirects = false
            install(HttpTimeout) { requestTimeoutMillis = 6000 }
        }
    }
    DisposableEffect(client) { onDispose { client.close() } }
    fun request(key: String? = null) {
        val base = boxRemoteBase(address) ?: return
        if (busy) return
        busy = true
        scope.launch {
            try {
                val route = if (key == null) "state" else "key"
                val response = client.submitForm(
                    url = "$base/api/$route",
                    formParameters = Parameters.build { if (key != null) append("key", key) },
                ) { header("X-Nuvio-Remote", "1") }
                val data = Json.parseToJsonElement(response.bodyAsText()).jsonObject
                val ok = response.status.value in 200..299 && data["ok"]?.jsonPrimitive?.booleanOrNull == true
                if (key == null) connected = ok
                status = if (!ok) "Request rejected by box." else if (key == null) "Connected" else "Command accepted"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                connected = false
                status = "Connection failed. Check HTTPS and your box."
            } finally { busy = false }
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Nuvio Box") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!connected) {
                    Text("Enter the trusted HTTPS remote address, including its private pairing path.")
                    OutlinedTextField(
                        value = address, onValueChange = { address = it; status = "" },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true, enabled = !busy,
                        label = { Text("HTTPS pairing address") },
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    Button(onClick = { request() }, enabled = !busy && boxRemoteBase(address) != null) { Text("Connect") }
                } else {
                    listOf(
                        listOf("↑" to "UP"),
                        listOf("←" to "LEFT", "OK" to "OK", "→" to "RIGHT"),
                        listOf("↓" to "DOWN"),
                        listOf("Back" to "BACK", "Menu" to "MENU"),
                        listOf("Vol −" to "VOL_DOWN", "Mute" to "MUTE", "Vol +" to "VOL_UP"),
                    ).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            row.forEach { (label, key) ->
                                TextButton(onClick = { request(key) }, enabled = !busy, modifier = Modifier.weight(1f)) { Text(label) }
                            }
                        }
                    }
                    TextButton(onClick = { connected = false; address = ""; status = "" }, enabled = !busy) { Text("Disconnect") }
                }
                if (status.isNotBlank()) Text(status)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}
