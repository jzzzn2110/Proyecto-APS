package cl.fourpeople.aps.domain.model

/** Contratos comunes para que cada pantalla consulte el mismo usuario y centro. */
// RRHH revisa antecedentes; ADMIN_SISTEMA administra cuentas; TI gestiona incidentes.
// Separarlos evita otorgar acceso documental por el solo hecho de administrar la app.
enum class RolUsuario { FUNCIONARIO, ADMINISTRATIVO, JEFATURA, RRHH, ADMIN_SISTEMA, TI }

data class PerfilUsuario(
    val usuario: String,
    val nombre: String,
    val rol: RolUsuario,
    val centro: String,
    val run: String? = null,
    val permisos: Set<String> = emptySet(),
    val correo: String = "$usuario@demo.invalid",
    val activa: Boolean = true
) {
    fun puede(permiso: String) = permiso in permisos
}
