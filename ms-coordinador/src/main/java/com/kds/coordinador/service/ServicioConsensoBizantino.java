package com.kds.coordinador.service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.kds.coordinador.model.ComparacionBft;
import com.kds.coordinador.model.EnvioVoto;
import com.kds.coordinador.model.EscenarioBft;
import com.kds.coordinador.model.EstadoBizantino;
import com.kds.coordinador.model.EstadoCoordinador;
import com.kds.coordinador.model.EstadoNodo;
import com.kds.coordinador.model.Inconsistencia;
import com.kds.coordinador.model.NodoConsenso;
import com.kds.coordinador.model.ObservacionNodo;
import com.kds.coordinador.model.ResultadoVariante;
import com.kds.coordinador.model.ResumenRonda;
import com.kds.coordinador.model.VotoRecibido;

/**
 * Consenso bizantino de la Fase 3 y comparacion de la Fase 4.
 *
 * <p>En cada ronda los cuatro nodos difunden su voto a los cuatro nodos
 * (incluido el coordinador). Un nodo honesto envia el mismo voto a todos; un
 * nodo bizantino envia SI a algunos destinatarios y NO a otros. Cada receptor
 * cuenta lo que recibio, por lo que la equivocacion se traduce en resultados
 * distintos entre nodos honestos.</p>
 *
 * <p>Se compara el numero de bizantinos f con la condicion clasica
 * N &gt;= 3f+1. Con N=4 el sistema tolera f=1 (4 &gt;= 4), pero no f=2
 * (4 &lt; 7).</p>
 *
 * <p>La Fase 4 reutiliza el mismo calculo mediante {@link #comparar()}, que
 * evalua f=0, f=1 y f=2 con las variantes A y B sin tocar el estado de las
 * rondas reales.</p>
 */
@Service
public class ServicioConsensoBizantino {

    public static final String DECISION = "Aprobar Transacción";
    public static final String REGLA = "Mayoría simple por receptor: SI gana si votosSi > votosNo";

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final ZoneId ZONA = ZoneId.systemDefault();
    private static final int MAX_BITACORA = 400;
    private static final int MAX_HISTORIAL = 30;
    private static final int MAX_BIZANTINOS = 2;

    /** Variantes evaluadas por la comparacion de la Fase 4. */
    private static final List<String> VARIANTES = List.of("A", "B");

    /**
     * Planes de equivocacion. La variante A usa estos conjuntos; la variante B
     * los intercambia para que el ataque cambie de objetivos en cada ronda.
     */
    private static final Map<Integer, PlanBizantino> PLANES = Map.of(
            1, new PlanBizantino(Set.of(1, 2), Set.of(3, 4)),
            2, new PlanBizantino(Set.of(1, 2), Set.of(3, 4)),
            3, new PlanBizantino(Set.of(1, 3), Set.of(2, 4)));

    private final ServicioCoordinador servicioCoordinador;
    private final Deque<String> bitacora = new ArrayDeque<>();
    private final Deque<ResumenRonda> historial = new ArrayDeque<>();

    private long ronda;
    private String estado = "SIN_INICIAR";
    private String variante = "A";
    private int f = 2;
    private int totalNodos;
    private int nodosActivos;
    private int nodosHonestos;
    private int minimoRequerido;
    private boolean cumpleBft;
    private Integer coordinadorId;
    private String coordinadorNombre;
    private String decisionFinal = "PENDIENTE";
    private int votosSiCoordinador;
    private int votosNoCoordinador;
    private boolean consensoAlcanzado;
    private String mensaje = "Ejecuta una ronda para simular el ataque bizantino.";
    private Instant inicio;
    private Instant cierre;

    private List<NodoConsenso> nodos = List.of();
    private List<EnvioVoto> envios = List.of();
    private List<ObservacionNodo> observaciones = List.of();
    private List<Inconsistencia> inconsistencias = List.of();
    private List<String> divergencias = List.of();

    public ServicioConsensoBizantino(ServicioCoordinador servicioCoordinador) {
        this.servicioCoordinador = servicioCoordinador;
    }

