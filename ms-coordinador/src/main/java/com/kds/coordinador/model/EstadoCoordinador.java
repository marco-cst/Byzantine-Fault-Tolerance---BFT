package com.kds.coordinador.model;

import java.util.List;

/**
 * Fotografia del escenario que consume el panel web y el informe.
 */
public record EstadoCoordinador(
        boolean hayCoordinador,
        Integer coordinadorId,
        String coordinadorNombre,
        String coordinadorEstado,
        int nodosActivos,
        int totalNodos,
        String ultimaEleccion,
        long duracionUltimaEleccionMs,
        long eleccionesRealizadas,
        long mensajesElection,
        long mensajesOk,
        long mensajesCoordinator,
        List<EstadoNodo> nodos,
        List<String> bitacora) {
}
