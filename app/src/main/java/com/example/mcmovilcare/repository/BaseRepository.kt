package com.example.mcmovilcare.repository

open class BaseRepository {
    protected suspend fun <T> ejecutarSeguro(accion: suspend () -> T): Result<T> {
        return try {
            Result.success(accion())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}