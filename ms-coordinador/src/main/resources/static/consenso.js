const API = "/consenso";
const INTERVALO = 2000;

const $ = (id) => document.getElementById(id);
let ultimoEstado = null;

function mostrarError(mensaje) {
    $("nota-error").textContent = mensaje || "";
}

function claseResultado(estado) {
    if (estado.estado === "SIN_COORDINADOR") return "resultado-sin-coordinador";
    if (estado.estado === "ABIERTA") return "estado-abierta";
    if (estado.estado === "CERRADA") {
        if (estado.resultado === "APROBADA") return "resultado-aprobada";
        if (estado.resultado === "RECHAZADA") return "resultado-rechazada";
        if (estado.resultado === "EMPATADA") return "resultado-empatada";
    }
    return "";
}

function actualizarCabecera(estado) {
    const contenedor = $("estado-global");
    const texto = $("estado-global-texto");
    contenedor.classList.remove("ok", "error");
    if (estado.coordinadorNombre) {
        contenedor.classList.add("ok");
        texto.textContent = `COORDINADOR: ${estado.coordinadorNombre} (P${estado.coordinadorId})`;
    } else {
        contenedor.classList.add("error");
        texto.textContent = "SIN COORDINADOR ACTIVO";
    }
}

function renderizarResumen(estado) {
    const tarjeta = $("tarjeta-decision");
    tarjeta.classList.remove(
        "resultado-aprobada", "resultado-rechazada", "resultado-empatada",
        "resultado-sin-coordinador", "estado-abierta"
    );
    const clase = claseResultado(estado);
    if (clase) tarjeta.classList.add(clase);

    $("insignia-ronda").textContent = estado.ronda > 0 ? `Ronda ${estado.ronda}` : "Ronda —";
    $("decision-resultado").textContent =
        estado.estado === "ABIERTA" ? "EN VOTACIÓN" :
        estado.estado === "CERRADA" ? estado.resultado :
        estado.estado === "SIN_COORDINADOR" ? "SIN COORDINADOR" :
        "PENDIENTE";
    $("decision-mensaje").textContent = estado.mensaje || "—";
    $("insignia-estado").textContent = (estado.estado || "SIN_INICIAR").replace("_", " ");
    $("regla").textContent = estado.regla || "—";

    const coordinador = estado.coordinadorNombre
        ? `${estado.coordinadorNombre} (P${estado.coordinadorId})`
        : "sin coordinador";
    const cierre = estado.cierre ? ` · Cierre: ${estado.cierre}` : "";
    const inicio = estado.inicio ? ` · Inicio: ${estado.inicio}` : "";
    $("decision-meta").textContent = `Coordinador: ${coordinador} · Estado: ${estado.estado}${inicio}${cierre}`;

    $("votos-si").textContent = estado.votosSi;
    $("votos-no").textContent = estado.votosNo;
    $("votos-pendientes").textContent = estado.votosPendientes;

    const activos = Math.max(0, estado.nodosActivos || 0);
    const porcentaje = activos === 0 ? 0 : Math.min(100, Math.round((estado.votosRecibidos / activos) * 100));
    $("barra-progreso").style.width = `${porcentaje}%`;
    $("texto-progreso").textContent = `${estado.votosRecibidos} de ${activos} votos recibidos · ${estado.votosPendientes} pendientes`;

    const sinCoordinador = !estado.coordinadorNombre;
    $("btn-ronda").disabled = sinCoordinador;
    $("btn-cerrar").disabled = estado.estado !== "ABIERTA" || estado.votosRecibidos === 0;
}

function crearTarjetaVoto(voto, estado) {
    const articulo = document.createElement("article");
    articulo.className = "nodo-voto";
    if (!voto.activo) articulo.classList.add("inactivo");
    if (voto.voto === "SI") articulo.classList.add("voto-si");
    if (voto.voto === "NO") articulo.classList.add("voto-no");

    const cabecera = document.createElement("div");
    cabecera.className = "nodo-voto-cabecera";

    const id = document.createElement("span");
    id.className = "nodo-id";
    id.textContent = `P${voto.nodoId}`;
    cabecera.appendChild(id);

    const pastilla = document.createElement("span");
    pastilla.className = "pastilla " + (voto.activo ? "activo" : "inactivo");
    pastilla.textContent = voto.activo ? "Activo" : "Inactivo";
    cabecera.appendChild(pastilla);

    const nombre = document.createElement("div");
    nombre.className = "nodo-nombre";
    nombre.textContent = voto.nodoNombre;

    const descripcion = document.createElement("div");
    descripcion.className = "nodo-descripcion";
    descripcion.textContent = voto.activo
        ? "Nodo participante del consenso"
        : "Nodo inactivo: no puede emitir voto";

    const actual = document.createElement("div");
    actual.className = "voto-actual" + (voto.emitido ? " " + voto.voto.toLowerCase() : "");
    actual.textContent = voto.emitido ? `VOTO ${voto.voto}` : "SIN VOTAR";

    const botones = document.createElement("div");
    botones.className = "botones-voto";
    const bloquear = !voto.activo || !estado.coordinadorNombre || estado.estado !== "ABIERTA";

    ["SI", "NO"].forEach((opcion) => {
        const boton = document.createElement("button");
        boton.type = "button";
        boton.className = "boton-voto " + opcion.toLowerCase();
        if (voto.emitido && voto.voto === opcion) boton.classList.add("seleccionado");
        boton.dataset.nodo = voto.nodoId;
        boton.dataset.voto = opcion;
        boton.textContent = opcion;
        boton.disabled = bloquear;
        botones.appendChild(boton);
    });

    articulo.append(cabecera, nombre, descripcion, actual, botones);
    return articulo;
}

