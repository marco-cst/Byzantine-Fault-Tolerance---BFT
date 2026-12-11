package com.kds.coordinador.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuracion del escenario de coordinacion.
 *
 * <p>Los hosts y puertos tienen valores por defecto para ejecutar el modulo
 * fuera de Docker (puertos publicados por Compose). Dentro de Compose se
 * sobreescriben con los nombres DNS internos de los servicios.</p>
 */
@ConfigurationProperties(prefix = "kds.coordinador")
public class NodosProperties {

    private long intervaloMonitoreoMs = 3000;
    private int timeoutConexionMs = 1000;
    private int maximoBitacora = 250;
    private List<NodoConfig> nodos = new ArrayList<>();

    public long getIntervaloMonitoreoMs() {
        return intervaloMonitoreoMs;
    }

    public void setIntervaloMonitoreoMs(long intervaloMonitoreoMs) {
        this.intervaloMonitoreoMs = intervaloMonitoreoMs;
    }

    public int getTimeoutConexionMs() {
        return timeoutConexionMs;
    }

    public void setTimeoutConexionMs(int timeoutConexionMs) {
        this.timeoutConexionMs = timeoutConexionMs;
    }

    public int getMaximoBitacora() {
        return maximoBitacora;
    }

    public void setMaximoBitacora(int maximoBitacora) {
        this.maximoBitacora = maximoBitacora;
    }

    public List<NodoConfig> getNodos() {
        return nodos;
    }

    public void setNodos(List<NodoConfig> nodos) {
        this.nodos = nodos;
    }

    public static class NodoConfig {

        private int id;
        private String nombre;
        private String host;
        private int puerto;
        private String descripcion;

        public int getId() {
            return id;
        }

        public void setId(int id) {
            this.id = id;
        }

        public String getNombre() {
            return nombre;
        }

        public void setNombre(String nombre) {
            this.nombre = nombre;
        }

        public String getHost() {
            return host;
        }

        public void setHost(String host) {
            this.host = host;
        }

        public int getPuerto() {
            return puerto;
        }

        public void setPuerto(int puerto) {
            this.puerto = puerto;
        }

        public String getDescripcion() {
            return descripcion;
        }

        public void setDescripcion(String descripcion) {
            this.descripcion = descripcion;
        }
    }
}
