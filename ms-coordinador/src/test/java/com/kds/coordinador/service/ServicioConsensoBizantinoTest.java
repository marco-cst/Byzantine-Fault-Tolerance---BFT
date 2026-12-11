package com.kds.coordinador.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.kds.coordinador.config.NodosProperties;
import com.kds.coordinador.model.ComparacionBft;
import com.kds.coordinador.model.EscenarioBft;
import com.kds.coordinador.model.EstadoBizantino;
import com.kds.coordinador.model.NodoConsenso;
import com.kds.coordinador.model.ObservacionNodo;
import com.kds.coordinador.model.ResultadoVariante;
import com.kds.coordinador.model.ResumenRonda;

class ServicioConsensoBizantinoTest {

    private ServicioCoordinador coordinador;
    private ServicioConsensoBizantino consenso;

    @BeforeEach
    void prepararEscenario() {
        NodosProperties propiedades = new NodosProperties();
        propiedades.setMaximoBitacora(200);
        propiedades.setNodos(List.of(
                nodo(1, "ms-menu", 8081),
                nodo(2, "ms-pedidos", 8085),
                nodo(3, "ms-display-cocina", 8084),
                nodo(4, "api-gateway", 8080)));

        Map<Integer, Boolean> disponibles = new HashMap<>();
        disponibles.put(1, true);
        disponibles.put(2, true);
        disponibles.put(3, true);
        disponibles.put(4, true);

        coordinador = new ServicioCoordinador(propiedades, n -> disponibles.getOrDefault(n.getId(), false));
        coordinador.verificarNodos();
        consenso = new ServicioConsensoBizantino(coordinador);
    }

    @Test
    void dosBizantinosNoAlcanzanConsensoEnLaPrimeraRonda() {
        EstadoBizantino estado = consenso.ejecutarRonda(2, null);

        assertEquals(1, estado.ronda());
        assertEquals("A", estado.variante());
        assertEquals(2, estado.f());
        assertEquals(2, estado.nodosHonestos());
        assertEquals(7, estado.minimoRequerido());
        assertFalse(estado.cumpleBft());
        assertFalse(estado.consensoAlcanzado());
        assertEquals("EMPATADA", estado.decisionFinal());
        assertEquals(2, estado.votosSiCoordinador());
        assertEquals(2, estado.votosNoCoordinador());
        assertEquals(2, estado.inconsistencias().size());
        assertEquals(1, estado.divergencias().size());
        assertEquals(16, estado.envios().size());
        assertEquals("APROBADA", observacion(estado, 1).resultado());
        assertEquals("APROBADA", observacion(estado, 2).resultado());
        assertEquals("APROBADA", observacion(estado, 3).resultado());
        assertEquals("EMPATADA", observacion(estado, 4).resultado());
    }

    @Test
    void laSegundaRondaCambiaElObjetivoDelAtaque() {
        consenso.ejecutarRonda(2, null);
        EstadoBizantino estado = consenso.ejecutarRonda(2, null);

        assertEquals(2, estado.ronda());
        assertEquals("B", estado.variante());
        assertEquals("APROBADA", estado.decisionFinal());
        assertEquals(4, estado.votosSiCoordinador());
        assertEquals(0, estado.votosNoCoordinador());
        assertEquals("EMPATADA", observacion(estado, 1).resultado());
        assertEquals("APROBADA", observacion(estado, 4).resultado());
        assertFalse(estado.consensoAlcanzado());
        assertFalse(estado.cumpleBft());
    }

    @Test
    void unBizantinoMantieneElConsenso() {
        EstadoBizantino estado = consenso.ejecutarRonda(1, null);

        assertEquals(1, estado.f());
        assertEquals(3, estado.nodosHonestos());
        assertEquals(4, estado.minimoRequerido());
        assertTrue(estado.cumpleBft());
        assertTrue(estado.consensoAlcanzado());
        assertEquals("APROBADA", estado.decisionFinal());
        assertEquals(1, estado.inconsistencias().size());
        assertTrue(estado.divergencias().isEmpty());
        assertTrue(estado.observaciones().stream()
                .filter(o -> !o.bizantino())
                .allMatch(o -> "APROBADA".equals(o.resultado())));
    }

    @Test
    void ceroBizantinosAlcanzaElConsenso() {
        EstadoBizantino estado = consenso.ejecutarRonda(0, null);

        assertEquals(0, estado.f());
        assertEquals(4, estado.nodosHonestos());
        assertEquals(1, estado.minimoRequerido());
        assertTrue(estado.cumpleBft());
        assertTrue(estado.consensoAlcanzado());
        assertEquals("APROBADA", estado.decisionFinal());
        assertEquals(4, estado.votosSiCoordinador());
        assertEquals(0, estado.votosNoCoordinador());
        assertTrue(estado.inconsistencias().isEmpty());
        assertTrue(estado.divergencias().isEmpty());
    }

    @Test
    void elCoordinadorNoPuedeSerBizantino() {
        assertThrows(IllegalArgumentException.class, () -> consenso.ejecutarRonda(2, List.of(2, 4)));
    }

