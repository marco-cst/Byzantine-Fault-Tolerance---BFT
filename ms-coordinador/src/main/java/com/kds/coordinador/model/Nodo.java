package com.kds.coordinador.model;

import java.time.Instant;

/**
 * Nodo del escenario KDS que participa en la eleccion de coordinador.
 *
 * <p>Los cuatro nodos iniciales son los servicios del sistema de la Unidad 1:
 * ms-menu, ms-pedidos, ms-display-cocina y api-gateway. La prioridad del
 * algoritmo Bully se representa con el {@code id}: el nodo activo con el ID
 * mas alto es el coordinador.</p>
 */
public class Nodo {

    private final int id;
    private final String nombre;
    private final String host;
    private final int puerto;
    private final String descripcion;

    private boolean activo;
    private Instant ultimoCambioEstado;

    public Nodo(int id, String nombre, String host, int puerto, String descripcion) {
        this.id = id;
        this.nombre = nombre;
        this.host = host;
        this.puerto = puerto;
        this.descripcion = descripcion;
        this.activo = false;
        this.ultimoCambioEstado = Instant.now();
    }

    public int getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getHost() {
        return host;
    }

    public int getPuerto() {
        return puerto;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getDireccion() {
        return host + ":" + puerto;
    }

    public synchronized boolean isActivo() {
        return activo;
    }

    public synchronized Instant getUltimoCambioEstado() {
        return ultimoCambioEstado;
    }

    /**
     * Actualiza el estado del nodo. Devuelve {@code true} si el estado cambio,
     * de modo que el monitor pueda registrar la transicion una sola vez.
     */
    public synchronized boolean actualizarEstado(boolean nuevoEstado) {
        if (this.activo == nuevoEstado) {
            return false;
        }
        this.activo = nuevoEstado;
        this.ultimoCambioEstado = Instant.now();
        return true;
    }

    @Override
    public String toString() {
        return "P" + id + " (" + nombre + ")";
    }
}
