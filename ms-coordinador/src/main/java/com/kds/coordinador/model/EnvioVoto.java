package com.kds.coordinador.model;

/**
 * Un mensaje de voto enviado por un emisor a un destinatario concreto.
 * La matriz completa de envios permite observar la equivocacion bizantina.
 */
public record EnvioVoto(
        int emisorId,
        String emisorNombre,
        boolean bizantino,
        int destinatarioId,
        String destinatarioNombre,
        String voto) {
}
