const API = "/bizantino";
const INTERVALO = 10000;

const $ = (id) => document.getElementById(id);
let ocupado = false;

function texto(valor) {
    return valor == null || valor === "" ? "—" : String(valor);
}

function elemento(etiqueta, clase, contenido) {
    const nodo = document.createElement(etiqueta);
    if (clase) nodo.className = clase;
    if (contenido != null) nodo.textContent = contenido;
    return nodo;
}

function mostrarError(mensaje) {
    $("nota-error").textContent = mensaje || "";
}

function claseDecision(decision) {
    if (decision === "APROBADA") return "aprobada";
    if (decision === "RECHAZADA") return "rechazada";
    return "empatada";
}

function pillDecision(decision) {
    return elemento("span", "pill " + claseDecision(decision), texto(decision));
}

function listaBizantinos(bizantinos) {
    return bizantinos && bizantinos.length ? bizantinos.join(", ") : "Ninguno";
}

function actualizarCabecera(comparacion) {
    const contenedor = $("estado-global");
    const textoEstado = $("estado-global-texto");
    contenedor.classList.remove("ok", "error");
    if (comparacion.coordinadorNombre) {
        contenedor.classList.add("ok");
        textoEstado.textContent = `COORDINADOR: ${comparacion.coordinadorNombre} (P${comparacion.coordinadorId})`;
    } else {
        contenedor.classList.add("error");
        textoEstado.textContent = "SIN COORDINADOR ACTIVO";
    }
}

function escenariosTolerados(comparacion) {
    return (comparacion.escenarios || [])
        .filter((e) => e.consensoEnTodasLasVariantes)
        .map((e) => e.f)
        .sort((a, b) => a - b);
}

function renderizarVeredicto(comparacion) {
    const tarjeta = $("tarjeta-veredicto");
    tarjeta.classList.remove("veredicto-ok", "veredicto-parcial", "veredicto-error");

    const tolerados = escenariosTolerados(comparacion);
    const maximo = tolerados.length ? tolerados[tolerados.length - 1] : null;
    const fallidos = (comparacion.escenarios || [])
        .filter((e) => !e.consensoEnTodasLasVariantes)
        .map((e) => e.f);

    let titulo;
    let mensaje;
    if (maximo == null) {
        tarjeta.classList.add("veredicto-error");
        titulo = "SIN CONSENSO";
        mensaje = "Ningún escenario alcanzó consenso entre los nodos honestos.";
    } else if (fallidos.length === 0) {
        tarjeta.classList.add("veredicto-ok");
        titulo = `TOLERA f = ${maximo}`;
        mensaje = `Con N = ${comparacion.totalNodos}, el consenso se mantiene en todos los escenarios comparados.`;
    } else {
        tarjeta.classList.add("veredicto-parcial");
        titulo = `TOLERA HASTA f = ${maximo}`;
        mensaje = `Con N = ${comparacion.totalNodos}, el consenso se mantiene con f = ${tolerados.join(" y ")}; `
            + `con f = ${fallidos.join(" y ")} la mayoría honesta ya no basta.`;
    }

    $("veredicto-global").textContent = titulo;
    $("veredicto-mensaje").textContent = mensaje;
    $("insignia-generado").textContent = comparacion.generado ? `Generado ${comparacion.generado}` : "—";

    const coordinador = comparacion.coordinadorNombre
        ? `${comparacion.coordinadorNombre} (P${comparacion.coordinadorId})`
        : "sin coordinador";
    $("veredicto-meta").textContent = `Coordinador: ${coordinador} · N = ${comparacion.totalNodos}`
        + ` · Decisión: ${comparacion.decision}`;
    $("regla").textContent = texto(comparacion.regla);
    $("insignia-n").textContent = `N = ${comparacion.totalNodos}`;
}

