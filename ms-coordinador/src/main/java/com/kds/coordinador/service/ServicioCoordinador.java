package com.kds.coordinador.service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

import org.springframework.context.event.EventListener;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.stereotype.Service;

import com.kds.coordinador.config.NodosProperties;
import com.kds.coordinador.model.EstadoCoordinador;
import com.kds.coordinador.model.EstadoNodo;
import com.kds.coordinador.model.Nodo;
import com.kds.coordinador.model.ResultadoEleccion;

/**
 * Nucleo del coordinador: mantiene el estado de los cuatro nodos del KDS,
 * detecta cambios de disponibilidad y ejecuta el algoritmo Bully.
 *
 * <p>La disponibilidad se comprueba de verdad (TCP contra cada servicio),
 * mientras que los mensajes ELECTION, OK y COORDINATOR se simulan en memoria.
 * Esa simulacion es la misma que se uso en la Practica 10 y permite registrar
 * en el informe los votos, el ganador y los tiempos de convergencia sin
 * modificar los microservicios de negocio.</p>
 */
@Service
public class ServicioCoordinador {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final ZoneId ZONA = ZoneId.systemDefault();

    private final List<Nodo> nodos;
    private final ComprobadorNodo comprobador;
    private final int maximoBitacora;

    private final Deque<String> bitacora = new ArrayDeque<>();

    private Nodo coordinador;
    private Instant ultimaEleccion;
    private long duracionUltimaEleccionMs;
    private long eleccionesRealizadas;
    private long mensajesElection;
    private long mensajesOk;
    private long mensajesCoordinator;
    private boolean monitorIniciado;

    public ServicioCoordinador(NodosProperties propiedades, ComprobadorNodo comprobador) {
        this.comprobador = comprobador;
        this.maximoBitacora = Math.max(20, propiedades.getMaximoBitacora());
        this.nodos = propiedades.getNodos().stream()
                .sorted(Comparator.comparingInt(NodosProperties.NodoConfig::getId))
                .map(n -> new Nodo(n.getId(), n.getNombre(), n.getHost(), n.getPuerto(), n.getDescripcion()))
                .toList();
    }

    /**
     * Comprueba todos los nodos y reacciona a las transiciones:
     * si cae el coordinador se elige otro; si vuelve un nodo con ID mayor,
     * el sistema converge al nodo activo de mayor ID.
     */
    @EventListener(ApplicationReadyEvent.class)
    public synchronized void verificarNodos() {
        boolean cambio = false;

        for (Nodo nodo : nodos) {
            boolean activo = comprobador.estaActivo(nodo);
            if (nodo.actualizarEstado(activo)) {
                cambio = true;
                registrar((activo ? "NODO ACTIVO   -> " : "NODO INACTIVO -> ") + nodo);
            }
        }

        if (!monitorIniciado) {
            monitorIniciado = true;
            if (hayNodosActivos()) {
                elegir(null, "Arranque del monitor de nodos");
            } else {
                registrar("No hay nodos activos al iniciar el monitor.");
            }
            return;
        }

        if (!cambio) {
            return;
        }

        if (coordinador == null || !coordinador.isActivo()) {
            if (!hayNodosActivos()) {
                coordinador = null;
                registrar("No quedan nodos activos; no es posible elegir coordinador.");
                return;
            }
            String motivo = coordinador == null
                    ? "El sistema no tenia coordinador activo"
                    : "El coordinador " + coordinador + " dejo de responder";
            elegir(null, motivo);
        } else {
            Nodo mayor = mayorActivo();
            if (mayor != null && mayor.getId() > coordinador.getId()) {
                elegir(mayor.getId(), "El nodo " + mayor + " tiene mayor ID y esta disponible");
            }
        }
    }

    /**
     * Ejecuta una eleccion Bully. Si no se indica detector, se usa el nodo
     * activo de menor ID, tal como suele iniciar la deteccion en la Practica 10.
     */
    public synchronized ResultadoEleccion elegir(Integer detectorId, String motivo) {
        List<Nodo> activos = nodos.stream().filter(Nodo::isActivo).toList();

        if (activos.isEmpty()) {
            coordinador = null;
            registrar("=== ELECCION CANCELADA: no hay nodos activos ===");
            return new ResultadoEleccion(false, null, null,
                    "No hay nodos activos", 0, 0, 0, 0, List.copyOf(bitacora), estado());
        }

        Nodo detector = activos.stream()
                .filter(n -> detectorId != null && n.getId() == detectorId)
                .findFirst()
                .orElse(activos.get(0));

        long inicio = System.nanoTime();
        mensajesElection = 0;
        mensajesOk = 0;
        mensajesCoordinator = 0;

        registrar("");
        registrar("=== INICIO DE ELECCION ===");
        registrar("Motivo: " + (motivo == null ? "Solicitud manual" : motivo));
        registrar("Nodos activos: " + nombres(activos));
        registrar("Detector: " + detector);

        Nodo ganador = ejecutarBully(detector, activos);

        long duracionMs = (System.nanoTime() - inicio) / 1_000_000L;
        coordinador = ganador;
        ultimaEleccion = Instant.now();
        duracionUltimaEleccionMs = duracionMs;
        eleccionesRealizadas++;

        registrar("=== FIN DE ELECCION: " + ganador + " es el COORDINADOR ===");
        registrar("Duracion de la eleccion: " + duracionMs + " ms");

        return new ResultadoEleccion(true, ganador.getId(), ganador.getNombre(),
                motivo, duracionMs, mensajesElection, mensajesOk, mensajesCoordinator,
                List.copyOf(bitacora), estado());
    }

