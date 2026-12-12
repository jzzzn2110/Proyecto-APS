package cl.fourpeople.aps.ui.components

import androidx.compose.runtime.*
import cl.fourpeople.aps.data.local.AuditoriaLocal
import cl.fourpeople.aps.domain.model.DocumentoFuncionario
import kotlinx.coroutines.CancellationException

@Composable
fun RegistrarConsulta(documento: DocumentoFuncionario) {
    val contexto = androidx.compose.ui.platform.LocalContext.current.applicationContext
    var error by remember(documento.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(documento.id, documento.version) {
        try {
            AuditoriaLocal.registrar(contexto, AuditoriaLocal.evento(contexto, documento.id,
                documento.nombre, "Vio", documento.categoria, "Versión ${documento.version}"))
        } catch (e: CancellationException) { throw e
        } catch (_: Exception) { error = "No se pudo registrar la consulta en auditoría." }
    }
    error?.let { androidx.compose.material3.Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
}
