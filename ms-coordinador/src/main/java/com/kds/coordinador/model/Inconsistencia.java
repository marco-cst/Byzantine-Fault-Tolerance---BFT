package com.kds.coordinador.model;

import java.util.List;

/**
 * Inconsistencia detectada: un nodo bizantino envio votos distintos a
 * destinatarios distintos dentro de la misma ronda.
 */
public record Inconsistencia(
        int nodoId,
        String nodoNombre,
        String descripcion,
        List<String> destinatariosSi,
        List<String> destinatariosNo) {
}
