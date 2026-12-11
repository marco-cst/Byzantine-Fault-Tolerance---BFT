package com.kds.coordinador.dto;

import java.util.List;

/**
 * Cuerpo de {@code POST /bizantino/ronda}. Permite elegir cuantos nodos
 * bizantinos participan (0, 1 o 2) o indicar sus IDs explicitamente.
 */
public record RondaBizantinaRequest(Integer bizantinos, List<Integer> nodosBizantinos) {
}
