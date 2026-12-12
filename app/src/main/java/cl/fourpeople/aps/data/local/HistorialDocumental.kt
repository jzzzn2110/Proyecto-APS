package cl.fourpeople.aps.data.local
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import cl.fourpeople.aps.domain.model.AccesoCuentas
import cl.fourpeople.aps.domain.model.DocumentoFuncionario
import cl.fourpeople.aps.domain.model.EstadoAdministracion
import cl.fourpeople.aps.domain.model.EstadoDocumento
import cl.fourpeople.aps.domain.rules.CambioDocumento
import cl.fourpeople.aps.domain.rules.DiferenciaDocumental
import cl.fourpeople.aps.domain.rules.ReglasDocumentales
import cl.fourpeople.aps.security.ControlAcceso
import java.time.LocalDateTime
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

// Este historial registra cambios del documento; las consultas quedan en AuditoriaLocal.
object HistorialDocumental {
    var cambios by mutableStateOf<List<CambioDocumento>>(emptyList())
        internal set

    fun generar(
        contexto: Context,
        documentos: List<DocumentoFuncionario>,
        administracion: EstadoAdministracion
    ): List<CambioDocumento> {
        val anteriores = DatosFuncionario.documentos.associateBy { it.id }
        val actor = ControlAcceso.perfil(contexto)
        return documentos.mapNotNull { nuevo ->
            val anterior = anteriores[nuevo.id]
            val baja = administracion.bajas.firstOrNull { candidata ->
                candidata.documentoId == nuevo.id &&
                    DatosAdministracion.estado.bajas.none { it.documentoId == candidata.documentoId }
            }
            val diferencias = ReglasDocumentales.diferencias(anterior, nuevo) +
                if (baja == null) emptyList()
                else listOf(DiferenciaDocumental("Disponibilidad", "Activo", "Baja lógica"))

            if (diferencias.isEmpty()) return@mapNotNull null
            val registro = administracion.cambios.lastOrNull { candidato ->
                candidato.entidad == nuevo.id &&
                    DatosAdministracion.estado.cambios.none { it.id == candidato.id }
            }
            val accion = when {
                baja != null -> "Baja documental"
                anterior == null -> "Carga"
                anterior.estado != nuevo.estado && nuevo.estado == EstadoDocumento.APROBADO -> "Aprobación"
                nuevo.estado == EstadoDocumento.RECHAZADO -> "Rechazo"
                else -> "Modificación"
            }
            CambioDocumento(
                id = UUID.randomUUID().toString(),
                documentoId = nuevo.id,
                nombre = nuevo.nombre,
                autor = actor?.usuario ?: "sistema",
                rol = actor?.let { AccesoCuentas.rolTexto(it.rol) } ?: "Sistema",
                fecha = LocalDateTime.now().toString(),
                accion = accion,
                motivo = registro?.motivo ?: baja?.motivo ?: "Cambio documental registrado",
                versionAnterior = anterior?.version,
                versionNueva = nuevo.version,
                diferencias = diferencias
            )
        }
    }

    fun escribir(cambios: List<CambioDocumento>) = JSONArray().apply {
        cambios.forEach { cambio ->
            put(JSONObject().apply {
                put("id", cambio.id)
                put("documentoId", cambio.documentoId)
                put("nombre", cambio.nombre)
                put("autor", cambio.autor)
                put("rol", cambio.rol)
                put("fecha", cambio.fecha)
                put("accion", cambio.accion)
                put("motivo", cambio.motivo)
                put("versionAnterior", cambio.versionAnterior ?: JSONObject.NULL)
                put("versionNueva", cambio.versionNueva)
                put("diferencias", JSONArray().apply {
                    cambio.diferencias.forEach { diferencia ->
                        put(JSONObject().put("campo", diferencia.campo)
                            .put("antes", diferencia.antes).put("despues", diferencia.despues))
                    }
                })
            })
        }
    }

    fun leer(datos: JSONArray?): List<CambioDocumento> {
        if (datos == null) return emptyList() // Compatibilidad con los archivos anteriores.
        return List(datos.length()) { indice ->
            val cambio = datos.getJSONObject(indice)
            val diferencias = cambio.getJSONArray("diferencias")
            CambioDocumento(
                id = cambio.getString("id"),
                documentoId = cambio.getString("documentoId"),
                nombre = cambio.getString("nombre"),
                autor = cambio.getString("autor"),
                rol = cambio.getString("rol"),
                fecha = cambio.getString("fecha"),
                accion = cambio.getString("accion"),
                motivo = cambio.getString("motivo"),
                versionAnterior = if (cambio.isNull("versionAnterior")) null else cambio.getInt("versionAnterior"),
                versionNueva = cambio.getInt("versionNueva"),
                diferencias = List(diferencias.length()) { posicion ->
                    val diferencia = diferencias.getJSONObject(posicion)
                    DiferenciaDocumental(diferencia.getString("campo"),
                        diferencia.getString("antes"), diferencia.getString("despues"))
                }
            ).also {
                LocalDateTime.parse(it.fecha)
                require(it.id.isNotBlank() && it.documentoId.isNotBlank() && it.versionNueva > 0)
            }
        }
    }
}