    /**
     * Ejecuta una ronda completa de consenso bizantino. Si {@code ids} esta
     * informado se usan esos nodos; en caso contrario se eligen los primeros
     * nodos no coordinadores hasta completar {@code cantidad} bizantinos.
     */
    public synchronized EstadoBizantino ejecutarRonda(Integer cantidad, List<Integer> ids) {
        EstadoCoordinador coordinador = servicioCoordinador.estado();
        if (!coordinador.hayCoordinador()) {
            throw new IllegalStateException("No hay coordinador activo para ejecutar la ronda");
        }
        if (coordinador.nodosActivos() < coordinador.totalNodos()) {
            throw new IllegalStateException(
                    "Se requieren los " + coordinador.totalNodos() + " nodos activos para la ronda bizantina");
        }

        List<Integer> bizantinos = resolverBizantinos(coordinador.coordinadorId(), cantidad, ids);

        ronda++;
        variante = ronda % 2 == 1 ? "A" : "B";
        f = bizantinos.size();

        Calculo calculo = calcular(coordinador.nodos(), bizantinos, variante);
        totalNodos = calculo.totalNodos();
        nodosActivos = calculo.nodosActivos();
        nodosHonestos = calculo.nodosHonestos();
        coordinadorId = calculo.coordinadorId();
        coordinadorNombre = calculo.coordinadorNombre();
        minimoRequerido = 3 * f + 1;
        cumpleBft = totalNodos >= minimoRequerido;
        inicio = Instant.now();

        nodos = calculo.nodos();
        envios = calculo.envios();
        observaciones = calculo.observaciones();
        inconsistencias = calculo.inconsistencias();
        divergencias = calculo.divergencias();
        decisionFinal = calculo.decisionFinal();
        votosSiCoordinador = calculo.votosSiCoordinador();
        votosNoCoordinador = calculo.votosNoCoordinador();
        consensoAlcanzado = calculo.consensoAlcanzado();

        estado = "CERRADA";
        cierre = Instant.now();
        mensaje = construirMensaje();

        registrarRonda(bizantinos);
        return estado();
    }

    public synchronized EstadoBizantino estado() {
        if (ronda == 0) {
            return vistaPrevia();
        }
        return new EstadoBizantino(
                DECISION,
                REGLA,
                ronda,
                estado,
                totalNodos,
                nodosActivos,
                f,
                nodosHonestos,
                minimoRequerido,
                cumpleBft,
                coordinadorId,
                coordinadorNombre,
                variante,
                decisionFinal,
                votosSiCoordinador,
                votosNoCoordinador,
                consensoAlcanzado,
                mensaje,
                inicio == null ? null : FECHA_HORA.format(inicio.atZone(ZONA)),
                cierre == null ? null : FECHA_HORA.format(cierre.atZone(ZONA)),
                List.copyOf(nodos),
                List.copyOf(envios),
                List.copyOf(observaciones),
                List.copyOf(inconsistencias),
                List.copyOf(divergencias),
                List.copyOf(historial),
                List.copyOf(bitacora));
    }

