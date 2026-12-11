const API = "/coordinador";
const INTERVALO = 2000;

const $ = (id) => document.getElementById(id);

function formatearHora(fecha) {
    return new Date(fecha).toLocaleTimeString("es-EC", { hour12: false });
}

function actualizarEstadoGlobal(estado) {
    const contenedor = $("estado-global");
    const texto = $("estado-global-texto");
    contenedor.classList.remove("ok", "error");
    if (estado.hayCoordinador) {
        contenedor.classList.add("ok");
        texto.textContent = "COORDINADOR ACTIVO · " + estado.coordinadorNombre;
    } else {
        contenedor.classList.add("error");
        texto.textContent = "SIN COORDINADOR ACTIVO";
    }
}

function renderizarResumen(estado) {
    const tarjeta = $("tarjeta-coordinador");
    tarjeta.classList.toggle("sin-coordinador", !estado.hayCoordinador);

    $("coordinador-nombre").textContent = estado.hayCoordinador
        ? estado.coordinadorNombre
        : "Sin coordinador";
    $("coordinador-meta").textContent = estado.hayCoordinador
        ? `P${estado.coordinadorId} · estado ${estado.coordinadorEstado} · elegido ${estado.ultimaEleccion ?? "—"}`
        : "Ningún nodo activo está ejerciendo como coordinador";
    $("insignia-coordinador").textContent = estado.hayCoordinador
        ? `P${estado.coordinadorId}`
        : "—";
    $("nodos-activos").textContent = `${estado.nodosActivos}/${estado.totalNodos}`;
    $("elecciones").textContent = estado.eleccionesRealizadas;
    $("duracion").textContent = `${estado.duracionUltimaEleccionMs} ms`;
    $("ultima-eleccion").textContent = estado.ultimaEleccion
        ? `Última: ${estado.ultimaEleccion}`
        : "Sin elecciones";
    $("msg-election").textContent = estado.mensajesElection;
    $("msg-ok").textContent = estado.mensajesOk;
    $("msg-coordinator").textContent = estado.mensajesCoordinator;
}

function crearNodo(nodo) {
    const articulo = document.createElement("article");
    articulo.className = "nodo";
    if (nodo.esCoordinador) articulo.classList.add("coordinador");
    if (!nodo.activo) articulo.classList.add("inactivo");

    const cabecera = document.createElement("div");
    cabecera.className = "nodo-cabecera";

    const id = document.createElement("span");
    id.className = "nodo-id";
    id.textContent = `P${nodo.id}`;
    cabecera.appendChild(id);

    const pastilla = document.createElement("span");
    pastilla.className = "pastilla " + (nodo.esCoordinador ? "coordinador" : nodo.activo ? "activo" : "inactivo");
    pastilla.textContent = nodo.esCoordinador ? "Coordinador" : nodo.activo ? "Activo" : "Inactivo";
    cabecera.appendChild(pastilla);

    const nombre = document.createElement("div");
    nombre.className = "nodo-nombre";
    nombre.textContent = nodo.nombre;

    const descripcion = document.createElement("div");
    descripcion.className = "nodo-descripcion";
    descripcion.textContent = nodo.descripcion;

    const pie = document.createElement("div");
    pie.className = "nodo-pie";
    const direccion = document.createElement("span");
    direccion.innerHTML = "Host <strong></strong>";
    direccion.querySelector("strong").textContent = `${nodo.host}:${nodo.puerto}`;
    const rol = document.createElement("span");
    rol.innerHTML = "Rol <strong></strong>";
    rol.querySelector("strong").textContent = nodo.rol;
    pie.append(direccion, rol);

    articulo.append(cabecera, nombre, descripcion, pie);
    return articulo;
}

function renderizarNodos(estado) {
    const contenedor = $("nodos");
    contenedor.replaceChildren(...estado.nodos.map(crearNodo));
}

function renderizarBitacora(estado) {
    const consola = $("consola");
    const pre = $("bitacora");
    const lineas = estado.bitacora ?? [];
    pre.textContent = lineas.length ? lineas.join("\n") : "Sin eventos todavía.";
    consola.scrollTop = consola.scrollHeight;
    pre.scrollTop = pre.scrollHeight;
}

function renderizar(estado) {
    actualizarEstadoGlobal(estado);
    renderizarResumen(estado);
    renderizarNodos(estado);
    renderizarBitacora(estado);
    $("reloj").textContent = "Actualizado " + new Date().toLocaleTimeString("es-EC", { hour12: false });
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

async function forzarEleccion() {
    const boton = $("btn-eleccion");
    boton.disabled = true;
    boton.textContent = "Eligiendo…";
    try {
        const respuesta = await fetch(`${API}/eleccion`, { method: "POST" });
        if (!respuesta.ok) throw new Error("HTTP " + respuesta.status);
        renderizar((await respuesta.json()).estado);
    } catch (error) {
        $("estado-global-texto").textContent = "No se pudo ejecutar la elección";
    } finally {
        boton.disabled = false;
        boton.textContent = "Forzar elección";
    }
}

$("btn-eleccion").addEventListener("click", forzarEleccion);
$("btn-actualizar").addEventListener("click", cargar);
cargar();
setInterval(cargar, INTERVALO);
