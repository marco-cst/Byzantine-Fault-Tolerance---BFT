package com.kds.coordinador.controller;

import java.util.List;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.kds.coordinador.model.EstadoCoordinador;
import com.kds.coordinador.model.EstadoNodo;
import com.kds.coordinador.model.ResultadoEleccion;
import com.kds.coordinador.service.ServicioCoordinador;

/**
 * API usada por el panel web y por las capturas del informe.
 */
@RestController
@RequestMapping("/coordinador")
@CrossOrigin(origins = "*")
public class CoordinadorController {

    private final ServicioCoordinador servicio;

    public CoordinadorController(ServicioCoordinador servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/estado")
    public EstadoCoordinador estado() {
        return servicio.estado();
    }

    @GetMapping("/nodos")
    public List<EstadoNodo> nodos() {
        return servicio.estadoNodos();
    }

    @GetMapping("/bitacora")
    public List<String> bitacora() {
        return servicio.bitacora();
    }

    @PostMapping("/eleccion")
    public ResultadoEleccion elegir(@RequestParam(required = false) Integer detectorId) {
        return servicio.elegir(detectorId, "Solicitud manual desde el panel o la API");
    }
}
