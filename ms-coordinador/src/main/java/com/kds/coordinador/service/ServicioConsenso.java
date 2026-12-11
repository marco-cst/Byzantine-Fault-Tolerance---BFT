package com.kds.coordinador.service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.kds.coordinador.model.EstadoConsenso;
import com.kds.coordinador.model.EstadoCoordinador;
import com.kds.coordinador.model.EstadoNodo;
import com.kds.coordinador.model.EstadoVoto;
import com.kds.coordinador.model.Voto;

/**
 * Consenso simple de la Fase 2: una decision "Aprobar Transaccion", cuatro
 * nodos que emiten SI/NO y un coordinador que recibe y cuenta los votos.
 *
 * <p>La ronda vive en memoria. Los votos se registran por nodo y el resultado
 * se decide por mayoria simple: SI gana cuando votosSi &gt; votosNo.</p>
 */
@Service
public class ServicioConsenso {

    public static final String DECISION = "Aprobar Transacción";
    public static final String REGLA = "Mayoría simple: SI gana si votosSi > votosNo";

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final ZoneId ZONA = ZoneId.systemDefault();
    private static final int MAX_BITACORA = 200;

    private final ServicioCoordinador servicioCoordinador;
    private final Deque<String> bitacora = new ArrayDeque<>();
    private final Map<Integer, VotoRegistrado> votos = new LinkedHashMap<>();

    private long ronda;
    private String estado = "SIN_INICIAR";
    private String resultado = "PENDIENTE";
    private String mensaje = "Inicia una ronda para comenzar la votación";
    private Instant inicio;
    private Instant cierre;
    private int totalActivosEsperados;
    private int votosSi;
    private int votosNo;

    public ServicioConsenso(ServicioCoordinador servicioCoordinador) {
        this.servicioCoordinador = servicioCoordinador;
    }

    /**
     * Abre una nueva ronda de votacion. Solo el coordinador activo puede
     * convocarla y recopilar los votos.
     */
    public synchronized EstadoConsenso iniciarRonda() {
        EstadoCoordinador coordinador = servicioCoordinador.estado();
        if (!coordinador.hayCoordinador()) {
            throw new IllegalStateException("No hay coordinador activo para iniciar la ronda");
        }

        long nodosActivos = coordinador.nodos().stream().filter(EstadoNodo::activo).count();
        if (nodosActivos == 0) {
            throw new IllegalStateException("No hay nodos activos para votar");
        }

        ronda++;
        votos.clear();
        estado = "ABIERTA";
        resultado = "PENDIENTE";
        mensaje = "Esperando los votos de los nodos activos";
        inicio = Instant.now();
        cierre = null;
        votosSi = 0;
        votosNo = 0;
        totalActivosEsperados = (int) nodosActivos;

        registrar("");
        registrar("=== RONDA " + ronda + " ===");
        registrar("Decisión: " + DECISION);
        registrar("Coordinador recopilará los votos: " + coordinador.coordinadorNombre()
                + " (P" + coordinador.coordinadorId() + ")");
        registrar("Nodos activos: " + nodosActivos);

        return estado();
    }

    /**
     * Registra el voto SI/NO de un nodo. Si el nodo ya habia votado, su voto
     * se actualiza y queda registrado en la bitacora.
     */
    public synchronized EstadoConsenso emitirVoto(int nodoId, Voto voto) {
        if (!"ABIERTA".equals(estado)) {
            throw new IllegalStateException("No hay una ronda abierta; inicie una nueva ronda");
        }

        EstadoCoordinador coordinador = servicioCoordinador.estado();
        if (!coordinador.hayCoordinador()) {
            throw new IllegalStateException("No hay coordinador activo para recibir votos");
        }

        EstadoVotoInfo nodo = coordinador.nodos().stream()
                .filter(n -> n.id() == nodoId)
                .findFirst()
                .map(n -> new EstadoVotoInfo(n.nombre(), n.activo()))
                .orElseThrow(() -> new IllegalArgumentException("El nodo P" + nodoId + " no existe"));

        if (!nodo.activo()) {
            throw new IllegalStateException("El nodo P" + nodoId + " (" + nodo.nombre() + ") no está activo");
        }

        boolean actualizacion = votos.containsKey(nodoId);
        votos.put(nodoId, new VotoRegistrado(nodoId, nodo.nombre(), voto, Instant.now()));
        registrar((actualizacion ? "[VOTO ACTUALIZADO] " : "[VOTO] ")
                + "P" + nodoId + " (" + nodo.nombre() + ") -> " + voto
                + " | recibido por el coordinador " + coordinador.coordinadorNombre());

        recalcular();

        if (votos.size() >= totalActivosEsperados) {
            cerrarInterno("Todos los nodos activos emitieron su voto");
        } else {
            actualizarMensajeAbierta();
        }
        return estado();
    }

