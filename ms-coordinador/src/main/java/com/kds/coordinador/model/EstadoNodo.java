package com.kds.coordinador.model;

/**
 * Vista inmutable del estado de un nodo para la API y el panel web.
 */
public record EstadoNodo(
        int id,
        String nombre,
        String host,
        int puerto,
        String descripcion,
        boolean activo,
        String rol,
        String estado,
        String ultimoCambioEstado,
        boolean esCoordinador) {
}