    /**
     * Version recursiva del algoritmo Bully: el candidato envia ELECTION a los
     * nodos activos con ID mayor; el mayor de los que responden OK inicia una
     * nueva ronda. Cuando nadie responde, el candidato se proclama coordinador
     * y anuncia COORDINATOR al resto de nodos activos.
     */
    private Nodo ejecutarBully(Nodo candidato, List<Nodo> activos) {
        List<Nodo> mayores = activos.stream()
                .filter(n -> n.getId() > candidato.getId())
                .toList();

        if (mayores.isEmpty()) {
            registrar(candidato + " no encontro nodos activos con ID mayor.");
            registrar(candidato + " SE PROCLAMA COORDINADOR.");
            for (Nodo nodo : activos) {
                if (nodo.getId() != candidato.getId()) {
                    mensajesCoordinator++;
                    registrar("[COORDINATOR] " + candidato + " -> " + nodo + " (recibido)");
                }
            }
            return candidato;
        }

        List<Nodo> respondieron = new ArrayList<>();
        for (Nodo nodo : mayores) {
            mensajesElection++;
            registrar("[ELECTION] " + candidato + " -> " + nodo + " (recibido)");
            mensajesOk++;
            registrar("[OK] " + nodo + " -> " + candidato + " (recibido)");
            respondieron.add(nodo);
        }

        Nodo siguiente = respondieron.get(respondieron.size() - 1);
        registrar(candidato + " recibio OK de " + nombres(respondieron) + ".");
        registrar(siguiente + " inicia una nueva ronda de eleccion.");
        return ejecutarBully(siguiente, activos);
    }

    public synchronized EstadoCoordinador estado() {
        List<EstadoNodo> estados = new ArrayList<>();
        int activos = 0;

        for (Nodo nodo : nodos) {
            boolean activo = nodo.isActivo();
            if (activo) {
                activos++;
            }
            boolean esCoordinador = coordinador != null && coordinador.getId() == nodo.getId();
            String rol = esCoordinador ? "COORDINADOR" : (activo ? "NODO" : "INACTIVO");
            estados.add(new EstadoNodo(
                    nodo.getId(),
                    nodo.getNombre(),
                    nodo.getHost(),
                    nodo.getPuerto(),
                    nodo.getDescripcion(),
                    activo,
                    rol,
                    activo ? "ACTIVO" : "INACTIVO",
                    FECHA_HORA.format(nodo.getUltimoCambioEstado().atZone(ZONA)),
                    esCoordinador));
        }

        boolean hayCoordinador = coordinador != null && coordinador.isActivo();
        return new EstadoCoordinador(
                hayCoordinador,
                hayCoordinador ? coordinador.getId() : null,
                hayCoordinador ? coordinador.getNombre() : null,
                coordinador == null ? "SIN COORDINADOR" : (coordinador.isActivo() ? "ACTIVO" : "INACTIVO"),
                activos,
                nodos.size(),
                ultimaEleccion == null ? null : FECHA_HORA.format(ultimaEleccion.atZone(ZONA)),
                duracionUltimaEleccionMs,
                eleccionesRealizadas,
                mensajesElection,
                mensajesOk,
                mensajesCoordinator,
                List.copyOf(estados),
                List.copyOf(bitacora));
    }

    public synchronized List<EstadoNodo> estadoNodos() {
        return estado().nodos();
    }

    public synchronized List<String> bitacora() {
        return List.copyOf(bitacora);
    }

    public synchronized List<Nodo> nodos() {
        return List.copyOf(nodos);
    }

    private boolean hayNodosActivos() {
        return nodos.stream().anyMatch(Nodo::isActivo);
    }

    private Nodo mayorActivo() {
        return nodos.stream()
                .filter(Nodo::isActivo)
                .max(Comparator.comparingInt(Nodo::getId))
                .orElse(null);
    }

    private void registrar(String linea) {
        String marca = HORA.format(Instant.now().atZone(ZONA));
        bitacora.addLast("[" + marca + "] " + linea);
        while (bitacora.size() > maximoBitacora) {
            bitacora.removeFirst();
        }
    }

    private String nombres(List<Nodo> lista) {
        return lista.stream().map(Nodo::toString).reduce((a, b) -> a + ", " + b).orElse("ninguno");
    }
}
