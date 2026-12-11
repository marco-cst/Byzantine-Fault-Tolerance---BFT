package com.kds.coordinador.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Ejecuta periodicamente la comprobacion de nodos. El intervalo se puede
 * ajustar con {@code KDS_COORDINADOR_INTERVALO_MS}.
 */
@Component
public class MonitorNodos {

    private final ServicioCoordinador servicio;

    public MonitorNodos(ServicioCoordinador servicio) {
        this.servicio = servicio;
    }

    @Scheduled(
            fixedDelayString = "${kds.coordinador.intervalo-monitoreo-ms:3000}",
            initialDelayString = "${kds.coordinador.intervalo-monitoreo-ms:3000}")
    public void monitorear() {
        servicio.verificarNodos();
    }
}
