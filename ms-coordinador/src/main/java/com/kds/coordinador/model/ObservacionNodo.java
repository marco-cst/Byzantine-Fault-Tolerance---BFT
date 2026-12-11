package com.kds.coordinador.model;

import java.util.List;

/**
 * Conteo que un nodo receptor obtiene a partir de los votos que recibio.
 * Cada nodo puede llegar a una decision distinta si los emisores mienten.
 */
public record ObservacionNodo(
        int nodoId,
        String nodoNombre,
        boolean bizantino,
        boolean esCoordinador,
        int votosSi,
        int votosNo,
        String resultado,
        boolean coincideConCoordinador,
        List<VotoRecibido> recibidos) {
}