    @Test
    void sePuedenElegirLosNodosBizantinosExplicitamente() {
        EstadoBizantino estado = consenso.ejecutarRonda(null, List.of(2, 3));

        assertEquals(2, estado.f());
        assertEquals(List.of("P2", "P3"), estado.nodos().stream()
                .filter(NodoConsenso::bizantino)
                .sorted((a, b) -> Integer.compare(a.id(), b.id()))
                .map(n -> "P" + n.id())
                .toList());
    }

    @Test
    void elHistorialAcumulaLasRondas() {
        consenso.ejecutarRonda(2, null);
        consenso.ejecutarRonda(2, null);
        EstadoBizantino estado = consenso.ejecutarRonda(2, null);

        assertEquals(3, estado.historial().size());
        assertEquals(List.of("A", "B", "A"), estado.historial().stream()
                .map(ResumenRonda::variante)
                .toList());
        assertEquals(3, estado.historial().getLast().ronda());
    }

    @Test
    void laVistaPreviaMuestraElEscenarioSinEjecutarRonda() {
        EstadoBizantino estado = consenso.estado();

        assertEquals(0, estado.ronda());
        assertEquals("SIN_INICIAR", estado.estado());
        assertEquals(2, estado.f());
        assertEquals("PENDIENTE", estado.decisionFinal());
        assertEquals(4, estado.nodos().size());
        assertTrue(estado.envios().isEmpty());
        assertTrue(estado.historial().isEmpty());
        assertNotNull(estado.nodos().stream().filter(NodoConsenso::bizantino).findFirst().orElse(null));
    }

    @Test
    void laComparacionEvaluaTresEscenariosSinAlterarLaRonda() {
        ComparacionBft comparacion = consenso.comparar();

        assertEquals(3, comparacion.escenarios().size());
        assertEquals(List.of(0, 1, 2), comparacion.escenarios().stream().map(EscenarioBft::f).toList());
        assertTrue(comparacion.escenarios().stream().allMatch(e -> e.variantes().size() == 2));
        assertEquals(4, comparacion.totalNodos());
        assertEquals(0, consenso.estado().ronda());
        assertEquals("SIN_INICIAR", consenso.estado().estado());
        assertTrue(consenso.estado().historial().isEmpty());
    }

    @Test
    void ceroYUnBizantinoAlcanzanConsensoEnAmbasVariantes() {
        ComparacionBft comparacion = consenso.comparar();

        EscenarioBft sinBizantinos = escenario(comparacion, 0);
        assertTrue(sinBizantinos.cumpleBft());
        assertTrue(sinBizantinos.consensoEnTodasLasVariantes());
        assertEquals(1, sinBizantinos.minimoRequerido());
        assertTrue(sinBizantinos.variantes().stream()
                .allMatch(v -> "APROBADA".equals(v.decisionCoordinador())));

        EscenarioBft unBizantino = escenario(comparacion, 1);
        assertTrue(unBizantino.cumpleBft());
        assertTrue(unBizantino.consensoEnTodasLasVariantes());
        assertEquals(4, unBizantino.minimoRequerido());
        assertEquals(List.of("P2"), unBizantino.nodosBizantinos());
        assertTrue(unBizantino.variantes().stream().allMatch(ResultadoVariante::consensoAlcanzado));
    }

    @Test
    void dosBizantinosNoAlcanzanConsensoEnNingunaVariante() {
        ComparacionBft comparacion = consenso.comparar();

        EscenarioBft dos = escenario(comparacion, 2);
        assertFalse(dos.cumpleBft());
        assertEquals(7, dos.minimoRequerido());
        assertFalse(dos.consensoEnTodasLasVariantes());
        assertEquals("SIN CONSENSO", dos.veredicto());

        Map<String, ResultadoVariante> porVariante = dos.variantes().stream()
                .collect(Collectors.toMap(ResultadoVariante::variante, v -> v));
        assertEquals("EMPATADA", porVariante.get("A").decisionCoordinador());
        assertEquals(2, porVariante.get("A").votosSiCoordinador());
        assertEquals(2, porVariante.get("A").votosNoCoordinador());
        assertEquals("APROBADA", porVariante.get("B").decisionCoordinador());
        assertEquals(4, porVariante.get("B").votosSiCoordinador());
        assertTrue(porVariante.values().stream().noneMatch(ResultadoVariante::consensoAlcanzado));
    }

    @Test
    void laComparacionIncluyeConclusionesYRecomendacion() {
        ComparacionBft comparacion = consenso.comparar();

        assertFalse(comparacion.conclusiones().isEmpty());
        assertTrue(comparacion.conclusiones().stream().anyMatch(c -> c.contains("f=2")));
        assertTrue(comparacion.recomendacion().contains("N ≥ 7"));
    }

    private EscenarioBft escenario(ComparacionBft comparacion, int f) {
        return comparacion.escenarios().stream()
                .filter(e -> e.f() == f)
                .findFirst()
                .orElseThrow();
    }

    private ObservacionNodo observacion(EstadoBizantino estado, int nodoId) {
        return estado.observaciones().stream()
                .filter(o -> o.nodoId() == nodoId)
                .findFirst()
                .orElseThrow();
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
