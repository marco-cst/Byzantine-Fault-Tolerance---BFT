package com.kds.coordinador.model;

/**
 * Voto que un nodo receptor recibio de un emisor concreto.
 */
public record VotoRecibido(
        int emisorId,
        String emisorNombre,
        boolean bizantino,
        String voto) {
}