    /**
     * Cierra la ronda con los votos recibidos hasta ese momento. Util cuando
     * algun nodo no vota o cuando se quiere decidir con un quorum parcial.
     */
    public synchronized EstadoConsenso cerrar() {
        if (!"ABIERTA".equals(estado)) {
            throw new IllegalStateException("No hay una ronda abierta para cerrar");
        }
        if (votos.isEmpty()) {
            throw new IllegalStateException("No hay votos registrados para decidir");
        }
        cerrarInterno("Cierre manual de la ronda");
        return estado();
    }

    public synchronized EstadoConsenso estado() {
        EstadoCoordinador coordinador = servicioCoordinador.estado();
        List<EstadoVoto> votosEstado = new ArrayList<>();

        for (var nodo : coordinador.nodos()) {
            VotoRegistrado registrado = votos.get(nodo.id());
            votosEstado.add(new EstadoVoto(
                    nodo.id(),
                    nodo.nombre(),
                    nodo.activo(),
                    registrado == null ? "PENDIENTE" : registrado.voto().name(),
                    registrado != null,
                    registrado == null ? null : FECHA_HORA.format(registrado.fecha().atZone(ZONA))));
        }

        String estadoVisible = estado;
        if ("ABIERTA".equals(estado) && !coordinador.hayCoordinador()) {
            estadoVisible = "SIN_COORDINADOR";
        }

        int pendientes = "SIN_INICIAR".equals(estado)
                ? 0
                : Math.max(0, totalActivosEsperados - votos.size());

        String mensajeVisible = mensaje;
        if ("ABIERTA".equals(estadoVisible)) {
            mensajeVisible = "Recibidos " + votos.size() + " de " + totalActivosEsperados
                    + " votos; faltan " + pendientes;
        }

        return new EstadoConsenso(
                DECISION,
                ronda,
                estadoVisible,
                resultado,
                mensajeVisible,
                coordinador.hayCoordinador() ? coordinador.coordinadorId() : null,
                coordinador.hayCoordinador() ? coordinador.coordinadorNombre() : null,
                coordinador.totalNodos(),
                coordinador.nodosActivos(),
                votos.size(),
                votosSi,
                votosNo,
                pendientes,
                REGLA,
                inicio == null ? null : FECHA_HORA.format(inicio.atZone(ZONA)),
                cierre == null ? null : FECHA_HORA.format(cierre.atZone(ZONA)),
                List.copyOf(votosEstado),
                List.copyOf(bitacora));
    }

    private void recalcular() {
        votosSi = (int) votos.values().stream().filter(v -> v.voto() == Voto.SI).count();
        votosNo = (int) votos.values().stream().filter(v -> v.voto() == Voto.NO).count();
    }

    private void cerrarInterno(String motivo) {
        recalcular();
        estado = "CERRADA";
        cierre = Instant.now();

        if (votosSi > votosNo) {
            resultado = "APROBADA";
            mensaje = "Mayoría SI (" + votosSi + " a " + votosNo + "): transacción aprobada";
        } else if (votosNo > votosSi) {
            resultado = "RECHAZADA";
            mensaje = "Mayoría NO (" + votosNo + " a " + votosSi + "): transacción rechazada";
        } else {
            resultado = "EMPATADA";
            mensaje = "Empate " + votosSi + " a " + votosNo + ": no se alcanza mayoría simple";
        }

        registrar("[CIERRE] " + motivo);
        registrar("[RESULTADO] " + DECISION + " -> " + resultado
                + " (" + votosSi + " SI, " + votosNo + " NO)");
    }

    private void actualizarMensajeAbierta() {
        int pendientes = Math.max(0, totalActivosEsperados - votos.size());
        mensaje = "Recibidos " + votos.size() + " de " + totalActivosEsperados
                + " votos; faltan " + pendientes;
    }

    private void registrar(String linea) {
        String marca = HORA.format(Instant.now().atZone(ZONA));
        bitacora.addLast("[" + marca + "] " + linea);
        while (bitacora.size() > MAX_BITACORA) {
            bitacora.removeFirst();
        }
    }

    private record VotoRegistrado(int nodoId, String nodoNombre, Voto voto, Instant fecha) {
    }

    private record EstadoVotoInfo(String nombre, boolean activo) {
    }
}
