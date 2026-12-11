package com.kds.coordinador.model;

import java.util.List;

/**
 * Fotografia completa del consenso bizantino de la Fase 3.
 */
public record EstadoBizantino(
        String decision,
        String regla,
        long ronda,
        String estado,
        int totalNodos,
        int nodosActivos,
        int f,
        int nodosHonestos,
        int minimoRequerido,
        boolean cumpleBft,
        Integer coordinadorId,
        String coordinadorNombre,
        String variante,
        String decisionFinal,
        int votosSiCoordinador,
        int votosNoCoordinador,
        boolean consensoAlcanzado,
        String mensaje,
        String inicio,
        String cierre,
        List<NodoConsenso> nodos,
        List<EnvioVoto> envios,
        List<ObservacionNodo> observaciones,
        List<Inconsistencia> inconsistencias,
        List<String> divergencias,
        List<ResumenRonda> historial,
        List<String> bitacora) {
}
