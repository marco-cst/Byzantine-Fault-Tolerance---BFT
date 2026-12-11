package com.kds.coordinador.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.kds.coordinador.config.NodosProperties;
import com.kds.coordinador.model.Voto;

class ServicioConsensoTest {

    private Map<Integer, Boolean> disponibles;
    private ServicioCoordinador coordinador;
    private ServicioConsenso consenso;

    @BeforeEach
    void prepararEscenario() {
        NodosProperties propiedades = new NodosProperties();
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

        coordinador = new ServicioCoordinador(propiedades, n -> disponibles.getOrDefault(n.getId(), false));
        coordinador.verificarNodos();
        consenso = new ServicioConsenso(coordinador);
    }

    @Test
    void tresSiYUnNoApruebanLaTransaccion() {
        consenso.iniciarRonda();

        consenso.emitirVoto(1, Voto.SI);
        consenso.emitirVoto(2, Voto.SI);
        consenso.emitirVoto(3, Voto.SI);
        var estado = consenso.emitirVoto(4, Voto.NO);

        assertEquals("CERRADA", estado.estado());
        assertEquals("APROBADA", estado.resultado());
        assertEquals(3, estado.votosSi());
        assertEquals(1, estado.votosNo());
        assertEquals(4, estado.votosRecibidos());
        assertEquals(0, estado.votosPendientes());
        assertEquals("api-gateway", estado.coordinadorNombre());
        assertTrue(estado.bitacora().stream().anyMatch(l -> l.contains("[RESULTADO]")));
    }

    @Test
    void dosSiYDosNoProducenEmpate() {
        consenso.iniciarRonda();

        consenso.emitirVoto(1, Voto.SI);
        consenso.emitirVoto(2, Voto.SI);
        consenso.emitirVoto(3, Voto.NO);
        var estado = consenso.emitirVoto(4, Voto.NO);

        assertEquals("CERRADA", estado.estado());
        assertEquals("EMPATADA", estado.resultado());
        assertEquals(2, estado.votosSi());
        assertEquals(2, estado.votosNo());
    }

    @Test
    void actualizarElVotoDeUnNodoNoDuplicaElTotal() {
        consenso.iniciarRonda();
        consenso.emitirVoto(1, Voto.SI);
        var estado = consenso.emitirVoto(1, Voto.NO);

        assertEquals(1, estado.votosRecibidos());
        assertEquals(0, estado.votosSi());
        assertEquals(1, estado.votosNo());
        assertTrue(estado.bitacora().stream().anyMatch(l -> l.contains("[VOTO ACTUALIZADO]")));
    }

    @Test
    void elCierreManualDecideConLosVotosRecibidos() {
        consenso.iniciarRonda();
        consenso.emitirVoto(1, Voto.SI);
        consenso.emitirVoto(2, Voto.NO);

        var estado = consenso.cerrar();

        assertEquals("CERRADA", estado.estado());
        assertEquals("EMPATADA", estado.resultado());
        assertEquals(2, estado.votosRecibidos());
        assertEquals(2, estado.votosPendientes());
    }

    @Test
    void sinCoordinadorNoSePuedeIniciarLaRonda() {
        disponibles.replaceAll((id, activo) -> false);
        coordinador.verificarNodos();

        assertThrows(IllegalStateException.class, () -> consenso.iniciarRonda());
    }

    @Test
    void noSePuedeVotarDespuesDelCierre() {
        consenso.iniciarRonda();
        consenso.emitirVoto(1, Voto.SI);
        consenso.cerrar();

        assertThrows(IllegalStateException.class, () -> consenso.emitirVoto(2, Voto.SI));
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
