package cl.fourpeople.aps

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Transaction
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

/** Fila SQLite que representa una solicitud y sus datos de revisión. */
@Entity(tableName = "solicitudes")
data class SolicitudEntity(
    @androidx.room.PrimaryKey val id: String,
    val tipo: String,
    val desde: String,
    val hasta: String,
    val jornada: String,
    val motivo: String,
    val creadaEn: String,
    val estado: String,
    val respuesta: String,
    val archivoUri: String,
    val revisadaPor: String,
    val revisadaEn: String
)

/** CRUD requerido por Room para solicitudes. */
@Dao
interface SolicitudDao {
    // Room reemplaza el conjunto completo de forma transaccional: si una inserción
    // falla, no queda la base vacía o con una restauración parcial.
    @Transaction
    suspend fun reemplazarTodas(solicitudes: List<SolicitudEntity>) {
        eliminarTodas()
        solicitudes.forEach { insertar(it) }
    }

    @Query("SELECT * FROM solicitudes ORDER BY creadaEn DESC")
    fun observarTodas(): Flow<List<SolicitudEntity>>

    @Query("SELECT * FROM solicitudes WHERE id = :id LIMIT 1")
    suspend fun buscar(id: String): SolicitudEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(solicitud: SolicitudEntity)

    @Update
    suspend fun actualizar(solicitud: SolicitudEntity)

    @Query("DELETE FROM solicitudes WHERE id = :id")
    suspend fun eliminar(id: String)

    @Query("DELETE FROM solicitudes")
    suspend fun eliminarTodas()
}

@Database(entities = [SolicitudEntity::class], version = 1, exportSchema = false)
abstract class ApsDatabase : RoomDatabase() {
    abstract fun solicitudDao(): SolicitudDao

    companion object {
        private val instancias = mutableMapOf<String, ApsDatabase>()
        fun obtener(contexto: Context): ApsDatabase = synchronized(instancias) {
            val destino = java.io.File(contexto.filesDir, "aps.sqlite")
            val antigua = contexto.getDatabasePath("aps.sqlite")
            if (!destino.exists() && antigua.exists() && contexto.filesDir == contexto.applicationContext.filesDir) {
                antigua.copyTo(destino)
                listOf("-wal", "-shm").forEach { sufijo -> java.io.File(antigua.path + sufijo).takeIf { it.exists() }?.copyTo(java.io.File(destino.path + sufijo)) }
            }
            val ruta = destino.absolutePath
            instancias.getOrPut(ruta) { Room.databaseBuilder(contexto.applicationContext, ApsDatabase::class.java, ruta).build() }
        }
    }
}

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
/**
 * Expone el estado de Room a Compose y delega las escrituras en el Repository.
 * NonCancellable permite terminar una escritura iniciada si se abandona la pantalla;
 * evita interrumpirla entre la actualización de Room y la publicación del JSON.
 */
class SolicitudesViewModel(private val contexto:Context,private val repository:SolicitudesRepository):ViewModel() {
    val solicitudes:StateFlow<List<SolicitudFuncionario>> = repository.observar().stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),DatosSolicitudes.estado.solicitudes)
    suspend fun enviar(solicitud:SolicitudFuncionario)=withContext(NonCancellable){repository.enviar(contexto,solicitud)}
    suspend fun editar(solicitud:SolicitudFuncionario)=withContext(NonCancellable){repository.editar(contexto,solicitud)}
    suspend fun eliminar(id:String)=withContext(NonCancellable){repository.eliminarPendiente(contexto,id)}
    suspend fun resolver(perfil:String,id:String,aprobar:Boolean,respuesta:String)=withContext(NonCancellable){repository.resolver(contexto,perfil,id,aprobar,respuesta)}
}
// La Factory entrega el DAO de la base de esta app; no crea repositorios en cada evento.
@Composable fun recordarSolicitudesViewModel():SolicitudesViewModel {
    val ctx=LocalContext.current.applicationContext
    return viewModel(factory=object:ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST") override fun <T:ViewModel> create(modelClass:Class<T>):T = SolicitudesViewModel(ctx,SolicitudesRepository(ApsDatabase.obtener(ctx).solicitudDao())) as T
    })
}
