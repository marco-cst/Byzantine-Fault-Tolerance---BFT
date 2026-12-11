package com.kds.coordinador.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kds.coordinador.dto.RondaBizantinaRequest;
import com.kds.coordinador.model.ComparacionBft;
import com.kds.coordinador.model.EstadoBizantino;
import com.kds.coordinador.service.ServicioConsensoBizantino;

/**
 * API del consenso bizantino (Fase 3) y de la comparacion BFT (Fase 4).
 * Permite ejecutar rondas con 0, 1 o 2 nodos bizantinos y consultar la matriz
 * de votos, las divergencias y el cumplimiento de N &gt;= 3f+1.
 */
@RestController
@RequestMapping("/bizantino")
@CrossOrigin(origins = "*")
public class ConsensoBizantinoController {

    private final ServicioConsensoBizantino servicio;

    public ConsensoBizantinoController(ServicioConsensoBizantino servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/estado")
    public EstadoBizantino estado() {
        return servicio.estado();
    }

    @GetMapping("/comparacion")
    public ResponseEntity<?> comparacion() {
        try {
            return ResponseEntity.ok(servicio.comparar());
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/ronda")
    public ResponseEntity<?> ejecutar(@RequestBody(required = false) RondaBizantinaRequest solicitud) {
        try {
            Integer cantidad = solicitud == null ? null : solicitud.bizantinos();
            List<Integer> ids = solicitud == null ? null : solicitud.nodosBizantinos();
            return ResponseEntity.ok(servicio.ejecutarRonda(cantidad, ids));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
        }
    }
}
