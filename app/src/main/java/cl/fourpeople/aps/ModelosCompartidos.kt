package cl.fourpeople.aps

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

object PerfilesCompartidos {
    val iniciales = listOf(
        PerfilUsuario("c.rojas", "Camila Rojas Soto", RolUsuario.FUNCIONARIO, "CESFAM Norte", "DEMO-CAMILA", setOf("documentos.propios", "solicitudes.propias")),
        PerfilUsuario("administrativo", "Administrativo APS", RolUsuario.ADMINISTRATIVO, "CESFAM Norte", permisos = PermisosUsuario.predeterminados(RolUsuario.ADMINISTRATIVO)),
        PerfilUsuario("d.herrera", "Diego Herrera", RolUsuario.ADMIN_SISTEMA, "Nivel central", permisos = PermisosUsuario.predeterminados(RolUsuario.ADMIN_SISTEMA)),
        PerfilUsuario("rrhh", "Recursos Humanos", RolUsuario.RRHH, "Nivel central", permisos = PermisosUsuario.predeterminados(RolUsuario.RRHH)),
        PerfilUsuario("soporte.ti", "Soporte técnico", RolUsuario.TI, "Nivel central", permisos = PermisosUsuario.predeterminados(RolUsuario.TI)),
        PerfilUsuario("jefatura", "Jefatura CESFAM Norte", RolUsuario.JEFATURA, "CESFAM Norte", permisos = setOf("solicitudes.resolver", "expedientes.leer"))
    )
    val perfiles: List<PerfilUsuario> get() = DatosUsuarios.estado.usuarios
    fun buscar(usuario: String, rol: String) = perfiles.firstOrNull {
        it.usuario == usuario && AccesoCuentas.rolTexto(it.rol).equals(rol, true)
    }
}
