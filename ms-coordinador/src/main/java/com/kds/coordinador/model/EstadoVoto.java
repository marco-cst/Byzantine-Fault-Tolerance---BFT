package com.kds.coordinador.model;

/**
 * Voto registrado por el coordinador para un nodo.
 */
public record EstadoVoto(
        int nodoId,
        String nodoNombre,
        boolean activo,
        String voto,
        boolean emitido,
        String fecha) {
}
