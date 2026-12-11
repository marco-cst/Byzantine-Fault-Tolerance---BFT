package com.kds.coordinador.model;

import java.util.List;

/**
 * Nodo que participa en la ronda bizantina, con su rol y el plan de votos
 * que difundira al resto de nodos.
 */
public record NodoConsenso(
        int id,
        String nombre,
        String descripcion,
        boolean activo,
        boolean esCoordinador,
        boolean bizantino,
        String rol,
        String votoHonesto,
        List<String> enviaSiA,
        List<String> enviaNoA) {
}
