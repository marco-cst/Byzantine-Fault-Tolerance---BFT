package com.kds.coordinador.dto;

/**
 * Cuerpo de {@code POST /consenso/voto}.
 */
public record VotoRequest(Integer nodoId, String voto) {
}