function renderizarVotos(estado) {
    $("votos").replaceChildren(...estado.votos.map((voto) => crearTarjetaVoto(voto, estado)));
}

function renderizarBitacora(estado) {
    const pre = $("bitacora");
    const lineas = estado.bitacora ?? [];
    pre.textContent = lineas.length ? lineas.join("\n") : "Sin eventos de consenso todavía.";
    pre.scrollTop = pre.scrollHeight;
}

function renderizar(estado) {
    ultimoEstado = estado;
    actualizarCabecera(estado);
    renderizarResumen(estado);
    renderizarVotos(estado);
    renderizarBitacora(estado);
    $("reloj").textContent = "Actualizado " + new Date().toLocaleTimeString("es-EC", { hour12: false });
}

function bloquearBotones(bloquear) {
    document.querySelectorAll(".boton-voto, .acciones-consenso .boton").forEach((boton) => {
        boton.disabled = bloquear;
    });
}

async function cargar() {
    try {
        const respuesta = await fetch(`${API}/estado`, { cache: "no-store" });
        if (!respuesta.ok) throw new Error("HTTP " + respuesta.status);
        renderizar(await respuesta.json());
    } catch (error) {
        const contenedor = $("estado-global");
        contenedor.classList.remove("ok");
        contenedor.classList.add("error");
        $("estado-global-texto").textContent = "SIN CONEXIÓN CON ms-coordinador";
    }
}

async function votar(nodoId, voto) {
    bloquearBotones(true);
    try {
        const respuesta = await fetch(`${API}/voto`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ nodoId: Number(nodoId), voto })
        });
        const datos = await respuesta.json();
        if (!respuesta.ok) {
            mostrarError(datos.error || "No se pudo registrar el voto");
            return;
        }
        mostrarError("");
        renderizar(datos);
    } catch (error) {
        mostrarError("No se pudo registrar el voto: " + error.message);
    } finally {
        if (ultimoEstado) renderizarResumen(ultimoEstado);
        if (ultimoEstado) renderizarVotos(ultimoEstado);
    }
}

async function nuevaRonda() {
    bloquearBotones(true);
    try {
        const respuesta = await fetch(`${API}/ronda`, { method: "POST" });
        const datos = await respuesta.json();
        if (!respuesta.ok) {
            mostrarError(datos.error || "No se pudo iniciar la ronda");
            return;
        }
        mostrarError("");
        renderizar(datos);
    } catch (error) {
        mostrarError("No se pudo iniciar la ronda: " + error.message);
    } finally {
        if (ultimoEstado) renderizarResumen(ultimoEstado);
        if (ultimoEstado) renderizarVotos(ultimoEstado);
    }
}

async function cerrarVotacion() {
    bloquearBotones(true);
    try {
        const respuesta = await fetch(`${API}/cerrar`, { method: "POST" });
        const datos = await respuesta.json();
        if (!respuesta.ok) {
            mostrarError(datos.error || "No se pudo cerrar la votación");
            return;
        }
        mostrarError("");
        renderizar(datos);
    } catch (error) {
        mostrarError("No se pudo cerrar la votación: " + error.message);
    } finally {
        if (ultimoEstado) renderizarResumen(ultimoEstado);
        if (ultimoEstado) renderizarVotos(ultimoEstado);
    }
}

$("votos").addEventListener("click", (evento) => {
    const boton = evento.target.closest(".boton-voto");
    if (!boton) return;
    votar(boton.dataset.nodo, boton.dataset.voto);
});

$("btn-ronda").addEventListener("click", nuevaRonda);
$("btn-cerrar").addEventListener("click", cerrarVotacion);

cargar();
setInterval(cargar, INTERVALO);
