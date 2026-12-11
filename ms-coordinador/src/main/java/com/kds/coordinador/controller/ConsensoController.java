package com.kds.coordinador.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kds.coordinador.dto.VotoRequest;
import com.kds.coordinador.model.EstadoConsenso;
import com.kds.coordinador.model.Voto;
import com.kds.coordinador.service.ServicioConsenso;

/**
 * API del consenso simple (Fase 2). El coordinador recibe un voto SI/NO por
 * cada nodo y decide si se aprueba la transaccion.
 */
@RestController
@RequestMapping("/consenso")
@CrossOrigin(origins = "*")
public class ConsensoController {

    private final ServicioConsenso servicio;

    public ConsensoController(ServicioConsenso servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/estado")
    public EstadoConsenso estado() {
        return servicio.estado();
    }

    @PostMapping("/ronda")
    public ResponseEntity<?> iniciarRonda() {
        try {
            return ResponseEntity.ok(servicio.iniciarRonda());
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/voto")
    public ResponseEntity<?> votar(@RequestBody VotoRequest solicitud) {
        try {
            if (solicitud == null || solicitud.nodoId() == null) {
                throw new IllegalArgumentException("Debe indicar el nodo que vota");
            }
            Voto voto = Voto.desdeTexto(solicitud.voto());
            return ResponseEntity.ok(servicio.emitirVoto(solicitud.nodoId(), voto));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/cerrar")
    public ResponseEntity<?> cerrar() {
        try {
            return ResponseEntity.ok(servicio.cerrar());
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
        }
    }
}
