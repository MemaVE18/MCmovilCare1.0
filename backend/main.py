from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from typing import Optional
import sqlite3
import uuid

app = FastAPI(title="MCmovilCare Microservices API", version="1.0.0")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)

DB_PATH = "mcmovilcare_backend.db"


def get_conn():
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    return conn


def init_db():
    conn = get_conn()
    cur = conn.cursor()
    cur.execute(
        """
        CREATE TABLE IF NOT EXISTS usuarios (
                                                id TEXT PRIMARY KEY,
                                                nombre TEXT NOT NULL,
                                                correo TEXT UNIQUE NOT NULL,
                                                rol TEXT NOT NULL,
                                                password TEXT NOT NULL
        )
        """
    )
    cur.execute(
        """
        CREATE TABLE IF NOT EXISTS ordenes (
                                               id TEXT PRIMARY KEY,
                                               equipoModelo TEXT NOT NULL,
                                               numeroSerie TEXT NOT NULL,
                                               estado TEXT NOT NULL,
                                               diagnostico TEXT,
                                               cotizacionMonto REAL,
                                               requiereAutorizacion INTEGER NOT NULL DEFAULT 0,
                                               fechaIngreso TEXT NOT NULL,
                                               garantia TEXT,
                                               proximaMantencion TEXT,
                                               evidencia TEXT
        )
        """
    )

    if cur.execute("SELECT COUNT(*) FROM usuarios").fetchone()[0] == 0:
        cur.executemany(
            "INSERT INTO usuarios (id, nombre, correo, rol, password) VALUES (?, ?, ?, ?, ?)",
            [
                ("1", "Administrador", "admin@duoc.cl", "ADMIN", "1234"),
                ("2", "Tecnico Taller", "tecnico@duoc.cl", "TECNICO", "1234"),
                ("3", "Cliente Demo", "cliente@duoc.cl", "CLIENTE", "1234"),
                ("4", "Supervisor Calidad", "supervisor@duoc.cl", "SUPERVISOR", "1234"),
            ],
        )

    if cur.execute("SELECT COUNT(*) FROM ordenes").fetchone()[0] == 0:
        cur.executemany(
            """
            INSERT INTO ordenes (
                id, equipoModelo, numeroSerie, estado, diagnostico,
                cotizacionMonto, requiereAutorizacion, fechaIngreso,
                garantia, proximaMantencion, evidencia
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            [
                ("1", "Samsung Galaxy S22", "SN123", "En diagnostico", None, None, 0, "10-10-2026", "Garantia 90 dias vigente", "15-04-2027", "Equipo ingresado sin danos adicionales en carcasa"),
                ("2", "MacBook Pro M1", "SN456", "Pend. autorizacion", "Pantalla rota", 150000.0, 1, "12-10-2026", "Garantia 90 dias vigente", "15-04-2027", "Equipo ingresado sin danos adicionales en carcasa"),
                ("3", "iPhone 13", "SN789", "Listo", "Cambio de bateria", 45000.0, 0, "15-10-2026", "Garantia 90 dias vigente", "15-04-2027", "Equipo ingresado sin danos adicionales en carcasa"),
            ],
        )

    conn.commit()
    conn.close()


init_db()


class UsuarioSchema(BaseModel):
    id: Optional[str] = None
    nombre: str
    correo: str
    rol: str
    password: str = "1234"


class OrdenTrabajoSchema(BaseModel):
    id: Optional[str] = None
    equipoModelo: str
    numeroSerie: str
    estado: str
    diagnostico: Optional[str] = None
    cotizacionMonto: Optional[float] = None
    requiereAutorizacion: bool = False
    fechaIngreso: str
    garantia: Optional[str] = "Garantia 90 dias vigente"
    proximaMantencion: Optional[str] = "15-04-2027"
    evidencia: Optional[str] = "Equipo ingresado sin danos adicionales en carcasa"


@app.get("/usuarios")
def obtener_usuarios():
    conn = get_conn()
    rows = conn.execute("SELECT * FROM usuarios").fetchall()
    conn.close()
    return [dict(r) for r in rows]


@app.post("/usuarios")
def crear_usuario(usuario: UsuarioSchema):
    uid = usuario.id or str(uuid.uuid4())[:6]
    correo = usuario.correo.strip().lower()
    conn = get_conn()
    try:
        conn.execute(
            "INSERT OR REPLACE INTO usuarios (id, nombre, correo, rol, password) VALUES (?, ?, ?, ?, ?)",
            (uid, usuario.nombre.strip(), correo, usuario.rol.upper(), usuario.password),
        )
        conn.commit()
    finally:
        conn.close()
    return {**usuario.model_dump(), "id": uid, "correo": correo, "rol": usuario.rol.upper()}


@app.put("/usuarios/{id}")
def actualizar_usuario(id: str, usuario: UsuarioSchema):
    correo = usuario.correo.strip().lower()
    conn = get_conn()
    cur = conn.execute(
        "UPDATE usuarios SET nombre = ?, correo = ?, rol = ?, password = ? WHERE id = ?",
        (usuario.nombre.strip(), correo, usuario.rol.upper(), usuario.password, id),
    )
    conn.commit()
    conn.close()
    if cur.rowcount == 0:
        raise HTTPException(status_code=404, detail="Usuario no encontrado")
    return {**usuario.model_dump(), "id": id, "correo": correo, "rol": usuario.rol.upper()}


@app.delete("/usuarios/{id}")
def eliminar_usuario(id: str):
    conn = get_conn()
    cur = conn.execute("DELETE FROM usuarios WHERE id = ?", (id,))
    conn.commit()
    conn.close()
    if cur.rowcount == 0:
        raise HTTPException(status_code=404, detail="Usuario no encontrado")
    return {"deleted": id}


@app.get("/ordenes")
def obtener_ordenes():
    conn = get_conn()
    rows = conn.execute("SELECT * FROM ordenes").fetchall()
    conn.close()
    result = []
    for r in rows:
        item = dict(r)
        item["requiereAutorizacion"] = bool(item["requiereAutorizacion"])
        result.append(item)
    return result


@app.post("/ordenes")
def crear_orden(orden: OrdenTrabajoSchema):
    oid = orden.id or str(uuid.uuid4())[:6]
    conn = get_conn()
    conn.execute(
        """
        INSERT OR REPLACE INTO ordenes (
            id, equipoModelo, numeroSerie, estado, diagnostico,
            cotizacionMonto, requiereAutorizacion, fechaIngreso,
            garantia, proximaMantencion, evidencia
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """,
        (
            oid,
            orden.equipoModelo,
            orden.numeroSerie,
            orden.estado,
            orden.diagnostico,
            orden.cotizacionMonto,
            int(orden.requiereAutorizacion),
            orden.fechaIngreso,
            orden.garantia,
            orden.proximaMantencion,
            orden.evidencia,
        ),
    )
    conn.commit()
    conn.close()
    return {**orden.model_dump(), "id": oid}


@app.put("/ordenes/{id}")
def actualizar_orden(id: str, orden: OrdenTrabajoSchema):
    conn = get_conn()
    cur = conn.execute(
        """
        UPDATE ordenes SET
                           equipoModelo = ?, numeroSerie = ?, estado = ?, diagnostico = ?,
                           cotizacionMonto = ?, requiereAutorizacion = ?, fechaIngreso = ?,
                           garantia = ?, proximaMantencion = ?, evidencia = ?
        WHERE id = ?
        """,
        (
            orden.equipoModelo,
            orden.numeroSerie,
            orden.estado,
            orden.diagnostico,
            orden.cotizacionMonto,
            int(orden.requiereAutorizacion),
            orden.fechaIngreso,
            orden.garantia,
            orden.proximaMantencion,
            orden.evidencia,
            id,
        ),
    )
    conn.commit()
    conn.close()
    if cur.rowcount == 0:
        raise HTTPException(status_code=404, detail="Orden no encontrada")
    return {**orden.model_dump(), "id": id}


@app.delete("/ordenes/{id}")
def eliminar_orden(id: str):
    conn = get_conn()
    cur = conn.execute("DELETE FROM ordenes WHERE id = ?", (id,))
    conn.commit()
    conn.close()
    if cur.rowcount == 0:
        raise HTTPException(status_code=404, detail="Orden no encontrada")
    return {"deleted": id}