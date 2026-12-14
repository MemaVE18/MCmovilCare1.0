package com.example.mcmovilcare.data.remote

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

data class IndicadorValor(
    val codigo: String = "",
    val nombre: String = "",
    val valor: Double = 0.0,
    val fecha: String = ""
)

data class MindicadorResponse(
    val uf: IndicadorValor? = null,
    val dolar: IndicadorValor? = null
)

interface ExternalApiService {
    @GET("api")
    suspend fun obtenerIndicadores(): MindicadorResponse
}

object ExternalRetrofitClient {
    private const val BASE_URL = "https://mindicador.cl/"

    @Volatile
    private var overrideService: ExternalApiService? = null

    private val defaultService: ExternalApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ExternalApiService::class.java)
    }

    val service: ExternalApiService
        get() = overrideService ?: defaultService

    fun setServiceForTesting(mock: ExternalApiService?) {
        overrideService = mock
    }
}