package com.kds.coordinador.model;

import java.util.List;

/**
 * Estado completo de la ronda de consenso simple (Fase 2).
 */
public record EstadoConsenso(
        String decision,
        long ronda,
        String estado,
        String resultado,
        String mensaje,
        Integer coordinadorId,
        String coordinadorNombre,
        int totalNodos,
        int nodosActivos,
        int votosRecibidos,
        int votosSi,
        int votosNo,
        int votosPendientes,
        String regla,
        String inicio,
        String cierre,
        List<EstadoVoto> votos,
        List<String> bitacora) {
}
