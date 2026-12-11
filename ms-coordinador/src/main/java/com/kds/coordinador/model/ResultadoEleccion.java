package com.kds.coordinador.model;

import java.util.List;

/**
 * Resultado de una ronda de eleccion de coordinador (algoritmo Bully).
 */
public record ResultadoEleccion(
        boolean exitosa,
        Integer coordinadorId,
        String coordinadorNombre,
        String motivo,
        long duracionMs,
        long mensajesElection,
        long mensajesOk,
        long mensajesCoordinator,
        List<String> bitacora,
        EstadoCoordinador estado) {
}
