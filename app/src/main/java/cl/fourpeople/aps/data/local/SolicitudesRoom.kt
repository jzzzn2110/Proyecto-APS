package cl.fourpeople.aps.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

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
