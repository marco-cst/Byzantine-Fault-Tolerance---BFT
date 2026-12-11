package com.kds.coordinador.model;

import java.util.List;

/**
 * Fotografia de la comparacion BFT de la Fase 4: mismos nodos, misma decision
 * y mismo coordinador, variando solo el numero de bizantinos f y la variante
 * del ataque. No altera el estado de las rondas de la Fase 3.
 */
public record ComparacionBft(
        String decision,
        String regla,
        int totalNodos,
        Integer coordinadorId,
        String coordinadorNombre,
        String generado,
        List<EscenarioBft> escenarios,
        List<String> conclusiones,
        String recomendacion) {
}
