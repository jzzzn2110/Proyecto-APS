package cl.fourpeople.aps.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import cl.fourpeople.aps.data.local.DescargasDocumento
import cl.fourpeople.aps.domain.model.DocumentoFuncionario
import cl.fourpeople.aps.security.ControlAcceso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun DescargarDocumento(documento: DocumentoFuncionario) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    if (!DescargasDocumento.permitida(contexto) || !ControlAcceso.puedeVerDocumento(contexto, documento) || documento.archivoUri.isBlank()) return
    var mensaje by remember { mutableStateOf<String?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    var pendiente by rememberSaveable { mutableStateOf<String?>(null) }
    val tipo = if (documento.archivoUri.endsWith(".pdf", true)) "application/pdf" else "application/octet-stream"
    val selector = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(tipo)) { uri ->
        val clave = pendiente; pendiente = null
        if (uri != null && clave == "${documento.id}:${documento.version}") {
            ocupado = true
            alcance.launch {
                try { DescargasDocumento.exportar(contexto, documento, uri); mensaje = "Documento descargado."
                } catch (e: CancellationException) { throw e
                } catch (e: Exception) { mensaje = e.message ?: "No se pudo descargar."
                } finally { ocupado = false }
            }
        }
    }
    OutlinedButton(onClick = {
        pendiente = "${documento.id}:${documento.version}"
        try { selector.launch(documento.nombre + "." + Uri.parse(documento.archivoUri).lastPathSegment.orEmpty().substringAfterLast('.', "bin")) }
        catch (_: Exception) { pendiente = null; mensaje = "No se pudo abrir el selector de destino." }
    }, enabled = !ocupado && pendiente == null) { Text("Descargar documento") }
    mensaje?.let { Text(it) }
}
