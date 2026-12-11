package com.kds.coordinador.service;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

import org.springframework.stereotype.Component;

import com.kds.coordinador.config.NodosProperties;
import com.kds.coordinador.model.Nodo;

/**
 * Comprueba la disponibilidad de un nodo abriendo una conexion TCP al puerto
 * donde escucha su proceso. No requiere autenticacion ni actuator, por lo que
 * funciona igual para los cuatro servicios del KDS.
 */
@Component
public class ComprobadorTcpNodo implements ComprobadorNodo {

    private final NodosProperties propiedades;

    public ComprobadorTcpNodo(NodosProperties propiedades) {
        this.propiedades = propiedades;
    }

    @Override
    public boolean estaActivo(Nodo nodo) {
        int timeout = propiedades.getTimeoutConexionMs();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(nodo.getHost(), nodo.getPuerto()), timeout);
            return true;
        } catch (IOException ex) {
            return false;
        }
    }
}
