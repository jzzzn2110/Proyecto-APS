package cl.fourpeople.aps.security

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import cl.fourpeople.aps.data.local.DatosAdministracion
import cl.fourpeople.aps.data.local.DatosSeguridad
import cl.fourpeople.aps.data.local.PerfilesCompartidos
import cl.fourpeople.aps.domain.model.AccesoCuentas
import cl.fourpeople.aps.domain.model.DocumentoFuncionario
import cl.fourpeople.aps.domain.model.PerfilUsuario
import cl.fourpeople.aps.domain.model.PermisosUsuario
import cl.fourpeople.aps.domain.model.RolUsuario
import cl.fourpeople.aps.domain.rules.ReglasDocumentales
import cl.fourpeople.aps.ui.screens.avisosFuncionario
import kotlinx.coroutines.sync.Mutex

object AlmacenamientoAps { val bloqueo = Mutex() }

object ControlAcceso {
    fun perfil(contexto: Context): PerfilUsuario? {
        val prefs = contexto.getSharedPreferences("sesion_local", Context.MODE_PRIVATE)
        return PerfilesCompartidos.perfiles.firstOrNull {
            it.usuario == prefs.getString("usuario", "") && AccesoCuentas.rolTexto(it.rol) == prefs.getString("rol", "")
        }
    }
    fun puede(contexto: Context, permiso: String, expediente: Boolean = false, propio: Boolean = false): Boolean {
        val datos = DatosAdministracion.estado.expediente
        val cuenta = perfil(contexto)
        if (expediente && permiso != "expedientes.leer" && cuenta?.puede("expedientes.leer") != true) return false
        return PermisosUsuario.permite(cuenta, permiso, DatosSeguridad.estado.bloqueadas,
            if (expediente || propio) datos.centro else null, if (propio) datos.usuario else null)
    }
    fun exigir(contexto: Context, permiso: String, expediente: Boolean = false, propio: Boolean = false): PerfilUsuario {
        require(puede(contexto, permiso, expediente, propio)) { "Tu cuenta no tiene permiso para esta acción o este expediente." }
        return requireNotNull(perfil(contexto))
    }
    // Comprueba centro/titular y, para categorías sensibles, la autorización de RRHH.
    // Se usa también al ejecutar la acción: ocultar un botón no basta para autorizarla.
    fun puedeVerDocumento(contexto: Context, documento: DocumentoFuncionario): Boolean {
        val cuenta = perfil(contexto) ?: return false
        val propio = cuenta.rol == RolUsuario.FUNCIONARIO
        val acceso = if (propio) puede(contexto, "documentos.propios", propio = true) else puede(contexto, "expedientes.leer", expediente = true)
        val sensible = ReglasDocumentales.esSensible(documento)
        return acceso && (!sensible || propio || (cuenta.rol == RolUsuario.RRHH && cuenta.puede("documentos.sensibles")))
    }
    fun puedeCargar(contexto: Context) = puede(contexto, "documentos.propios", propio = true) || puede(contexto, "documentos.cargar", expediente = true)
    fun avisos(contexto: Context) = avisosFuncionario().filter {
        puede(contexto, if (it.grupo == "DOCUMENTOS") "documentos.propios" else "solicitudes.propias", propio = true)
    }
}
