package cl.fourpeople.aps.data.remote

import retrofit2.http.GET

interface DocumentosApiService { @GET("documentos") suspend fun documentos(): List<DocumentoRemotoDto> }