function renderizarBftLista(comparacion) {
    const contenedor = $("bft-lista");
    contenedor.replaceChildren();

    (comparacion.escenarios || []).forEach((escenario) => {
        const fila = elemento("div", "bft-item");
        const titulo = elemento("div", "bft-item-titulo");
        titulo.appendChild(elemento("strong", null, `f = ${escenario.f}`));
        titulo.appendChild(elemento("span", null,
            `${escenario.nodosHonestos} honestos · 3f+1 = ${escenario.minimoRequerido}`));
        fila.appendChild(titulo);

        const formula = elemento("span", "bft-formula " + (escenario.cumpleBft ? "ok" : "no"),
            `${comparacion.totalNodos} ${escenario.cumpleBft ? "≥" : "<"} ${escenario.minimoRequerido}`
            + ` ${escenario.cumpleBft ? "✓" : "✗"}`);
        fila.appendChild(formula);
        fila.appendChild(elemento("span", "pill " + (escenario.consensoEnTodasLasVariantes ? "consenso" : "sin-consenso"),
            escenario.consensoEnTodasLasVariantes ? "CONSENSO" : "SIN CONSENSO"));
        contenedor.appendChild(fila);
    });
}

function crearCeldaVariante(variante) {
    const celda = elemento("div", "celda-variante");
    celda.appendChild(elemento("span", "decision", texto(variante.decisionCoordinador)));
    celda.appendChild(elemento("span", "votos",
        `${variante.votosSiCoordinador} SI / ${variante.votosNoCoordinador} NO`));
    celda.appendChild(elemento("span", "marca " + (variante.consensoAlcanzado ? "ok" : "no"),
        variante.consensoAlcanzado ? "CONSENSO ✓" : "SIN CONSENSO ✗"));
    return celda;
}

function renderizarTabla(comparacion) {
    const tabla = $("tabla-comparacion");
    tabla.replaceChildren();

    const thead = document.createElement("thead");
    const filaCabecera = document.createElement("tr");
    ["f", "Bizantinos", "Honestos", "N ≥ 3f+1", "Variante A", "Variante B", "Veredicto"]
        .forEach((titulo) => filaCabecera.appendChild(elemento("th", null, titulo)));
    thead.appendChild(filaCabecera);
    tabla.appendChild(thead);

    const tbody = document.createElement("tbody");
    (comparacion.escenarios || []).forEach((escenario) => {
        const fila = document.createElement("tr");
        if (!escenario.consensoEnTodasLasVariantes) fila.classList.add("fila-sin-consenso");

        const celdaF = document.createElement("th");
        celdaF.appendChild(elemento("span", "f-badge", `f=${escenario.f}`));
        celdaF.appendChild(document.createTextNode(escenario.f === 0 ? "Sin bizantinos" : "Con bizantinos"));
        fila.appendChild(celdaF);

        fila.appendChild(elemento("td", "celda-bizantinos", listaBizantinos(escenario.nodosBizantinos)));
        fila.appendChild(elemento("td", null, String(escenario.nodosHonestos)));
        fila.appendChild(elemento("td", null,
            `${comparacion.totalNodos} ${escenario.cumpleBft ? "≥" : "<"} ${escenario.minimoRequerido}`
            + ` ${escenario.cumpleBft ? "✓" : "✗"}`));

        const porVariante = new Map((escenario.variantes || []).map((v) => [v.variante, v]));
        ["A", "B"].forEach((letra) => {
            const variante = porVariante.get(letra);
            const celda = document.createElement("td");
            celda.appendChild(variante ? crearCeldaVariante(variante) : elemento("span", null, "—"));
            fila.appendChild(celda);
        });

        const celdaVeredicto = document.createElement("td");
        celdaVeredicto.appendChild(elemento("span",
            "pill " + (escenario.consensoEnTodasLasVariantes ? "consenso" : "sin-consenso"),
            escenario.veredicto));
        fila.appendChild(celdaVeredicto);

        tbody.appendChild(fila);
    });
    tabla.appendChild(tbody);
}

function crearHonesto(linea) {
    const [izquierda, resultado] = String(linea).split(" → ");
    const partes = izquierda.split(" ");
    const id = partes.shift() || izquierda;
    const nombre = partes.join(" ");

    const fila = elemento("div", "honesto-resultado");
    const etiqueta = elemento("span", null, id);
    if (nombre) etiqueta.appendChild(document.createTextNode(` · ${nombre}`));
    fila.appendChild(etiqueta);
    fila.appendChild(elemento("span", "resultado " + claseDecision(resultado), texto(resultado)));
    return fila;
}

