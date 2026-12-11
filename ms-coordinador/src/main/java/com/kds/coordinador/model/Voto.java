package com.kds.coordinador.model;

/**
 * Voto que emite un nodo en la ronda de consenso simple (Fase 2).
 */
public enum Voto {
    SI,
    NO;

    public static Voto desdeTexto(String texto) {
        if (texto == null) {
            throw new IllegalArgumentException("El voto es obligatorio");
        }
        try {
            return Voto.valueOf(texto.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Voto no válido: use SI o NO");
        }
    }
}
