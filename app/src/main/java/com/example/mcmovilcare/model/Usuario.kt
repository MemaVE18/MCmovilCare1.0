package com.example.mcmovilcare.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class Rol { CLIENTE, TECNICO, ADMIN, SUPERVISOR }

@Entity(tableName = "usuario")
data class Usuario(
        @PrimaryKey
        val id: String,
        val nombre: String,
        val correo: String,
        val rol: Rol,
        val password: String = "1234"
)