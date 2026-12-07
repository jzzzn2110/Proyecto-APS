package cl.fourpeople.aps.ui.viewmodel

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.fourpeople.aps.data.local.ApsDatabase
import cl.fourpeople.aps.data.repository.SolicitudesRepository

// La Factory entrega el DAO de la base de esta app; no crea repositorios en cada evento.
@Composable fun recordarSolicitudesViewModel():SolicitudesViewModel {
    val ctx=LocalContext.current.applicationContext
    return viewModel(factory=object:ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST") override fun <T:ViewModel> create(modelClass:Class<T>):T = SolicitudesViewModel(ctx,SolicitudesRepository(ApsDatabase.obtener(ctx).solicitudDao())) as T
    })
}
