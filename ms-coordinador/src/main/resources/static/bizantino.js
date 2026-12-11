const API = "/bizantino";
const INTERVALO = 3000;

const $ = (id) => document.getElementById(id);
let fSeleccionada = 2;
let estadoActual = null;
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

function claseResultado(estado) {
    if (!estado.coordinadorNombre) return "resultado-sin-coordinador";
    if (estado.ronda === 0) return "";
    if (!estado.consensoAlcanzado) return "resultado-divergente";
    if (estado.decisionFinal === "APROBADA") return "resultado-aprobada";
    if (estado.decisionFinal === "RECHAZADA") return "resultado-rechazada";
    if (estado.decisionFinal === "EMPATADA") return "resultado-empatada";
    return "";
}

function actualizarCabecera(estado) {
    const contenedor = $("estado-global");
    const textoEstado = $("estado-global-texto");
    contenedor.classList.remove("ok", "error");
    if (estado.coordinadorNombre) {
        contenedor.classList.add("ok");
        textoEstado.textContent = `COORDINADOR: ${estado.coordinadorNombre} (P${estado.coordinadorId})`;
    } else {
        contenedor.classList.add("error");
        textoEstado.textContent = "SIN COORDINADOR ACTIVO";
    }
}

function renderizarResumen(estado) {
    const tarjeta = $("tarjeta-decision");
    tarjeta.classList.remove(
        "resultado-aprobada", "resultado-rechazada", "resultado-empatada",
        "resultado-divergente", "resultado-sin-coordinador"
    );
    const clase = claseResultado(estado);
    if (clase) tarjeta.classList.add(clase);

    $("insignia-ronda").textContent = estado.ronda > 0
        ? `Ronda ${estado.ronda} · variante ${estado.variante}`
        : "Ronda —";
    $("decision-final").textContent = estado.ronda === 0 ? "PENDIENTE" : texto(estado.decisionFinal);
    $("decision-mensaje").textContent = texto(estado.mensaje);
    $("regla").textContent = texto(estado.regla);

    const coordinador = estado.coordinadorNombre
        ? `${estado.coordinadorNombre} (P${estado.coordinadorId})`
        : "sin coordinador";
    const marcas = [
        `Coordinador: ${coordinador}`,
        `Estado: ${estado.estado}`
    ];
    if (estado.inicio) marcas.push(`Inicio: ${estado.inicio}`);
    if (estado.cierre) marcas.push(`Cierre: ${estado.cierre}`);
    $("decision-meta").textContent = marcas.join(" · ");

    $("metric-n").textContent = estado.totalNodos;
    $("metric-f").textContent = estado.f;
    $("metric-honestos").textContent = estado.nodosHonestos;
    $("metric-minimo").textContent = estado.minimoRequerido;

    $("insignia-quorum").textContent = estado.cumpleBft ? "CUMPLE" : "NO CUMPLE";
    const quorum = $("quorum-estado");
    quorum.classList.remove("ok", "error");
    quorum.classList.add(estado.cumpleBft ? "ok" : "error");
    quorum.textContent = `N = ${estado.totalNodos} · f = ${estado.f} · 3f+1 = ${estado.minimoRequerido}`
        + ` → ${estado.cumpleBft ? "se cumple N ≥ 3f+1" : "no se cumple N ≥ 3f+1"}`;

    const consenso = $("consenso-estado");
    consenso.classList.remove("ok", "error");
    if (estado.ronda === 0) {
        consenso.textContent = "Sin ronda ejecutada todavía.";
    } else {
        consenso.classList.add(estado.consensoAlcanzado ? "ok" : "error");
        consenso.textContent = `Consenso entre nodos honestos: ${estado.consensoAlcanzado ? "SÍ" : "NO"}`
            + ` · Decisión del coordinador: ${estado.decisionFinal}`
            + ` (${estado.votosSiCoordinador} SI / ${estado.votosNoCoordinador} NO)`;
    }

    $("variante").textContent = estado.variante;
    $("btn-ronda").disabled = !estado.coordinadorNombre;
    $("btn-cinco").disabled = !estado.coordinadorNombre;
}

