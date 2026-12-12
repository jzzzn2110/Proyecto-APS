package cl.fourpeople.aps.data.local

import android.content.Context
import android.net.Uri
import androidx.compose.material3.*
import androidx.compose.runtime.*
import cl.fourpeople.aps.domain.model.DocumentoFuncionario
import cl.fourpeople.aps.domain.model.RolUsuario
import cl.fourpeople.aps.security.AlmacenamientoAps
import cl.fourpeople.aps.security.ControlAcceso
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object DescargasDocumento {
    fun permitida(contexto: Context): Boolean {
        val propio = ControlAcceso.perfil(contexto)?.rol == RolUsuario.FUNCIONARIO
        return ControlAcceso.puede(contexto, "documentos.descargar", expediente = !propio, propio = propio) &&
            (!propio || ControlAcceso.puede(contexto, "documentos.propios", propio = true))
    }
    suspend fun exportar(contexto: Context, documento: DocumentoFuncionario, destino: Uri) {
        val evento = withContext(Dispatchers.IO) { AlmacenamientoAps.bloqueo.withLock {
            require(ControlAcceso.puedeVerDocumento(contexto, documento)) { "Sin autorización para este documento." }
            require(permitida(contexto)) { "Tu cuenta no tiene permiso para descargar este documento." }
            val actual = DatosFuncionario.documentos.firstOrNull { it.id == documento.id && DatosAdministracion.activo(it.id) }
                ?: error("El documento ya no está disponible.")
            require(ControlAcceso.puedeVerDocumento(contexto, actual)) { "Sin autorización para este expediente documental." }
            require(documento in listOf(actual) + actual.historial) { "El documento cambió. Vuelve a abrirlo." }
            val direccion = Uri.parse(documento.archivoUri)
            require(direccion.scheme == "file") { "El documento no tiene archivo adjunto." }
            val archivo = File(requireNotNull(direccion.path)).canonicalFile
            require(archivo.parentFile == File(contexto.filesDir, "documentos").canonicalFile && archivo.isFile) { "No se encontró el archivo adjunto." }
            val salida = contexto.contentResolver.openOutputStream(destino, "wt") ?: error("No se pudo abrir el destino.")
            salida.use { out -> archivo.inputStream().use { it.copyTo(out) } }
            AuditoriaLocal.evento(contexto, documento.id, documento.nombre, "Descargó", documento.categoria, "Versión ${documento.version}")
        } }
        try { AuditoriaLocal.registrar(contexto, evento) }
        catch (e: Exception) { throw java.io.IOException("El archivo se exportó, pero no se pudo registrar la descarga en auditoría.", e) }
    }
}
