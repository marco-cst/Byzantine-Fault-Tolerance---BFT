package com.kds.coordinador.model;

import java.util.List;

/**
 * Escenario BFT para un valor de f (0, 1 o 2).
 *
 * <p>Agrupa las variantes A y B y resume si ambas alcanzan consenso. El
 * veredicto global exige acuerdo en las dos variantes, de modo que una
 * coincidencia casual en una sola ronda no se confunda con tolerancia real.</p>
 */
public record EscenarioBft(
        int f,
        List<String> nodosBizantinos,
        int nodosHonestos,
        int minimoRequerido,
        boolean cumpleBft,
        boolean consensoEnTodasLasVariantes,
        String veredicto,
        String explicacion,
        List<ResultadoVariante> variantes) {
}
