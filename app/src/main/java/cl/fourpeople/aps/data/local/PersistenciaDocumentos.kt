package cl.fourpeople.aps.data.local

import android.content.Context
import android.util.AtomicFile
import cl.fourpeople.aps.domain.model.DocumentoFuncionario
import cl.fourpeople.aps.domain.model.EstadoAdministracion
import cl.fourpeople.aps.domain.model.EstadoDocumento
import cl.fourpeople.aps.domain.model.EventoAuditoria
import cl.fourpeople.aps.security.AlmacenamientoAps
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// guardado: conserva documentos y expediente en el teléfono.
object PersistenciaDocumentos {
    // Una lectura o escritura a la vez.
    private val bloqueo get() = AlmacenamientoAps.bloqueo
    // Archivo privado de la app. No cambia al editar los textos de pantalla.
    private fun archivo(c: Context) = AtomicFile(File(c.filesDir, "expediente_funcionario.json"))

    // Prepara un documento, su versión y sus versiones anteriores.
    private fun escribir(d: DocumentoFuncionario): JSONObject = JSONObject().apply {
        put("id", d.id); put("nombre", d.nombre); put("categoria", d.categoria)
        put("fecha", d.fecha); put("estado", d.estado.name); put("vencimiento", d.vencimiento)
        put("motivoRechazo", d.motivoRechazo); put("archivoUri", d.archivoUri)
        put("horas", d.horas ?: JSONObject.NULL); put("version", d.version)
        put("historial", JSONArray().apply {
            d.historial.forEach { put(escribir(it.copy(historial = emptyList()))) }
        })
    }

    // Recupera un documento. Los archivos antiguos empiezan en versión 1.
    private fun leer(d: JSONObject, conHistorial: Boolean = true): DocumentoFuncionario {
        val historia = d.optJSONArray("historial") ?: JSONArray()
        return DocumentoFuncionario(
            id = d.getString("id"), nombre = d.getString("nombre"),
            categoria = d.getString("categoria"), fecha = d.getString("fecha"),
            estado = EstadoDocumento.valueOf(d.getString("estado")),
            vencimiento = d.optString("vencimiento", ""), motivoRechazo = d.optString("motivoRechazo", ""),
            archivoUri = d.optString("archivoUri", ""),
            horas = if (d.isNull("horas")) null else d.getInt("horas"),
            version = d.optInt("version", 1),
            historial = if (!conHistorial) emptyList() else List(historia.length()) { leer(historia.getJSONObject(it), false) }
        ).also { require(it.id.isNotBlank() && it.version > 0) }
    }

    // Se llama al iniciar la app para recuperar los datos guardados.
    suspend fun cargar(contexto: Context, iniciales: List<DocumentoFuncionario>): List<DocumentoFuncionario> {
        // Lee en segundo plano para no bloquear la pantalla.
        val resultado = withContext(Dispatchers.IO) {
            bloqueo.withLock {
                val almacenamiento = archivo(contexto)
                val entrada = try { almacenamiento.openRead() } catch (e: FileNotFoundException) {
                    if (almacenamiento.baseFile.exists()) throw e
                    // Primera ejecución: usa los documentos de demostración.
                    AuditoriaLocal.eventosDocumentales = emptyList()
                    HistorialDocumental.cambios = emptyList()
                    return@withLock iniciales.toList() to EstadoAdministracion()
                }
                try {
                    val raiz = JSONObject(entrada.bufferedReader(Charsets.UTF_8).use { it.readText() })
                    // Comprueba que el archivo tenga un formato conocido.
                    require(raiz.getInt("formato") == 1)
                    val datos = raiz.getJSONArray("documentos")
                    val lista = List(datos.length()) { leer(datos.getJSONObject(it)) }
                    require(lista.map { it.id }.distinct().size == lista.size)
                    AuditoriaLocal.eventosDocumentales = AuditoriaLocal.leer(raiz.optJSONArray("auditoria"))
                    HistorialDocumental.cambios = HistorialDocumental.leer(raiz.optJSONArray("historialDocumental"))
                    lista to CodecAdministracion.leer(raiz.optJSONObject("administracion"))
                } catch (e: Exception) {
                    throw IOException("No se pudo leer el expediente. Los datos se conservaron.", e)
                }
            }
        }
        // Comparte con las pantallas los antecedentes recuperados.
        DatosAdministracion.estado = resultado.second
        return resultado.first
    }

    // Guarda todos los documentos y los antecedentes laborales juntos.
    suspend fun guardar(contexto: Context, documentos: List<DocumentoFuncionario>,
                        administracion: EstadoAdministracion = DatosAdministracion.estado) {
        // Toma una copia de la lista antes de pasar al guardado en segundo plano.
        val copia = documentos.toList()
        withContext(Dispatchers.IO) {
            bloqueo.withLock {
                val eventos = AuditoriaLocal.eventosDocumentales + AuditoriaLocal.cambios(contexto, copia, administracion)
                val cambios = HistorialDocumental.cambios + HistorialDocumental.generar(contexto, copia, administracion)
                val contenido = JSONObject().apply {
                    put("formato", 1)
                    put("documentos", JSONArray().apply { copia.forEach { put(escribir(it)) } })
                    put("administracion", CodecAdministracion.escribir(administracion))
                    put("historialDocumental", HistorialDocumental.escribir(cambios))
                    put("auditoria", AuditoriaLocal.escribir(eventos))
                }.toString().toByteArray(Charsets.UTF_8)
                val almacenamiento = archivo(contexto)
                // AtomicFile conserva la copia anterior si falla la escritura.
                val salida = almacenamiento.startWrite()
                try {
                    salida.write(contenido)
                    // Confirma el archivo nuevo cuando terminó de escribirse.
                    almacenamiento.finishWrite(salida)
                    AuditoriaLocal.eventosDocumentales = eventos
                    HistorialDocumental.cambios = cambios
                } catch (e: Exception) {
                    // Si falla, recupera la copia anterior y muestra el error.
                    almacenamiento.failWrite(salida)
                    throw IOException("No se pudo guardar el expediente.", e)
                }
            }
        }
    }
    internal fun validarRespaldo(raiz: JSONObject) {
        HistorialDocumental.leer(raiz.optJSONArray("historialDocumental"))
        require(raiz.getInt("formato") == 1)
        val datos = raiz.getJSONArray("documentos")
        val lista = List(datos.length()) { leer(datos.getJSONObject(it)) }
        require(lista.map { it.id }.distinct().size == lista.size)
        CodecAdministracion.leer(raiz.optJSONObject("administracion"))
        AuditoriaLocal.leer(raiz.optJSONArray("auditoria"))
    }

    suspend fun registrarAuditoria(contexto: Context, evento: EventoAuditoria) {
        withContext(Dispatchers.IO) {
            bloqueo.withLock {
                val almacenamiento = archivo(contexto)
                val raiz = almacenamiento.openRead().bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
                val eventos = AuditoriaLocal.leer(raiz.optJSONArray("auditoria")) + evento
                raiz.put("auditoria", AuditoriaLocal.escribir(eventos))
                val salida = almacenamiento.startWrite()
                try {
                    salida.write(raiz.toString().toByteArray(Charsets.UTF_8))
                    almacenamiento.finishWrite(salida)
                    AuditoriaLocal.eventosDocumentales = eventos
                } catch (e: Exception) {
                    almacenamiento.failWrite(salida)
                    throw IOException("No se pudo registrar la auditoría.", e)
                }
            }
        }
    }

}
