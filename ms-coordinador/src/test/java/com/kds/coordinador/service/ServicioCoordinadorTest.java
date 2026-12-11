package com.kds.coordinador.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.kds.coordinador.config.NodosProperties;

class ServicioCoordinadorTest {

    private NodosProperties propiedades;
    private Map<Integer, Boolean> disponibles;
    private ServicioCoordinador servicio;

    @BeforeEach
    void prepararEscenario() {
        propiedades = new NodosProperties();
        propiedades.setMaximoBitacora(100);
        propiedades.setNodos(List.of(
                nodo(1, "ms-menu", 8081),
                nodo(2, "ms-pedidos", 8085),
                nodo(3, "ms-display-cocina", 8084),
                nodo(4, "api-gateway", 8080)));

        disponibles = new HashMap<>();
        disponibles.put(1, true);
        disponibles.put(2, true);
        disponibles.put(3, true);
        disponibles.put(4, true);

        servicio = new ServicioCoordinador(propiedades, n -> disponibles.getOrDefault(n.getId(), false));
    }

    @Test
    void eligeElNodoActivoDeMayorId() {
        servicio.verificarNodos();

        var estado = servicio.estado();
        assertTrue(estado.hayCoordinador());
        assertEquals(4, estado.coordinadorId());
        assertEquals("api-gateway", estado.coordinadorNombre());
        assertEquals(4, estado.nodosActivos());
        assertEquals(1, estado.eleccionesRealizadas());
    }

    @Test
    void reeligeraCuandoCaeElCoordinador() {
        servicio.verificarNodos();

        disponibles.put(4, false);
        servicio.verificarNodos();

        var estado = servicio.estado();
        assertTrue(estado.hayCoordinador());
        assertEquals(3, estado.coordinadorId());
        assertEquals("ms-display-cocina", estado.coordinadorNombre());
        assertEquals(2, estado.eleccionesRealizadas());
    }

    @Test
    void convergeAlMayorIdCuandoUnNodoSeRecupera() {
        disponibles.put(4, false);
        servicio.verificarNodos();
        assertEquals(3, servicio.estado().coordinadorId());

        disponibles.put(4, true);
        servicio.verificarNodos();

        assertEquals(4, servicio.estado().coordinadorId());
    }

    @Test
    void sinNodosActivosNoHayCoordinador() {
        disponibles.replaceAll((id, activo) -> false);
        servicio.verificarNodos();

        var estado = servicio.estado();
        assertFalse(estado.hayCoordinador());
        assertEquals(0, estado.nodosActivos());
    }

    @Test
    void laEleccionRegistraMensajesBully() {
        servicio.verificarNodos();
        var resultado = servicio.elegir(2, "Prueba de elección manual");

        assertTrue(resultado.exitosa());
        assertEquals(4, resultado.coordinadorId());
        assertTrue(resultado.mensajesElection() > 0);
        assertTrue(resultado.mensajesOk() > 0);
        assertTrue(resultado.mensajesCoordinator() > 0);
        assertTrue(resultado.bitacora().stream().anyMatch(l -> l.contains("[ELECTION]")));
    }

    private NodosProperties.NodoConfig nodo(int id, String nombre, int puerto) {
        NodosProperties.NodoConfig config = new NodosProperties.NodoConfig();
        config.setId(id);
        config.setNombre(nombre);
        config.setHost("localhost");
        config.setPuerto(puerto);
        config.setDescripcion("Nodo de prueba");
        return config;
    }
}
