package cl.fourpeople.aps.data.repository

import android.content.Context
import androidx.room.Room
import cl.fourpeople.aps.data.local.AuditoriaLocal
import cl.fourpeople.aps.data.local.DatosSolicitudes
import cl.fourpeople.aps.data.local.SolicitudDao
import cl.fourpeople.aps.data.local.SolicitudEntity
import cl.fourpeople.aps.domain.model.AccesoCuentas
import cl.fourpeople.aps.domain.model.RolUsuario
import cl.fourpeople.aps.domain.rules.EstadoSolicitud
import cl.fourpeople.aps.domain.rules.JornadaSolicitud
import cl.fourpeople.aps.domain.rules.ReglasSolicitudes
import cl.fourpeople.aps.domain.rules.SolicitudFuncionario
import cl.fourpeople.aps.domain.rules.TipoSolicitud
import cl.fourpeople.aps.security.AlmacenamientoAps
import cl.fourpeople.aps.security.ControlAcceso
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock

/** Traduce entre el modelo de pantalla y la entidad persistida en SQLite. */
private fun SolicitudEntity.aModelo() = SolicitudFuncionario(
    id, TipoSolicitud.valueOf(tipo), desde, hasta, JornadaSolicitud.valueOf(jornada),
    motivo, creadaEn, EstadoSolicitud.valueOf(estado), respuesta, archivoUri, revisadaPor, revisadaEn
)

private fun SolicitudFuncionario.aEntidad() = SolicitudEntity(
    id, tipo.name, desde, hasta, jornada.name, motivo, creadaEn, estado.name,
    respuesta, archivoUri, revisadaPor, revisadaEn
)

/**
 * Coordina permisos, reglas y persistencia de las solicitudes.
 * Room alimenta la lista observable; el JSON conserva el formato de respaldo existente.
 * El bloqueo compartido evita que dos acciones publiquen estados incompatibles.
 * Si falla el guardado del JSON, cada operación intenta revertir su cambio en Room.
 */
