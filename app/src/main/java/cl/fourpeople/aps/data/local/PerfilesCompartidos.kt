package cl.fourpeople.aps.data.local

import cl.fourpeople.aps.domain.model.AccesoCuentas
import cl.fourpeople.aps.domain.model.PerfilUsuario
import cl.fourpeople.aps.domain.model.PermisosUsuario
import cl.fourpeople.aps.domain.model.RolUsuario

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