function crearNodo(nodo) {
    const articulo = elemento("article", "nodo" + (nodo.bizantino ? " bizantino" : ""));

    const cabecera = elemento("div", "nodo-cabecera");
    cabecera.appendChild(elemento("span", "nodo-id", `P${nodo.id}`));
    cabecera.appendChild(elemento("span", "pastilla " + (nodo.bizantino ? "bizantino" : "honesto"), nodo.rol));
    articulo.appendChild(cabecera);

    articulo.appendChild(elemento("div", "nodo-nombre", nodo.nombre));
    articulo.appendChild(elemento("div", "nodo-descripcion", texto(nodo.descripcion)));

    const plan = elemento("div", "plan-voto");
    if (nodo.bizantino) {
        plan.appendChild(elemento("span", "plan-linea si", `SI → ${(nodo.enviaSiA || []).join(", ") || "nadie"}`));
        plan.appendChild(elemento("span", "plan-linea no", `NO → ${(nodo.enviaNoA || []).join(", ") || "nadie"}`));
    } else {
        plan.appendChild(elemento("span", "plan-linea si", "SI → todos los nodos"));
    }
    articulo.appendChild(plan);

    const pie = elemento("div", "nodo-pie");
    pie.appendChild(elemento("span", null, nodo.bizantino ? "Voto inconsistente" : "Voto consistente"));
    if (nodo.esCoordinador) {
        pie.appendChild(elemento("strong", null, "COORDINADOR"));
    } else {
        pie.appendChild(elemento("strong", null, nodo.activo ? "ACTIVO" : "INACTIVO"));
    }
    articulo.appendChild(pie);
    return articulo;
}

function renderizarNodos(estado) {
    const contenedor = $("nodos");
    if (!estado.nodos || estado.nodos.length === 0) {
        contenedor.replaceChildren(elemento("div", "vacio", "No hay nodos configurados."));
        return;
    }
    contenedor.replaceChildren(...estado.nodos.map(crearNodo));
}

function renderizarMatriz(estado) {
    const tabla = $("matriz");
    tabla.replaceChildren();
    const nodos = estado.nodos || [];

    const thead = document.createElement("thead");
    const filaCabecera = document.createElement("tr");
    filaCabecera.appendChild(elemento("th", null, "Emisor \\ Receptor"));
    nodos.forEach((nodo) => filaCabecera.appendChild(elemento("th", null, `P${nodo.id} · ${nodo.nombre}`)));
    thead.appendChild(filaCabecera);
    tabla.appendChild(thead);

    const tbody = document.createElement("tbody");
    if (!estado.envios || estado.envios.length === 0) {
        const fila = document.createElement("tr");
        const celda = elemento("td", "vacio", "Ejecuta una ronda para generar la matriz de votos.");
        celda.colSpan = nodos.length + 1;
        fila.appendChild(celda);
        tbody.appendChild(fila);
        tabla.appendChild(tbody);
        return;
    }

    const votos = new Map();
    estado.envios.forEach((envio) => {
        votos.set(`${envio.emisorId}-${envio.destinatarioId}`, envio.voto);
    });

    nodos.forEach((emisor) => {
        const fila = document.createElement("tr");
        if (emisor.bizantino) fila.classList.add("fila-bizantina");

        const celdaEmisor = document.createElement("th");
        celdaEmisor.appendChild(document.createTextNode(`P${emisor.id} · ${emisor.nombre}`));
        if (emisor.bizantino) celdaEmisor.appendChild(elemento("span", "marca-b", "BIZANTINO"));
        fila.appendChild(celdaEmisor);

        nodos.forEach((destinatario) => {
            const voto = votos.get(`${emisor.id}-${destinatario.id}`);
            fila.appendChild(elemento("td", voto === "SI" ? "celda-si" : "celda-no", voto || "—"));
        });
        tbody.appendChild(fila);
    });

    tabla.appendChild(tbody);
}

function clasePillResultado(resultado) {
    if (resultado === "APROBADA") return "aprobada";
    if (resultado === "RECHAZADA") return "rechazada";
    return "empatada";
}