class SolicitudesRepository(private val dao: SolicitudDao) {
    // La pantalla recibe modelos de dominio; las entidades SQLite quedan en esta capa.
    fun observar(): Flow<List<SolicitudFuncionario>> = dao.observarTodas().map { lista -> lista.map { it.aModelo() } }
    suspend fun listar(): List<SolicitudFuncionario> = observar().first()
    suspend fun insertar(solicitud: SolicitudFuncionario) = dao.insertar(solicitud.aEntidad())
    suspend fun actualizar(solicitud: SolicitudFuncionario) = dao.actualizar(solicitud.aEntidad())
    suspend fun eliminar(id: String) = dao.eliminar(id)
    suspend fun reemplazar(solicitudes: List<SolicitudFuncionario>) = dao.reemplazarTodas(solicitudes.map { it.aEntidad() })
    // Una solicitud nueva debe pertenecer al flujo propio, tener un ID nuevo y estar
    // en revisión. Solo se publica el resultado después de validar y persistir.
    suspend fun enviar(contexto: Context, solicitud: SolicitudFuncionario) = AlmacenamientoAps.bloqueo.withLock {
        ControlAcceso.exigir(contexto,"solicitudes.propias",propio=true)
        val previo=DatosSolicitudes.estado
        require(solicitud.estado==EstadoSolicitud.EN_REVISION && previo.solicitudes.none {it.id==solicitud.id}) {"La solicitud ya existe o no está en revisión."}
        ReglasSolicitudes.validar(solicitud,previo.solicitudes)
        insertar(solicitud)
        try { DatosSolicitudes.publicar(contexto,previo.copy(solicitudes=listOf(solicitud)+previo.solicitudes,
            auditoria=previo.auditoria+AuditoriaLocal.evento(contexto,solicitud.id,solicitud.tipo.texto,"Solicitó"))) }
        catch(e:Exception){eliminar(solicitud.id);throw e}
    }
    // El funcionario modifica fechas/motivo, pero no puede alterar la resolución,
    // el tipo, el adjunto ni la identidad de la solicitud que ya estaba guardada.
    suspend fun editar(contexto: Context, nueva: SolicitudFuncionario) = AlmacenamientoAps.bloqueo.withLock {
        ControlAcceso.exigir(contexto,"solicitudes.propias",propio=true)
        val previo=DatosSolicitudes.estado; val original=previo.solicitudes.firstOrNull {it.id==nueva.id} ?: error("La solicitud no existe.")
        require(original.estado==EstadoSolicitud.EN_REVISION && nueva.estado==original.estado) {"Solo puedes editar solicitudes en revisión."}
        require(nueva.tipo==original.tipo && nueva.creadaEn==original.creadaEn && nueva.archivoUri==original.archivoUri && nueva.respuesta==original.respuesta && nueva.revisadaPor==original.revisadaPor && nueva.revisadaEn==original.revisadaEn) {"No puedes alterar los datos de revisión."}
        ReglasSolicitudes.validar(nueva,previo.solicitudes.filterNot {it.id==nueva.id})
        actualizar(nueva)
        try { DatosSolicitudes.publicar(contexto,previo.copy(solicitudes=previo.solicitudes.map {if(it.id==nueva.id)nueva else it},
            auditoria=previo.auditoria+AuditoriaLocal.evento(contexto,nueva.id,nueva.tipo.texto,"Editó solicitud",detalle=nueva.motivo))) }
        catch(e:Exception){actualizar(original);throw e}
    }
    // Las solicitudes resueltas se conservan. La eliminación de una pendiente
    // también se registra en auditoría y se revierte en Room si falla su publicación.
    suspend fun eliminarPendiente(contexto:Context,id:String) = AlmacenamientoAps.bloqueo.withLock {
        ControlAcceso.exigir(contexto,"solicitudes.propias",propio=true)
        val previo=DatosSolicitudes.estado;val original=previo.solicitudes.firstOrNull {it.id==id} ?: error("La solicitud no existe.")
        require(original.estado==EstadoSolicitud.EN_REVISION) {"No puedes eliminar una solicitud resuelta."}
        eliminar(id)
        try { DatosSolicitudes.publicar(contexto,previo.copy(solicitudes=previo.solicitudes.filterNot {it.id==id},
            auditoria=previo.auditoria+AuditoriaLocal.evento(contexto,id,original.tipo.texto,"Eliminó solicitud"))) }
        catch(e:Exception){insertar(original);throw e}
    }
    // Solo Jefatura o RRHH autorizados para este expediente pueden resolver.
    // Se conserva quién revisó, cuándo y qué respuesta dio.
    suspend fun resolver(contexto:Context,perfil:String,id:String,aprobar:Boolean,respuesta:String) = AlmacenamientoAps.bloqueo.withLock {
        val actor=ControlAcceso.exigir(contexto,"solicitudes.resolver",expediente=true)
        require(AccesoCuentas.rolTexto(actor.rol)==perfil && actor.rol in setOf(RolUsuario.JEFATURA,RolUsuario.RRHH)) {"Se requiere Jefatura o RR. HH."}
        require(respuesta.trim().length in 10..500) {"La respuesta debe tener entre 10 y 500 caracteres."}
        val previo=DatosSolicitudes.estado; val original=previo.solicitudes.firstOrNull {it.id==id} ?: error("La solicitud no existe.")
        require(original.estado==EstadoSolicitud.EN_REVISION) {"La solicitud ya fue resuelta."}
        val nueva=original.copy(estado=if(aprobar)EstadoSolicitud.APROBADA else EstadoSolicitud.RECHAZADA,respuesta=respuesta.trim(),
            revisadaPor=actor.usuario,revisadaEn=java.time.LocalDateTime.now().toString())
        actualizar(nueva)
        try { DatosSolicitudes.publicar(contexto,previo.copy(solicitudes=previo.solicitudes.map {if(it.id==id)nueva else it},
            auditoria=previo.auditoria+AuditoriaLocal.evento(contexto,id,original.tipo.texto,if(aprobar)"Aprobó solicitud" else "Rechazó solicitud",detalle=respuesta.trim()))) }
        catch(e:Exception){actualizar(original);throw e}
    }
}