    /**
     * Compara f=0, f=1 y f=2 con las variantes A y B. Es una operacion de
     * solo lectura: no incrementa rondas, no escribe en el historial y no
     * cambia la bitacora de la Fase 3.
     */
    public synchronized ComparacionBft comparar() {
        EstadoCoordinador coordinador = servicioCoordinador.estado();
        if (!coordinador.hayCoordinador()) {
            throw new IllegalStateException("No hay coordinador activo para comparar los escenarios BFT");
        }

        List<EscenarioBft> escenarios = new ArrayList<>();
        for (int cantidad : new int[] {0, 1, 2}) {
            List<Integer> bizantinos = resolverBizantinos(coordinador.coordinadorId(), cantidad, null);
            List<ResultadoVariante> variantes = new ArrayList<>();
            for (String varianteRonda : VARIANTES) {
                Calculo calculo = calcular(coordinador.nodos(), bizantinos, varianteRonda);
                variantes.add(aResultado(calculo, bizantinos, varianteRonda));
            }

            boolean consenso = variantes.stream().allMatch(ResultadoVariante::consensoAlcanzado);
            int minimo = 3 * cantidad + 1;
            escenarios.add(new EscenarioBft(
                    cantidad,
                    listaNodosP(bizantinos),
                    Math.max(0, coordinador.nodosActivos() - cantidad),
                    minimo,
                    coordinador.totalNodos() >= minimo,
                    consenso,
                    consenso ? "CONSENSO ALCANZADO" : "SIN CONSENSO",
                    explicarEscenario(cantidad, variantes, coordinador.totalNodos(), minimo, consenso),
                    List.copyOf(variantes)));
        }

        return new ComparacionBft(
                DECISION,
                REGLA,
                coordinador.totalNodos(),
                coordinador.coordinadorId(),
                coordinador.coordinadorNombre(),
                FECHA_HORA.format(Instant.now().atZone(ZONA)),
                List.copyOf(escenarios),
                construirConclusiones(escenarios, coordinador.totalNodos()),
                recomendacion(coordinador.totalNodos()));
    }

