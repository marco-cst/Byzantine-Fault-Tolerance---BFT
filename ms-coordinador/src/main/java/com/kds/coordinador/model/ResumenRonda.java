package com.kds.coordinador.model;

import java.util.List;

/**
 * Resumen compacto de una ronda para el historial y la comparacion de fases.
 */
public record ResumenRonda(
        long ronda,
        String variante,
        int f,
        List<String> nodosBizantinos,
        String coordinador,
        String decisionCoordinador,
        int votosSiCoordinador,
        int votosNoCoordinador,
        boolean consensoAlcanzado,
        int inconsistencias,
        int divergencias,
        String fecha) {
}