function crearVariante(variante) {
    const bloque = elemento("div", "variante-bloque " + (variante.consensoAlcanzado ? "ok" : "no"));

    const cabecera = elemento("div", "variante-cabecera");
    cabecera.appendChild(elemento("span", "variante-nombre", `Variante ${variante.variante}`));
    cabecera.appendChild(pillDecision(variante.decisionCoordinador));
    bloque.appendChild(cabecera);

    const votos = elemento("div", "variante-votos");
    votos.appendChild(document.createTextNode(String(variante.votosSiCoordinador)));
    votos.appendChild(elemento("small", null, " SI"));
    votos.appendChild(document.createTextNode(" / "));
    votos.appendChild(document.createTextNode(String(variante.votosNoCoordinador)));
    votos.appendChild(elemento("small", null, " NO"));
    bloque.appendChild(votos);

    bloque.appendChild(elemento("div", "variante-consenso " + (variante.consensoAlcanzado ? "ok" : "no"),
        variante.consensoAlcanzado
            ? "Consenso entre honestos: SÍ"
            : "Consenso entre honestos: NO · los honestos divergen"));

    const honestos = elemento("div", "variante-honestos");
    honestos.appendChild(elemento("div", "variante-label", "Resultado de los nodos honestos"));
    (variante.resultadosHonestos || []).forEach((linea) => honestos.appendChild(crearHonesto(linea)));
    bloque.appendChild(honestos);

    const pie = elemento("div", "variante-pie");
    pie.appendChild(elemento("span", variante.inconsistencias ? "alerta" : null,
        `Inconsistencias: ${variante.inconsistencias}`));
    pie.appendChild(elemento("span", variante.divergencias ? "alerta" : null,
        `Divergencias: ${variante.divergencias}`));
    bloque.appendChild(pie);

    if (variante.detalleInconsistencias && variante.detalleInconsistencias.length) {
        const detalles = document.createElement("details");
        detalles.className = "variante-detalle";
        const resumen = document.createElement("summary");
        resumen.textContent = `Ver inconsistencias (${variante.detalleInconsistencias.length})`;
        detalles.appendChild(resumen);
        variante.detalleInconsistencias.forEach((inconsistencia) => {
            detalles.appendChild(elemento("p", null, inconsistencia.descripcion));
        });
        bloque.appendChild(detalles);
    }

    if (variante.detalleDivergencias && variante.detalleDivergencias.length) {
        const detalles = document.createElement("details");
        detalles.className = "variante-detalle";
        const resumen = document.createElement("summary");
        resumen.textContent = `Ver divergencias (${variante.detalleDivergencias.length})`;
        detalles.appendChild(resumen);
        variante.detalleDivergencias.forEach((divergencia) => {
            detalles.appendChild(elemento("p", "divergencia", divergencia));
        });
        bloque.appendChild(detalles);
    }

    return bloque;
}

function crearEscenario(comparacion, escenario) {
    const articulo = elemento("article", "escenario " + (escenario.consensoEnTodasLasVariantes ? "ok" : "no"));

    const cabecera = elemento("div", "escenario-cabecera");
    const titulo = elemento("div", "escenario-titulo");
    titulo.appendChild(elemento("span", "f-badge", `f=${escenario.f}`));
    const bloqueTitulo = document.createElement("div");
    const nombre = escenario.f === 0
        ? "Sin nodos bizantinos"
        : `Bizantinos: ${listaBizantinos(escenario.nodosBizantinos)}`;
    bloqueTitulo.appendChild(elemento("h3", null, nombre));
    bloqueTitulo.appendChild(elemento("p", null,
        `${escenario.nodosHonestos} nodos honestos · mínimo 3f+1 = ${escenario.minimoRequerido}`));
    titulo.appendChild(bloqueTitulo);
    cabecera.appendChild(titulo);
    cabecera.appendChild(elemento("span",
        "pill " + (escenario.consensoEnTodasLasVariantes ? "consenso" : "sin-consenso"),
        escenario.veredicto));
    articulo.appendChild(cabecera);

    articulo.appendChild(elemento("p", "escenario-explicacion", escenario.explicacion));

    const metricas = elemento("div", "escenario-metricas");
    metricas.appendChild(elemento("span", "metrica", `N = ${comparacion.totalNodos}`));
    metricas.appendChild(elemento("span", "metrica", `Honestos = ${escenario.nodosHonestos}`));
    metricas.appendChild(elemento("span", "metrica " + (escenario.cumpleBft ? "ok" : "no"),
        `N ${escenario.cumpleBft ? "≥" : "<"} 3f+1 = ${escenario.minimoRequerido}`));
    metricas.appendChild(elemento("span", "metrica", `Variantes evaluadas: ${(escenario.variantes || []).length}`));
    articulo.appendChild(metricas);

    const variantes = elemento("div", "variantes-grid");
    (escenario.variantes || []).forEach((variante) => variantes.appendChild(crearVariante(variante)));
    articulo.appendChild(variantes);

    return articulo;
}