function crearObservacion(observacion) {
    const clase = "observacion"
        + (observacion.esCoordinador ? " coordinador" : "")
        + (observacion.bizantino ? " bizantino" : "")
        + (!observacion.bizantino && !observacion.coincideConCoordinador && observacion.resultado ? " diverge" : "");
    const articulo = elemento("article", clase);

    const cabecera = elemento("div", "observacion-cabecera");
    cabecera.appendChild(elemento("span", "nodo-id", `P${observacion.nodoId}`));

    const titulo = elemento("div", "observacion-titulo");
    titulo.appendChild(elemento("div", "observacion-nombre", observacion.nodoNombre));
    const rol = [];
    rol.push(observacion.bizantino ? "BIZANTINO" : "HONESTO");
    if (observacion.esCoordinador) rol.push("COORDINADOR");
    titulo.appendChild(elemento("div", "observacion-rol", rol.join(" · ")));
    cabecera.appendChild(titulo);

    cabecera.appendChild(elemento("span", "resultado-pill " + clasePillResultado(observacion.resultado), observacion.resultado));
    articulo.appendChild(cabecera);

    const recibidos = elemento("div", "recibidos");
    (observacion.recibidos || []).forEach((voto) => {
        const claseVoto = voto.voto === "SI" ? "recibido si" : "recibido no";
        recibidos.appendChild(elemento("span", claseVoto, `P${voto.emisorId}=${voto.voto}`));
    });
    articulo.appendChild(recibidos);

    const pie = elemento("div", "observacion-pie");
    pie.appendChild(elemento("div", "observacion-conteo", `${observacion.votosSi} SI · ${observacion.votosNo} NO`));
    let coincide;
    let claseCoincide;
    if (observacion.bizantino) {
        coincide = "Nodo bizantino: envía votos distintos";
        claseCoincide = "coincide no";
    } else if (observacion.esCoordinador) {
        coincide = "Es el coordinador que decide";
        claseCoincide = "coincide ok";
    } else if (observacion.coincideConCoordinador) {
        coincide = "Coincide con el coordinador";
        claseCoincide = "coincide ok";
    } else {
        coincide = "DIVERGE del coordinador";
        claseCoincide = "coincide no";
    }
    pie.appendChild(elemento("span", claseCoincide, coincide));
    articulo.appendChild(pie);
    return articulo;
}

function renderizarObservaciones(estado) {
    const contenedor = $("observaciones");
    if (!estado.observaciones || estado.observaciones.length === 0) {
        contenedor.replaceChildren(elemento("div", "vacio", "Ejecuta una ronda para ver lo que recibió cada nodo."));
        return;
    }
    contenedor.replaceChildren(...estado.observaciones.map(crearObservacion));
}

function crearInconsistencia(inconsistencia) {
    const articulo = elemento("article", "inconsistencia");
    const cabecera = elemento("div", "inconsistencia-cabecera");
    cabecera.appendChild(elemento("span", "nodo-id", `P${inconsistencia.nodoId}`));
    cabecera.appendChild(elemento("strong", null, inconsistencia.nodoNombre));
    articulo.appendChild(cabecera);

    articulo.appendChild(elemento("p", null, inconsistencia.descripcion));

    const chips = elemento("div", "chips-voto");
    chips.appendChild(elemento("span", "chip-voto si", `SI → ${(inconsistencia.destinatariosSi || []).join(", ")}`));
    chips.appendChild(elemento("span", "chip-voto no", `NO → ${(inconsistencia.destinatariosNo || []).join(", ")}`));
    articulo.appendChild(chips);
    return articulo;
}

function renderizarInconsistencias(estado) {
    const contenedor = $("inconsistencias");
    const divergencias = $("divergencias");
    contenedor.replaceChildren();
    divergencias.replaceChildren();

    $("insignia-inconsistencias").textContent = String((estado.inconsistencias || []).length);

    if (estado.ronda === 0) {
        contenedor.appendChild(elemento("div", "vacio", "Ejecuta una ronda para detectar equivocaciones bizantinas."));
        return;
    }

    if (!estado.inconsistencias || estado.inconsistencias.length === 0) {
        contenedor.appendChild(elemento("div", "vacio",
            "No se detectaron inconsistencias: ningún nodo envió votos distintos a destinatarios distintos."));
    } else {
        contenedor.replaceChildren(...estado.inconsistencias.map(crearInconsistencia));
    }

    if (estado.divergencias && estado.divergencias.length > 0) {
        divergencias.appendChild(elemento("div", "divergencias-titulo", "Divergencias entre nodos honestos"));
        estado.divergencias.forEach((linea) => divergencias.appendChild(elemento("div", "divergencia", linea)));
    } else {
        divergencias.appendChild(elemento("div", "divergencias-titulo", "Divergencias entre nodos honestos"));
        divergencias.appendChild(elemento("div", "vacio", "Los nodos honestos coincidieron en el mismo resultado."));
    }
}