    private EstadoBizantino vistaPrevia() {
        EstadoCoordinador coordinador = servicioCoordinador.estado();
        int total = coordinador.totalNodos();
        int activos = coordinador.nodosActivos();

        List<Integer> bizantinos;
        try {
            bizantinos = coordinador.hayCoordinador()
                    ? resolverBizantinos(coordinador.coordinadorId(), 2, null)
                    : List.of(2, 3);
        } catch (RuntimeException ex) {
            bizantinos = List.of(2, 3);
        }

        NodosYPlanes vista = nodosConPlanes(coordinador.nodos(), bizantinos, "A");
        int minimo = 3 * bizantinos.size() + 1;
        return new EstadoBizantino(
                DECISION,
                REGLA,
                0,
                "SIN_INICIAR",
                total,
                activos,
                bizantinos.size(),
                Math.max(0, activos - bizantinos.size()),
                minimo,
                total >= minimo,
                coordinador.coordinadorId(),
                coordinador.coordinadorNombre(),
                "A",
                "PENDIENTE",
                0,
                0,
                false,
                "Selecciona f y ejecuta una ronda para observar el ataque bizantino.",
                null,
                null,
                vista.nodos(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.copyOf(historial),
                List.copyOf(bitacora));
    }

    private List<Integer> resolverBizantinos(Integer coordinadorActual, Integer cantidad, List<Integer> ids) {
        if (ids != null && !ids.isEmpty()) {
            List<Integer> limpios = ids.stream().distinct().sorted().toList();
            if (limpios.size() != ids.size()) {
                throw new IllegalArgumentException("Los nodos bizantinos no deben repetirse");
            }
            if (limpios.size() > MAX_BIZANTINOS) {
                throw new IllegalArgumentException(
                        "Esta práctica compara como máximo " + MAX_BIZANTINOS + " nodos bizantinos");
            }
            for (int id : limpios) {
                if (id < 1 || id > 4) {
                    throw new IllegalArgumentException("El nodo P" + id + " no existe en el escenario");
                }
                if (coordinadorActual != null && id == coordinadorActual) {
                    throw new IllegalArgumentException(
                            "El coordinador activo P" + id + " no puede actuar como nodo bizantino");
                }
            }
            return limpios;
        }

        int solicitados = cantidad == null ? 2 : cantidad;
        if (solicitados < 0 || solicitados > MAX_BIZANTINOS) {
            throw new IllegalArgumentException(
                    "El número de nodos bizantinos debe estar entre 0 y " + MAX_BIZANTINOS);
        }

        List<Integer> preferidos = List.of(2, 3, 1);
        List<Integer> elegidos = new ArrayList<>();
        for (int id : preferidos) {
            if (elegidos.size() >= solicitados) {
                break;
            }
            if (coordinadorActual != null && id == coordinadorActual) {
                continue;
            }
            elegidos.add(id);
        }
        if (elegidos.size() < solicitados) {
            throw new IllegalArgumentException("No hay suficientes nodos no coordinadores para ser bizantinos");
        }
        return elegidos;
    }

    /**
     * Calculo puro de un escenario. No usa ni modifica los campos mutables de
     * la ronda real; recibe la lista de nodos y devuelve el resultado completo.
     */
    private Calculo calcular(List<EstadoNodo> base, List<Integer> bizantinos, String varianteRonda) {
        NodosYPlanes vista = nodosConPlanes(base, bizantinos, varianteRonda);
        List<NodoConsenso> nodosRonda = vista.nodos();

        List<EnvioVoto> enviosRonda = new ArrayList<>();
        for (NodoConsenso emisor : nodosRonda) {
            Set<Integer> siA = vista.siPorEmisor().get(emisor.id());
            for (NodoConsenso destinatario : nodosRonda) {
                enviosRonda.add(new EnvioVoto(
                        emisor.id(), emisor.nombre(), emisor.bizantino(),
                        destinatario.id(), destinatario.nombre(),
                        siA.contains(destinatario.id()) ? "SI" : "NO"));
            }
        }

        List<ObservacionNodo> observacionesRonda = new ArrayList<>();
        for (NodoConsenso receptor : nodosRonda) {
            List<VotoRecibido> recibidos = enviosRonda.stream()
                    .filter(e -> e.destinatarioId() == receptor.id())
                    .map(e -> new VotoRecibido(e.emisorId(), e.emisorNombre(), e.bizantino(), e.voto()))
                    .toList();
            int si = (int) recibidos.stream().filter(v -> "SI".equals(v.voto())).count();
            int no = recibidos.size() - si;
            observacionesRonda.add(new ObservacionNodo(
                    receptor.id(), receptor.nombre(), receptor.bizantino(), receptor.esCoordinador(),
                    si, no, resultado(si, no), false, recibidos));
        }

        ObservacionNodo observacionCoordinador = observacionesRonda.stream()
                .filter(ObservacionNodo::esCoordinador)
                .findFirst()
                .orElse(null);
        String decision = observacionCoordinador == null ? "SIN COORDINADOR" : observacionCoordinador.resultado();
        int siCoordinador = observacionCoordinador == null ? 0 : observacionCoordinador.votosSi();
        int noCoordinador = observacionCoordinador == null ? 0 : observacionCoordinador.votosNo();

        List<ObservacionNodo> observacionesFinal = observacionesRonda.stream()
                .map(o -> new ObservacionNodo(
                        o.nodoId(), o.nodoNombre(), o.bizantino(), o.esCoordinador(),
                        o.votosSi(), o.votosNo(), o.resultado(),
                        o.resultado().equals(decision), o.recibidos()))
                .toList();

        List<Inconsistencia> inconsistenciasRonda = new ArrayList<>();
        for (NodoConsenso emisor : nodosRonda.stream().filter(NodoConsenso::bizantino).toList()) {
            Set<Integer> siA = vista.siPorEmisor().get(emisor.id());
            Set<Integer> noA = new LinkedHashSet<>(vista.todos());
            noA.removeAll(siA);
            if (!siA.isEmpty() && !noA.isEmpty()) {
                inconsistenciasRonda.add(new Inconsistencia(
                        emisor.id(), emisor.nombre(),
                        "P" + emisor.id() + " (" + emisor.nombre() + ") envió SI a "
                                + nombresP(siA) + " y NO a " + nombresP(noA),
                        siA.stream().sorted().map(id -> "P" + id).toList(),
                        noA.stream().sorted().map(id -> "P" + id).toList()));
            }
        }

        List<ObservacionNodo> honestas = observacionesFinal.stream()
                .filter(o -> !o.bizantino())
                .toList();
        List<String> divergenciasRonda = new ArrayList<>();
        for (int i = 0; i < honestas.size(); i++) {
            for (int j = i + 1; j < honestas.size(); j++) {
                ObservacionNodo a = honestas.get(i);
                ObservacionNodo b = honestas.get(j);
                if (!a.resultado().equals(b.resultado())) {
                    divergenciasRonda.add("P" + a.nodoId() + " (" + a.nodoNombre() + ") concluye "
                            + a.resultado() + "; P" + b.nodoId() + " (" + b.nodoNombre() + ") concluye "
                            + b.resultado());
                }
            }
        }

        int nodosActivosRonda = (int) nodosRonda.stream().filter(NodoConsenso::activo).count();
        return new Calculo(
                List.copyOf(nodosRonda),
                List.copyOf(enviosRonda),
                List.copyOf(observacionesFinal),
                List.copyOf(inconsistenciasRonda),
                List.copyOf(divergenciasRonda),
                decision,
                siCoordinador,
                noCoordinador,
                !honestas.isEmpty() && divergenciasRonda.isEmpty(),
                observacionCoordinador == null ? null : observacionCoordinador.nodoId(),
                observacionCoordinador == null ? null : observacionCoordinador.nodoNombre(),
                nodosRonda.size(),
                nodosActivosRonda,
                Math.max(0, nodosActivosRonda - bizantinos.size()));
    }

    private NodosYPlanes nodosConPlanes(List<EstadoNodo> base, List<Integer> bizantinos, String varianteRonda) {
        Set<Integer> todos = base.stream()
                .map(EstadoNodo::id)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Integer, Set<Integer>> siPorEmisor = new LinkedHashMap<>();
        List<NodoConsenso> resultado = new ArrayList<>();

        for (EstadoNodo nodo : base) {
            boolean bizantino = bizantinos.contains(nodo.id());
            List<String> enviaSiA;
            List<String> enviaNoA;

            if (bizantino) {
                PlanBizantino plan = PLANES.getOrDefault(nodo.id(), new PlanBizantino(Set.of(1, 2), Set.of(3, 4)));
                Set<Integer> si = "A".equals(varianteRonda) ? plan.si() : plan.no();
                Set<Integer> no = "A".equals(varianteRonda) ? plan.no() : plan.si();
                siPorEmisor.put(nodo.id(), si);
                enviaSiA = si.stream().sorted().map(id -> "P" + id).toList();
                enviaNoA = no.stream().sorted().map(id -> "P" + id).toList();
            } else {
                siPorEmisor.put(nodo.id(), todos);
                enviaSiA = todos.stream().sorted().map(id -> "P" + id).toList();
                enviaNoA = List.of();
            }

            resultado.add(new NodoConsenso(
                    nodo.id(),
                    nodo.nombre(),
                    nodo.descripcion(),
                    nodo.activo(),
                    nodo.esCoordinador(),
                    bizantino,
                    bizantino ? "BIZANTINO" : "HONESTO",
                    bizantino ? null : "SI",
                    enviaSiA,
                    enviaNoA));
        }
        return new NodosYPlanes(resultado, siPorEmisor, todos);
    }

    private ResultadoVariante aResultado(Calculo calculo, List<Integer> bizantinos, String varianteRonda) {
        List<String> resultadosHonestos = calculo.observaciones().stream()
                .filter(o -> !o.bizantino())
                .map(o -> "P" + o.nodoId() + " " + o.nodoNombre() + " → " + o.resultado())
                .toList();
        return new ResultadoVariante(
                bizantinos.size(),
                varianteRonda,
                listaNodosP(bizantinos),
                calculo.coordinadorNombre(),
                calculo.coordinadorId(),
                calculo.decisionFinal(),
                calculo.votosSiCoordinador(),
                calculo.votosNoCoordinador(),
                calculo.consensoAlcanzado(),
                calculo.consensoAlcanzado() ? "CONSENSO" : "SIN CONSENSO",
                calculo.inconsistencias().size(),
                calculo.divergencias().size(),
                calculo.observaciones(),
                calculo.inconsistencias(),
                calculo.divergencias(),
                resultadosHonestos,
                calculo.envios());
    }

    private String explicarEscenario(int cantidad, List<ResultadoVariante> variantes, int total,
            int minimo, boolean consenso) {
        if (cantidad == 0) {
            return "Sin nodos bizantinos, los " + total + " nodos son honestos y coinciden en "
                    + variantes.get(0).decisionCoordinador() + " (" + variantes.get(0).votosSiCoordinador()
                    + " SI / " + variantes.get(0).votosNoCoordinador() + " NO).";
        }

        String condicion = total >= minimo
                ? "N=" + total + " ≥ 3f+1=" + minimo
                : "N=" + total + " < 3f+1=" + minimo;
        String decisiones = variantes.stream()
                .map(v -> "variante " + v.variante() + " → " + v.decisionCoordinador()
                        + " (" + v.votosSiCoordinador() + " SI / " + v.votosNoCoordinador() + " NO)")
                .collect(Collectors.joining("; "));

        if (consenso) {
            return condicion + ": hay mayoría honesta suficiente. Ambas variantes alcanzan consenso; "
                    + decisiones + ".";
        }
        return condicion + ": no hay mayoría honesta suficiente. " + decisiones
                + "; los nodos honestos no coinciden en ambas variantes.";
    }

    private List<String> construirConclusiones(List<EscenarioBft> escenarios, int total) {
        List<String> conclusiones = new ArrayList<>();
        for (EscenarioBft escenario : escenarios) {
            if (escenario.f() == 0) {
                conclusiones.add("f=0: los " + total
                        + " nodos son honestos; el consenso es unánime en las dos variantes.");
            } else if (escenario.consensoEnTodasLasVariantes()) {
                conclusiones.add("f=" + escenario.f() + ": con N=" + total
                        + " se cumple N ≥ 3f+1=" + escenario.minimoRequerido()
                        + "; las dos variantes alcanzan consenso y el ataque no rompe el acuerdo.");
            } else {
                conclusiones.add("f=" + escenario.f() + ": con N=" + total
                        + " no se cumple N ≥ 3f+1=" + escenario.minimoRequerido()
                        + "; los nodos honestos divergen y no hay consenso en ambas variantes.");
            }
        }

        int maxF = Math.max(0, (total - 1) / 3);
        conclusiones.add("Con N=" + total + ", el máximo de nodos bizantinos tolerables es f=" + maxF
                + " (el mayor entero que cumple N ≥ 3f+1).");
        conclusiones.add("La detección de inconsistencias no sustituye la tolerancia: el sistema registra la mentira, "
                + "pero sin quórum honesto suficiente no puede imponer una decisión común.");
        return List.copyOf(conclusiones);
    }

    private String recomendacion(int total) {
        int maxF = Math.max(0, (total - 1) / 3);
        if (maxF == 0) {
            return "Con N=" + total + " no se tolera ningún bizantino; escala a N ≥ 4 para tolerar f=1 "
                    + "y a N ≥ 7 para f=2.";
        }
        return "Mantén f ≤ " + maxF + " para el escenario actual (N=" + total + "). "
                + "Si necesitas tolerar 2 nodos bizantinos, escala a N ≥ 7.";
    }

    private String construirMensaje() {
        String quorum = cumpleBft
                ? "N=" + totalNodos + " ≥ 3f+1=" + minimoRequerido + ": se cumple la condición BFT."
                : "N=" + totalNodos + " < 3f+1=" + minimoRequerido + ": no se cumple la condición BFT.";
        String acuerdo = consensoAlcanzado
                ? "Los nodos honestos coinciden en " + decisionFinal + "."
                : "Los nodos honestos obtuvieron resultados distintos; no hay consenso.";
        return quorum + " " + acuerdo + " El coordinador " + coordinadorNombre + " concluyó "
                + decisionFinal + " (" + votosSiCoordinador + " SI / " + votosNoCoordinador + " NO).";
    }

    private void registrarRonda(List<Integer> bizantinos) {
        registrar("");
        registrar("=== RONDA " + ronda + " · CONSENSO BIZANTINO (f=" + f + ", variante " + variante + ") ===");
        registrar("Decisión: " + DECISION);
        registrar("Coordinador que recibe los votos: " + coordinadorNombre + " (P" + coordinadorId + ")");
        registrar("Nodos activos: " + nodosActivos + "/" + totalNodos + " · Honestos: " + nodosHonestos
                + " · Bizantinos: " + (bizantinos.isEmpty() ? "ninguno" : nombresP(bizantinos)));

        for (NodoConsenso nodo : nodos) {
            if (nodo.bizantino()) {
                registrar("[BIZANTINO] P" + nodo.id() + " (" + nodo.nombre() + ") enviará SI a "
                        + String.join(", ", nodo.enviaSiA()) + " y NO a " + String.join(", ", nodo.enviaNoA()));
            } else {
                registrar("[HONESTO] P" + nodo.id() + " (" + nodo.nombre() + ") enviará SI a todos los nodos");
            }
        }

        for (ObservacionNodo observacion : observaciones) {
            String detalle = observacion.recibidos().stream()
                    .map(v -> "P" + v.emisorId() + "=" + v.voto())
                    .collect(Collectors.joining(", "));
            registrar("[RECEPCIÓN] P" + observacion.nodoId() + " (" + observacion.nodoNombre()
                    + (observacion.esCoordinador() ? " · COORDINADOR" : "") + ") recibió: " + detalle
                    + " -> " + observacion.votosSi() + " SI / " + observacion.votosNo() + " NO -> "
                    + observacion.resultado());
        }

        for (Inconsistencia inconsistencia : inconsistencias) {
            registrar("[INCONSISTENCIA] " + inconsistencia.descripcion());
        }
        for (String divergencia : divergencias) {
            registrar("[DIVERGENCIA] " + divergencia);
        }

        registrar("[QUÓRUM] N=" + totalNodos + " · f=" + f + " · 3f+1=" + minimoRequerido
                + " -> " + (cumpleBft ? "CUMPLE" : "NO CUMPLE"));
        registrar("[CONSENSO] " + (consensoAlcanzado ? "ALCANZADO" : "NO ALCANZADO")
                + " · Decisión del coordinador: " + decisionFinal);

        historial.addLast(new ResumenRonda(
                ronda,
                variante,
                f,
                bizantinos.stream().sorted().map(id -> "P" + id).toList(),
                coordinadorNombre,
                decisionFinal,
                votosSiCoordinador,
                votosNoCoordinador,
                consensoAlcanzado,
                inconsistencias.size(),
                divergencias.size(),
                FECHA_HORA.format(cierre.atZone(ZONA))));
        while (historial.size() > MAX_HISTORIAL) {
            historial.removeFirst();
        }
    }

    private void registrar(String linea) {
        String marca = HORA.format(Instant.now().atZone(ZONA));
        bitacora.addLast("[" + marca + "] " + linea);
        while (bitacora.size() > MAX_BITACORA) {
            bitacora.removeFirst();
        }
    }

    private static String resultado(int votosSi, int votosNo) {
        if (votosSi > votosNo) {
            return "APROBADA";
        }
        if (votosNo > votosSi) {
            return "RECHAZADA";
        }
        return "EMPATADA";
    }

    private static String nombresP(Collection<Integer> ids) {
        return ids.stream().sorted().map(id -> "P" + id).collect(Collectors.joining(", "));
    }

    private static List<String> listaNodosP(Collection<Integer> ids) {
        return ids.stream().sorted().map(id -> "P" + id).toList();
    }

    private record PlanBizantino(Set<Integer> si, Set<Integer> no) {
    }

    private record NodosYPlanes(
            List<NodoConsenso> nodos,
            Map<Integer, Set<Integer>> siPorEmisor,
            Set<Integer> todos) {
    }

    private record Calculo(
            List<NodoConsenso> nodos,
            List<EnvioVoto> envios,
            List<ObservacionNodo> observaciones,
            List<Inconsistencia> inconsistencias,
            List<String> divergencias,
            String decisionFinal,
            int votosSiCoordinador,
            int votosNoCoordinador,
            boolean consensoAlcanzado,
            Integer coordinadorId,
            String coordinadorNombre,
            int totalNodos,
            int nodosActivos,
            int nodosHonestos) {
    }
}
