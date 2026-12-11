package com.kds.coordinador.service;

import com.kds.coordinador.model.Nodo;

/**
 * Abstraccion de la comprobacion de disponibilidad de un nodo.
 * Permite sustituir la comprobacion TCP real por una simulada en pruebas.
 */
@FunctionalInterface
public interface ComprobadorNodo {

    boolean estaActivo(Nodo nodo);
}