function renderizarEscenarios(comparacion) {
    const contenedor = $("escenarios");
    const escenarios = comparacion.escenarios || [];
    $("detalle-resumen").textContent = `${escenarios.length} escenarios · 2 variantes cada uno`;
    if (!escenarios.length) {
        contenedor.replaceChildren(elemento("div", "vacio", "No hay escenarios para mostrar."));
        return;
    }
    contenedor.replaceChildren(...escenarios.map((e) => crearEscenario(comparacion, e)));
}

function renderizarConclusiones(comparacion) {
    const contenedor = $("conclusiones");
    contenedor.replaceChildren();
    (comparacion.conclusiones || []).forEach((linea, indice) => {
        const item = elemento("div", "conclusion");
        item.appendChild(elemento("span", "numero", String(indice + 1)));
        item.appendChild(elemento("span", null, linea));
        contenedor.appendChild(item);
    });

    const recomendacion = $("recomendacion");
    recomendacion.replaceChildren();
    recomendacion.appendChild(elemento("span", "etiqueta", "Recomendación"));
    recomendacion.appendChild(document.createTextNode(texto(comparacion.recomendacion)));
}

function renderizarEvidencia(comparacion) {
    const lineas = [];
    lineas.push("$ curl -s http://localhost:8086/bizantino/comparacion");
    lineas.push("");
    lineas.push(`Coordinador: ${comparacion.coordinadorNombre} (P${comparacion.coordinadorId})`
        + ` · N = ${comparacion.totalNodos} · generado ${comparacion.generado}`);
    lineas.push(`Decisión: ${comparacion.decision}`);
    lineas.push(`Regla: ${comparacion.regla}`);
    lineas.push("");

    (comparacion.escenarios || []).forEach((escenario) => {
        lineas.push(`f=${escenario.f} · bizantinos: ${listaBizantinos(escenario.nodosBizantinos)}`
            + ` · honestos: ${escenario.nodosHonestos}`
            + ` · 3f+1=${escenario.minimoRequerido}`
            + ` · N≥3f+1: ${escenario.cumpleBft ? "SÍ" : "NO"}`
            + ` → ${escenario.veredicto}`);
        (escenario.variantes || []).forEach((variante) => {
            lineas.push(`  Variante ${variante.variante}: ${variante.decisionCoordinador}`
                + ` (${variante.votosSiCoordinador}/${variante.votosNoCoordinador})`
                + ` · consenso: ${variante.consensoAlcanzado ? "SÍ" : "NO"}`
                + ` · inconsistencias: ${variante.inconsistencias}`
                + ` · divergencias: ${variante.divergencias}`);
        });
        lineas.push("");
    });

    lineas.push(`Recomendación: ${comparacion.recomendacion}`);
    $("evidencia").textContent = lineas.join("\n");
}

function renderizar(comparacion) {
    actualizarCabecera(comparacion);
    renderizarVeredicto(comparacion);
    renderizarBftLista(comparacion);
    renderizarTabla(comparacion);
    renderizarEscenarios(comparacion);
    renderizarConclusiones(comparacion);
    renderizarEvidencia(comparacion);
    $("reloj").textContent = "Actualizado " + new Date().toLocaleTimeString("es-EC", { hour12: false });
}

async function cargar() {
    if (ocupado) return;
    ocupado = true;
    $("btn-recalcular").disabled = true;
    mostrarError("");
    try {
        const respuesta = await fetch(`${API}/comparacion`, { cache: "no-store" });
        const datos = await respuesta.json();
        if (!respuesta.ok) throw new Error(datos.error || `HTTP ${respuesta.status}`);
        renderizar(datos);
    } catch (error) {
        mostrarError("No se pudo cargar la comparación: " + error.message);
        $("evidencia").textContent = "Error al consultar GET /bizantino/comparacion\n\n" + error.message;
    } finally {
        ocupado = false;
        $("btn-recalcular").disabled = false;
    }
}

$("btn-recalcular").addEventListener("click", cargar);

cargar();
setInterval(cargar, INTERVALO);