function renderizarHistorial(estado) {
    const tabla = $("historial");
    tabla.replaceChildren();

    const thead = document.createElement("thead");
    const filaCabecera = document.createElement("tr");
    ["#", "Variante", "f", "Bizantinos", "Coordinador", "Decisión", "Votos coord.", "Consenso", "Inconsistencias", "Fecha"]
        .forEach((titulo) => filaCabecera.appendChild(elemento("th", null, titulo)));
    thead.appendChild(filaCabecera);
    tabla.appendChild(thead);

    const tbody = document.createElement("tbody");
    const historial = estado.historial || [];
    $("historial-resumen").textContent = historial.length === 0
        ? "Sin rondas ejecutadas"
        : `${historial.length} ronda${historial.length === 1 ? "" : "s"} registrada${historial.length === 1 ? "" : "s"}`;

    if (historial.length === 0) {
        const fila = document.createElement("tr");
        const celda = elemento("td", "vacio", "Todavía no se ejecutaron rondas.");
        celda.colSpan = 10;
        fila.appendChild(celda);
        tbody.appendChild(fila);
        tabla.appendChild(tbody);
        return;
    }

    historial.forEach((resumen) => {
        const fila = document.createElement("tr");
        fila.appendChild(elemento("td", null, String(resumen.ronda)));
        fila.appendChild(elemento("td", null, resumen.variante));
        fila.appendChild(elemento("td", null, String(resumen.f)));
        fila.appendChild(elemento("td", null, (resumen.nodosBizantinos || []).join(", ") || "—"));
        fila.appendChild(elemento("td", null, resumen.coordinador));
        const decision = elemento("td", resumen.decisionCoordinador === "APROBADA" ? "si"
            : resumen.decisionCoordinador === "RECHAZADA" ? "no" : null, resumen.decisionCoordinador);
        fila.appendChild(decision);
        fila.appendChild(elemento("td", null, `${resumen.votosSiCoordinador}/${resumen.votosNoCoordinador}`));
        fila.appendChild(elemento("td", resumen.consensoAlcanzado ? "si" : "no", resumen.consensoAlcanzado ? "SÍ" : "NO"));
        fila.appendChild(elemento("td", null, String(resumen.inconsistencias)));
        fila.appendChild(elemento("td", null, resumen.fecha));
        tbody.appendChild(fila);
    });

    tabla.appendChild(tbody);
}

function renderizarBitacora(estado) {
    const pre = $("bitacora");
    const lineas = estado.bitacora || [];
    pre.textContent = lineas.length ? lineas.join("\n") : "Sin eventos de consenso bizantino todavía.";
    pre.scrollTop = pre.scrollHeight;
}

function renderizar(estado) {
    estadoActual = estado;
    actualizarCabecera(estado);
    renderizarResumen(estado);
    renderizarNodos(estado);
    renderizarMatriz(estado);
    renderizarObservaciones(estado);
    renderizarInconsistencias(estado);
    renderizarHistorial(estado);
    renderizarBitacora(estado);
    $("reloj").textContent = "Actualizado " + new Date().toLocaleTimeString("es-EC", { hour12: false });
}

function bloquear(valor) {
    document.querySelectorAll("#btn-ronda, #btn-cinco, .chip-f").forEach((boton) => {
        boton.disabled = valor;
    });
}

async function cargar() {
    if (ocupado) return;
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

async function ejecutarRonda(bizantinos) {
    if (ocupado) return;
    ocupado = true;
    bloquear(true);
    mostrarError("");
    try {
        const respuesta = await fetch(`${API}/ronda`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ bizantinos })
        });
        const datos = await respuesta.json();
        if (!respuesta.ok) {
            mostrarError(datos.error || "No se pudo ejecutar la ronda");
            return;
        }
        renderizar(datos);
    } catch (error) {
        mostrarError("No se pudo ejecutar la ronda: " + error.message);
    } finally {
        ocupado = false;
        bloquear(false);
        if (estadoActual) renderizar(estadoActual);
    }
}

async function ejecutarVarias(cantidad, bizantinos) {
    if (ocupado) return;
    ocupado = true;
    bloquear(true);
    mostrarError("");
    try {
        for (let i = 0; i < cantidad; i++) {
            const respuesta = await fetch(`${API}/ronda`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ bizantinos })
            });
            const datos = await respuesta.json();
            if (!respuesta.ok) {
                mostrarError((datos.error || "No se pudo ejecutar la ronda") + ` (ronda ${i + 1})`);
                break;
            }
            renderizar(datos);
        }
    } catch (error) {
        mostrarError("No se pudieron ejecutar las rondas: " + error.message);
    } finally {
        ocupado = false;
        bloquear(false);
        if (estadoActual) renderizar(estadoActual);
    }
}

$("selector-f").addEventListener("click", (evento) => {
    const boton = evento.target.closest(".chip-f");
    if (!boton) return;
    fSeleccionada = Number(boton.dataset.f);
    document.querySelectorAll(".chip-f").forEach((chip) => {
        chip.classList.toggle("activo", chip === boton);
    });
    mostrarError("");
});

$("btn-ronda").addEventListener("click", () => ejecutarRonda(fSeleccionada));
$("btn-cinco").addEventListener("click", () => ejecutarVarias(5, fSeleccionada));

cargar();
setInterval(cargar, INTERVALO);
