package com.example.mcmovilcare.model

abstract class AccionOrden(val nombreAccion: String) {
    abstract fun ejecutar(orden: OrdenTrabajo): OrdenTrabajo

    open fun resumen(): String = "Acción aplicada: $nombreAccion"
}

class AprobarPresupuestoAccion : AccionOrden("Aprobar presupuesto") {
    override fun ejecutar(orden: OrdenTrabajo): OrdenTrabajo =
        orden.copy(estado = "Aprobado", requiereAutorizacion = false)
}

class RechazarPresupuestoAccion : AccionOrden("Rechazar presupuesto") {
    override fun ejecutar(orden: OrdenTrabajo): OrdenTrabajo =
        orden.copy(estado = "Rechazado", requiereAutorizacion = false)
}

class FinalizarReparacionAccion : AccionOrden("Finalizar reparación") {
    override fun ejecutar(orden: OrdenTrabajo): OrdenTrabajo =
        orden.copy(estado = "Listo", requiereAutorizacion = false)
}

class AuditarGarantiaAccion(
    private val nuevaGarantia: String,
    private val notaAuditoria: String
) : AccionOrden("Auditoría de garantía") {
    override fun ejecutar(orden: OrdenTrabajo): OrdenTrabajo =
        orden.copy(
            garantia = nuevaGarantia.trim(),
            evidencia = "${orden.evidencia.orEmpty()} | Auditoría: ${notaAuditoria.trim()}".trim(' ', '|')
        )

    override fun resumen(): String = "Auditoría aplicada: $nuevaGarantia"
}