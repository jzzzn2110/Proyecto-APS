package cl.fourpeople.aps.data.local

import cl.fourpeople.aps.domain.model.BajaDocumental
import cl.fourpeople.aps.domain.model.CambioAdministrativo
import cl.fourpeople.aps.domain.model.EstadoAdministracion
import cl.fourpeople.aps.domain.model.ExpedienteLaboral
import cl.fourpeople.aps.domain.model.PropuestaExpediente
import cl.fourpeople.aps.domain.model.RevisionOficial
import java.time.LocalDateTime
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

// Convierte los datos entre objetos Kotlin y JSON para guardarlos.
object CodecAdministracion {
    private fun escribirPropuesta(p: PropuestaExpediente) = JSONObject().apply {
        put("id", p.id)
        put("datos", escribir(EstadoAdministracion(expediente = p.datos)).getJSONObject("expediente"))
        p.anterior?.let { put("anterior", escribir(EstadoAdministracion(expediente = it)).getJSONObject("expediente")) }
        put("autor", p.autor); put("fecha", p.fecha); put("estado", p.estado)
        put("revisor", p.revisor); put("revisadaEn", p.revisadaEn); put("motivo", p.motivo)
    }

    private fun leerPropuesta(p: JSONObject) = PropuestaExpediente(
        datos = leer(JSONObject().put("expediente", p.getJSONObject("datos"))).expediente,
        autor = p.getString("autor"), fecha = p.getString("fecha"),
        estado = p.getString("estado"), revisor = p.optString("revisor"),
        revisadaEn = p.optString("revisadaEn"), motivo = p.optString("motivo"),
        id = p.optString("id").ifBlank { UUID.randomUUID().toString() },
        anterior = p.optJSONObject("anterior")?.let { leer(JSONObject().put("expediente", it)).expediente }
    ).also {
        require(it.autor.isNotBlank() && it.estado in setOf("Pendiente", "Aprobada", "Rechazada"))
        LocalDateTime.parse(it.fecha)
        if (it.revisadaEn.isNotBlank()) LocalDateTime.parse(it.revisadaEn)
    }

    // Kotlin -> JSON: prepara los campos que irán al archivo.
    fun escribir(estado: EstadoAdministracion): JSONObject = JSONObject().apply {
        put("revisiones", com.google.gson.Gson().toJson(estado.revisiones))
        estado.propuestaExpediente?.let { put("propuestaExpediente", escribirPropuesta(it)) }
        put("revisionesExpediente", JSONArray().apply {
            estado.revisionesExpediente.forEach { put(escribirPropuesta(it)) }
        })
        // Guarda las bajas para conservarlas al cerrar la aplicación.
        put("bajas", JSONArray().apply { estado.bajas.forEach { baja ->
            put(JSONObject().apply {
                put("documentoId", baja.documentoId); put("responsable", baja.responsable)
                put("fecha", baja.fecha); put("motivo", baja.motivo)
            })
        } })
        put("cambios", JSONArray().apply { estado.cambios.forEach { c ->
            put(JSONObject().apply {
                put("id", c.id); put("responsable", c.responsable); put("fecha", c.fecha)
                put("entidad", c.entidad); put("accion", c.accion); put("motivo", c.motivo)
                put("antes", c.antes); put("despues", c.despues)
            })
        } })
        put("expediente", JSONObject().apply {
            val e = estado.expediente
            put("usuario", e.usuario); put("nombre", e.nombre); put("run", e.run); put("centro", e.centro)
            put("cargo", e.cargo); put("contrato", e.contrato); put("ingreso", e.ingreso)
        })
    }

    // JSON -> Kotlin: recupera los campos del archivo.
    fun leer(raiz: JSONObject?): EstadoAdministracion {
        // Si falta un campo antiguo, usa el dato inicial de demostración.
        val base = ExpedienteLaboral()
        val e = raiz?.optJSONObject("expediente") ?: return EstadoAdministracion()
        // Los datos antiguos pueden no tener bajas registradas.
        val bajasJson = raiz.optJSONArray("bajas") ?: JSONArray()
        val bajas = List(bajasJson.length()) { i ->
            val b = bajasJson.getJSONObject(i)
            BajaDocumental(b.getString("documentoId"), b.getString("responsable"), b.getString("fecha"), b.getString("motivo"))
        }
        val eventos = raiz.optJSONArray("cambios") ?: JSONArray()
        val cambios = List(eventos.length()) { i ->
            val c = eventos.getJSONObject(i)
            CambioAdministrativo(c.getString("id"), c.getString("responsable"), c.getString("fecha"),
                c.getString("entidad"), c.getString("accion"), c.getString("motivo"),
                c.getString("antes"), c.getString("despues"))
        }
        // Los archivos previos a RF12 no incluyen estos campos y siguen siendo válidos.
        val revisionesJson = raiz.optJSONArray("revisionesExpediente") ?: JSONArray()
        val revisiones = List(revisionesJson.length()) { leerPropuesta(revisionesJson.getJSONObject(it)) }
        require(revisiones.none { it.estado == "Pendiente" }) { "El historial contiene una revisión pendiente." }
        val antiguas = com.google.gson.Gson().fromJson(raiz.optString("revisiones", "[]"), Array<RevisionOficial>::class.java).toList()
        return EstadoAdministracion(revisiones = antiguas, bajas = bajas, cambios = cambios,
            propuestaExpediente = raiz.optJSONObject("propuestaExpediente")?.let(::leerPropuesta),
            revisionesExpediente = revisiones, expediente = ExpedienteLaboral(
            e.optString("nombre", base.nombre), e.optString("run", base.run),
            e.optString("centro", base.centro), e.optString("cargo", base.cargo),
            e.optString("contrato", base.contrato), e.optString("ingreso", base.ingreso), e.optString("usuario", base.usuario)))
    }
}
