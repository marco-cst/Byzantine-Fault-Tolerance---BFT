package com.kds.coordinador.model;

import java.util.List;

/**
 * Resultado de un escenario BFT para una variante de ataque concreta.
 *
 * <p>Se calcula de forma pura, sin ejecutar una ronda real ni modificar el
 * historial. La Fase 4 compara estas variantes para f=0, f=1 y f=2.</p>
 */
public record ResultadoVariante(
        int f,
        String variante,
        List<String> nodosBizantinos,
        String coordinadorNombre,
        Integer coordinadorId,
        String decisionCoordinador,
        int votosSiCoordinador,
        int votosNoCoordinador,
        boolean consensoAlcanzado,
        String veredicto,
        int inconsistencias,
        int divergencias,
        List<ObservacionNodo> observaciones,
        List<Inconsistencia> detalleInconsistencias,
        List<String> detalleDivergencias,
        List<String> resultadosHonestos,
        List<EnvioVoto> envios) {
}
