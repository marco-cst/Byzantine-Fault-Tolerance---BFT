# APE11 · Tolerancia a fallas bizantinas — Guía de ejecución y documentación

Este es el **segundo README de la raíz del repositorio**. Mientras el
[`README.md`](README.md) describe el KDS completo (microservicios, autenticación,
Gateway y métricas), este documento se concentra en el trabajo de la **Práctica
11 (APE11)**: qué se construyó, cómo se ejecuta, cómo se prueba y dónde quedó
cada evidencia.

- **Módulo principal:** `ms-coordinador`
- **Puerto:** `8086`
- **Escenario:** KDS completo en **una sola máquina** con Docker Compose
- **Fases cubiertas:** 1 (coordinador Bully), 2 (consenso simple), 3 (nodos
  bizantinos) y 4 (comparación BFT con 0, 1 y 2 bizantinos)

> **Nota:** todo el trabajo de APE11 quedó en el árbol de trabajo. **No se hizo
> ningún `git commit`.**

---

## 1. Qué se construyó

| Fase | Objetivo | Panel | API principal | Informe |
|---|---|---|---|---|
| 1 | Elegir un coordinador con Bully y detectar fallas por TCP | <http://localhost:8086/> | `GET /coordinador/estado` | [`docs/ape11-fase1/INFORME_FASE1.md`](docs/ape11-fase1/INFORME_FASE1.md) |
| 2 | Consenso simple sobre “Aprobar Transacción” con votos `SI`/`NO` | <http://localhost:8086/consenso> | `GET /consenso/estado` | [`docs/ape11-fase2/INFORME_FASE2.md`](docs/ape11-fase2/INFORME_FASE2.md) |
| 3 | Dos nodos bizantinos envían `SI` a unos y `NO` a otros | <http://localhost:8086/bizantino> | `GET /bizantino/estado` | [`docs/ape11-fase3/INFORME_FASE3.md`](docs/ape11-fase3/INFORME_FASE3.md) |
| 4 | Comparar consenso con 0, 1 y 2 bizantinos y analizar \(N \ge 3f+1\) | <http://localhost:8086/comparacion> | `GET /bizantino/comparacion` | [`docs/ape11-fase4/INFORME_FASE4.md`](docs/ape11-fase4/INFORME_FASE4.md) |

El módulo **no modifica la lógica de negocio** de Menú, Pedidos ni Cocina. Solo
observa los cuatro nodos y simula los mensajes de elección y consenso en
memoria.

---

## 2. Arquitectura del escenario

### 2.1. Los cuatro nodos

El ID define la prioridad del algoritmo Bully: **el nodo activo con el ID más
alto es el coordinador**.

| ID | Nodo | Servicio Compose | Dirección interna | Puerto local | Rol |
|---:|---|---|---|---:|---|
| P1 | `ms-menu` | `ms-menu` | `ms-menu:8080` | 8081 | Catálogo, autenticación y usuarios |
| P2 | `ms-pedidos` | `ms-pedidos` | `ms-pedidos:8082` | 8085 | Caja y ciclo de vida de pedidos |
| P3 | `ms-display-cocina` | `ms-display-cocina` | `ms-display-cocina:8083` | 8084 | Display de cocina y órdenes |
| P4 | `api-gateway` | `api-gateway` | `api-gateway:8080` | 8080 | Entrada REST y WebSocket |

Con los cuatro nodos activos, el coordinador esperado es **`api-gateway` (P4)**.
Si P4 cae, Bully elige al siguiente ID activo más alto (P3, luego P2, luego P1).
Cuando P4 vuelve, la siguiente comprobación vuelve a elegirlo.

### 2.2. Componentes de apoyo

| Componente | Servicio | Puerto local |
|---|---|---:|
| Menú UI | `frontend-menu` | 5174 |
| Cocina UI | `frontend-cocina` | 5175 |
| Pedidos UI | `frontend-pedidos` | 5176 |
| RabbitMQ | `rabbitmq` | 5673 / 15673 |
| Bases de datos | `menu-db`, `pedidos-db`, `cocina-db` | 5434 / 5436 / 5435 |

### 2.3. Flujo de la práctica

```text
                   ┌──────────────────────────────┐
                   │        ms-coordinador        │
                   │  Bully + consenso + BFT      │
                   │        puerto 8086           │
                   └──────────────┬───────────────┘
                                  │ TCP cada 3 s
          ┌───────────┬───────────┼───────────┬───────────┐
          ▼           ▼           ▼           ▼
       ms-menu    ms-pedidos   ms-display   api-gateway
        (P1)        (P2)        (P3)          (P4)
```

- **Fase 1:** `ms-coordinador` comprueba por TCP real si cada nodo responde y
  ejecuta Bully.
- **Fase 2:** el coordinador recibe un voto `SI`/`NO` por nodo y decide.
- **Fase 3:** los nodos bizantinos envían votos contradictorios; cada receptor
  cuenta lo que recibe y se registran inconsistencias y divergencias.
- **Fase 4:** se calculan los escenarios \(f=0,1,2\) con dos variantes de ataque,
  **sin ejecutar rondas reales** ni alterar la Fase 3.

---

## 3. Requisitos

- Docker Engine y Docker Compose v2
- `curl` para las pruebas de API
- Java 21 o superior **solo si se ejecutan las pruebas localmente**
- Opcional: Chrome/Chromium headless para regenerar capturas
- Opcional: Python 3 con Pillow para recortar las capturas

El `pom.xml` declara Java 21. En esta máquina las pruebas locales se ejecutaron
con JDK 23:

```bash
export JAVA_HOME=/usr/lib/jvm/jdk-23.0.2-oracle-x64
```

Docker usa `eclipse-temurin:21`, así que el contenedor no depende de ese JDK
local.

---

## 4. Cómo ejecutar

### 4.1. Preparar el entorno

```bash
cd kds-microservicios
cp .env.example .env
```

El archivo `.env.example` ya trae valores de desarrollo. No se debe usar como
configuración de producción.

### 4.2. Levantar todo el KDS

```bash
docker compose -f compose.integration.yaml up --build -d
```

Esto construye y arranca Menú, Pedidos, Cocina, Gateway, RabbitMQ, las bases de
datos, los tres frontends y `ms-coordinador`.

### 4.3. Levantar o reconstruir solo el coordinador

Cuando solo cambió el código de `ms-coordinador`:

```bash
docker compose -f compose.integration.yaml up --build -d ms-coordinador
```

### 4.4. Verificar que todo esté arriba

```bash
docker compose -f compose.integration.yaml ps
```

Comprobar la salud del coordinador:

```bash
curl -s http://localhost:8086/actuator/health
```

Comprobar las rutas principales:

```bash
for u in \
  http://localhost:8086/ \
  http://localhost:8086/consenso \
  http://localhost:8086/bizantino \
  http://localhost:8086/comparacion \
  http://localhost:8086/bizantino/comparacion; do
  printf '%-48s -> ' "$u"
  curl -s -o /dev/null -w '%{http_code}\n' "$u"
done
```

Todas deben responder `200`.

### 4.5. Ver los logs

```bash
docker compose -f compose.integration.yaml logs -f ms-coordinador
```

### 4.6. Detener el entorno

```bash
docker compose -f compose.integration.yaml down
```

Para borrar también los volúmenes de bases de datos:

```bash
docker compose -f compose.integration.yaml down -v
```

> `down -v` elimina los datos persistidos de Menú, Pedidos y Cocina.

---

## 5. URLs y paneles

| Recurso | URL |
|---|---|
| Panel Bully (Fase 1) | <http://localhost:8086/> |
| Consenso simple (Fase 2) | <http://localhost:8086/consenso> |
| Nodos bizantinos (Fase 3) | <http://localhost:8086/bizantino> |
| Comparación BFT (Fase 4) | <http://localhost:8086/comparacion> |
| Salud del coordinador | <http://localhost:8086/actuator/health> |
| Menú UI | <http://localhost:5174> |
| Cocina UI | <http://localhost:5175> |
| Pedidos UI | <http://localhost:5176> |
| API Gateway | <http://localhost:8080> |
| RabbitMQ Management | <http://localhost:15673> |

Las páginas se sirven desde el propio `ms-coordinador` y consumen su API por
rutas relativas, así que no dependen de CORS ni de configuración adicional.

---

## 6. API del coordinador

### 6.1. Fase 1 — Bully

| Método y ruta | Descripción |
|---|---|
| `GET /coordinador/estado` | Coordinador actual, nodos, métricas y bitácora |
| `GET /coordinador/nodos` | Estado de los cuatro nodos |
| `GET /coordinador/bitacora` | Últimas líneas de la bitácora |
| `POST /coordinador/eleccion` | Fuerza una elección (opcional `?detectorId=1`) |

Ejemplo:

```bash
curl -s http://localhost:8086/coordinador/estado | python3 -m json.tool
```

### 6.2. Fase 2 — Consenso simple

| Método y ruta | Descripción |
|---|---|
| `GET /consenso/estado` | Decisión, votos y resultado de la ronda |
| `POST /consenso/ronda` | Abre una nueva votación |
| `POST /consenso/voto` | Registra un voto de un nodo |
| `POST /consenso/cerrar` | Cierra la votación con los votos recibidos |

Cuerpo de `/consenso/voto`:

```json
{ "nodoId": 1, "voto": "SI" }
```

Los valores válidos de `voto` son `SI` y `NO`.

### 6.3. Fase 3 — Nodos bizantinos

| Método y ruta | Descripción |
|---|---|
| `GET /bizantino/estado` | Matriz de votos, observaciones, inconsistencias, divergencias e historial |
| `POST /bizantino/ronda` | Ejecuta una ronda con 0, 1 o 2 bizantinos |

Cuerpos admitidos:

```json
{ "bizantinos": 2 }
```

```json
{ "nodosBizantinos": [2, 3] }
```

Reglas:

- El máximo es **2 bizantinos**.
- El coordinador activo **no puede** ser bizantino.
- Se requieren los cuatro nodos activos para ejecutar la ronda.
- Las rondas impares usan la variante A y las pares la variante B.

### 6.4. Fase 4 — Comparación BFT

| Método y ruta | Descripción |
|---|---|
| `GET /bizantino/comparacion` | Compara \(f=0\), \(f=1\) y \(f=2\) con las variantes A y B |

La respuesta incluye:

- `escenarios`: los tres valores de \(f\).
- `variantes`: resultado A y B de cada escenario, con votos, consenso,
  inconsistencias y divergencias.
- `conclusiones` y `recomendacion`.

La operación es de **solo lectura**: no incrementa rondas, no escribe en el
historial y no modifica la bitácora de la Fase 3.

---

## 7. Reproducción paso a paso

### 7.1. Fase 1 — comprobar coordinador y failover

```bash
curl -s http://localhost:8086/coordinador/estado \
  | python3 -c 'import json,sys; d=json.load(sys.stdin); print(d["coordinadorNombre"], d["coordinadorId"], d["nodosActivos"])'
```

Salida esperada con todo arriba:

```text
api-gateway 4 4
```

Prueba de failover:

```bash
docker compose -f compose.integration.yaml stop api-gateway
sleep 5
curl -s http://localhost:8086/coordinador/estado \
  | python3 -c 'import json,sys; d=json.load(sys.stdin); print("coordinador:", d["coordinadorNombre"])'
```

El coordinador debe pasar a `ms-display-cocina` (P3). Al reactivar el Gateway:

```bash
docker compose -f compose.integration.yaml start api-gateway
sleep 5
curl -s http://localhost:8086/coordinador/estado \
  | python3 -c 'import json,sys; d=json.load(sys.stdin); print("coordinador:", d["coordinadorNombre"])'
```

Debe volver a `api-gateway`.

### 7.2. Fase 2 — una votación completa

```bash
curl -s -X POST http://localhost:8086/consenso/ronda
```

Emitir los cuatro votos:

```bash
for n in 1 2 3; do
  curl -s -X POST http://localhost:8086/consenso/voto \
    -H 'Content-Type: application/json' \
    -d "{\"nodoId\":$n,\"voto\":\"SI\"}"
done

curl -s -X POST http://localhost:8086/consenso/voto \
  -H 'Content-Type: application/json' \
  -d '{"nodoId":4,"voto":"NO"}'
```

Consultar el resultado:

```bash
curl -s http://localhost:8086/consenso/estado | python3 -m json.tool
```

Resultado esperado: `APROBADA`, con `3` votos `SI`, `1` voto `NO` y
`votosRecibidos = 4`.

### 7.3. Fase 3 — ronda con dos bizantinos

```bash
curl -s -X POST http://localhost:8086/bizantino/ronda \
  -H 'Content-Type: application/json' \
  -d '{"bizantinos":2}' | python3 -m json.tool
```

Revisar la matriz, las inconsistencias y las divergencias:

```bash
curl -s http://localhost:8086/bizantino/estado \
  | python3 -c 'import json,sys; d=json.load(sys.stdin); print("f=",d["f"],"ronda=",d["ronda"],"consenso=",d["consensoAlcanzado"],"decision=",d["decisionFinal"]); print("inconsistencias=",len(d["inconsistencias"]),"divergencias=",len(d["divergencias"]))'
```

Con `f=2` deben aparecer dos inconsistencias y al menos una divergencia entre
nodos honestos.

### 7.4. Fase 4 — comparación sin alterar la Fase 3

Verificar el estado antes:

```bash
curl -s http://localhost:8086/bizantino/estado \
  | python3 -c 'import json,sys; d=json.load(sys.stdin); print("antes: ronda=",d["ronda"],"estado=",d["estado"])'
```

Ejecutar la comparación y guardarla:

```bash
curl -s http://localhost:8086/bizantino/comparacion \
  > docs/ape11-fase4/salidas/comparacion.json
```

Verificar el estado después:

```bash
curl -s http://localhost:8086/bizantino/estado \
  | python3 -c 'import json,sys; d=json.load(sys.stdin); print("despues: ronda=",d["ronda"],"estado=",d["estado"])'
```

Ambos deben mostrar `ronda = 0` y `estado = SIN_INICIAR`.

Resumen legible:

```bash
python3 - <<'PY'
import json
d = json.load(open('docs/ape11-fase4/salidas/comparacion.json'))
print(f"Coordinador: {d['coordinadorNombre']} (P{d['coordinadorId']}) · N={d['totalNodos']}")
for e in d['escenarios']:
    print(f"f={e['f']} · bizantinos={e['nodosBizantinos'] or 'ninguno'} · 3f+1={e['minimoRequerido']} · {e['veredicto']}")
    for v in e['variantes']:
        print(f"  {v['variante']}: {v['decisionCoordinador']} ({v['votosSiCoordinador']}/{v['votosNoCoordinador']}) consenso={v['consensoAlcanzado']}")
PY
```

---

## 8. Resultados de la Fase 4

Corrida documentada: **2026-12-11 12:57:03**, coordinador `api-gateway` (P4),
\(N=4\), decisión “Aprobar Transacción”.

| \(f\) | Bizantinos | Honestos | \(3f+1\) | ¿\(N \ge 3f+1\)? | Variante A | Variante B | ¿Consenso? |
|---:|---|---:|---:|---|---|---|---|
| 0 | Ninguno | 4 | 1 | Sí (4 ≥ 1) | APROBADA 4/0 | APROBADA 4/0 | **Sí** |
| 1 | P2 `ms-pedidos` | 3 | 4 | Sí (4 ≥ 4) | APROBADA 3/1 | APROBADA 4/0 | **Sí** |
| 2 | P2 y P3 | 2 | 7 | No (4 < 7) | EMPATADA 2/2 | APROBADA 4/0 | **No** |

Conclusiones:

1. Con \(f=0\) el consenso es unánime y no hay inconsistencias.
2. Con \(f=1\) el bizantino miente y se detecta, pero los tres honestos siguen
   coincidiendo en `APROBADA`.
3. Con \(f=2\) los dos honestos reciben votos distintos y divergen en ambas
   variantes; el coordinador alterna entre `EMPATADA` y `APROBADA`.
4. El máximo tolerado para \(N=4\) es \(f=1\). Para tolerar \(f=2\) se necesita
   \(N \ge 7\).
5. Detectar la mentira no equivale a tolerarla: sin quórum honesto suficiente no
   se impone una decisión común.

La explicación completa está en
[`docs/ape11-fase4/INFORME_FASE4.md`](docs/ape11-fase4/INFORME_FASE4.md).

---

## 9. Pruebas automatizadas

```bash
cd ms-coordinador
JAVA_HOME=/usr/lib/jvm/jdk-23.0.2-oracle-x64 ./mvnw test
```

Resultado esperado:

```text
Tests run: 23, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Distribución:

| Clase | Pruebas |
|---|---:|
| `ServicioCoordinadorTest` | 5 |
| `ServicioConsensoTest` | 6 |
| `ServicioConsensoBizantinoTest` | 12 |
| **Total** | **23** |

Las pruebas de la Fase 4 verifican que:

- la comparación evalúa tres escenarios y no altera la ronda real;
- \(f=0\) y \(f=1\) alcanzan consenso en ambas variantes;
- \(f=2\) no alcanza consenso;
- la respuesta incluye conclusiones y recomendación.

---

## 10. Evidencias y documentación

Cada fase tiene su informe y su carpeta de evidencias:

```text
docs/
├── ape11-fase1/
│   ├── INFORME_FASE1.md
│   ├── capturas/
│   └── salidas/
├── ape11-fase2/
│   ├── INFORME_FASE2.md
│   ├── capturas/
│   └── salidas/
├── ape11-fase3/
│   ├── INFORME_FASE3.md
│   ├── capturas/
│   └── salidas/
└── ape11-fase4/
    ├── INFORME_FASE4.md
    ├── capturas/
    └── salidas/
```

La Fase 4 contiene:

```text
docs/ape11-fase4/
├── INFORME_FASE4.md
├── capturas/
│   ├── 01-comparacion-resumen.png
│   ├── 02-comparacion-f0-f1.png
│   ├── 03-comparacion-f2.png
│   ├── 04-comparacion-conclusiones.png
│   ├── 05-terminal-comparacion.png
│   └── 06-comparacion-evidencia.png
└── salidas/
    ├── comparacion.json
    ├── escenario-f0.json
    ├── escenario-f1.json
    ├── escenario-f2.json
    ├── escenarios-comparacion.csv
    ├── resumen-comparacion.txt
    ├── estado-antes-comparacion.json
    └── estado-despues-comparacion.json
```

### Método de documentación

1. **Capturas numeradas y descriptivas:** `NN-descripcion-breve.png`.
2. **Resultados crudos:** `comparacion.json` es la respuesta literal de la API.
3. **Resultados derivados:** un JSON por escenario, un CSV comparativo y un
   resumen TXT legible.
4. **Antes/después:** dos JSON demuestran que la comparación no altera la Fase 3.
5. **Informe:** cada captura se inserta con ruta relativa y pie de figura; las
   tablas se construyen desde el JSON, no de memoria.
6. **Mapa de evidencia:** el informe relaciona cada punto de la guía con su
   captura y su archivo de resultados.
7. **Reproducibilidad:** los comandos de la sección 7 permiten repetir la corrida.

Procedimiento de captura usado:

```bash
CHROME=/home/marcou/.cache/ms-playwright/chromium-1254/chrome-linux64/chrome

"$CHROME" --headless --no-sandbox --disable-gpu --hide-scrollbars \
  --window-size=1500,6000 --virtual-time-budget=10000 \
  --screenshot=/tmp/opencode/comparacion-full.png \
  http://localhost:8086/comparacion
```

Después se recorta por secciones con Pillow y se guarda cada figura en
`docs/ape11-fase4/capturas/`.

---

## 11. Problemas comunes

| Síntoma | Causa probable | Solución |
|---|---|---|
| `409` al abrir una ronda | Ya hay una ronda abierta o no están los 4 nodos activos | Consultar `/consenso/estado` o `/bizantino/estado`; cerrar o completar la ronda |
| `No hay coordinador activo` | Ningún nodo responde a la comprobación TCP | Revisar `docker compose ps` y levantar los servicios faltantes |
| El coordinador no es `api-gateway` | El Gateway está detenido | `docker compose -f compose.integration.yaml start api-gateway` |
| `8086` ocupado | Otro proceso usa el puerto | `ss -ltnp \| grep 8086` y detener el proceso o cambiar el puerto |
| Los cambios no aparecen | El contenedor no se reconstruyó | `docker compose -f compose.integration.yaml up --build -d ms-coordinador` |
| `mvnw test` falla por versión de Java | `JAVA_HOME` apunta a un JDK antiguo | Usar JDK 21+; en esta máquina `JAVA_HOME=/usr/lib/jvm/jdk-23.0.2-oracle-x64` |
| La comparación da `SIN COORDINADOR` | No hay líder activo | Verificar `/coordinador/estado` y los cuatro nodos |

Para reiniciar limpio el coordinador:

```bash
docker compose -f compose.integration.yaml restart ms-coordinador
```

---

## 12. Estructura del módulo `ms-coordinador`

```text
ms-coordinador/
├── pom.xml
├── Dockerfile
├── mvnw
└── src/
    ├── main/
    │   ├── java/com/kds/coordinador/
    │   │   ├── config/NodosProperties.java
    │   │   ├── controller/
    │   │   │   ├── CoordinadorController.java
    │   │   │   ├── ConsensoController.java
    │   │   │   ├── ConsensoBizantinoController.java
    │   │   │   └── DashboardController.java
    │   │   ├── dto/
    │   │   ├── model/
    │   │   └── service/
    │   │       ├── ServicioCoordinador.java
    │   │       ├── ServicioConsenso.java
    │   │       ├── ServicioConsensoBizantino.java
    │   │       ├── ComprobadorTcpNodo.java
    │   │       └── MonitorNodos.java
    │   └── resources/
    │       ├── application.yml
    │       └── static/
    │           ├── dashboard.*
    │           ├── consenso.*
    │           ├── bizantino.*
    │           └── comparacion.*
    └── test/java/com/kds/coordinador/service/
        ├── ServicioCoordinadorTest.java
        ├── ServicioConsensoTest.java
        └── ServicioConsensoBizantinoTest.java
```

Configuración relevante en `application.yml`:

| Variable | Valor por defecto | Uso |
|---|---|---|
| `SERVER_PORT` | `8086` | Puerto del coordinador |
| `KDS_COORDINADOR_INTERVALO_MS` | `3000` | Intervalo de monitoreo TCP |
| `KDS_COORDINADOR_TIMEOUT_MS` | `1000` | Timeout de conexión por nodo |
| `KDS_NODO_MENU_HOST` / `PUERTO` | `localhost` / `8081` | Nodo P1 |
| `KDS_NODO_PEDIDOS_HOST` / `PUERTO` | `localhost` / `8085` | Nodo P2 |
| `KDS_NODO_COCINA_HOST` / `PUERTO` | `localhost` / `8084` | Nodo P3 |
| `KDS_NODO_GATEWAY_HOST` / `PUERTO` | `localhost` / `8080` | Nodo P4 |

Dentro de Docker Compose los hosts se sobreescriben con los nombres internos
(`ms-menu`, `ms-pedidos`, `ms-display-cocina`, `api-gateway`).

---

## 13. Limitaciones y notas

- Todo el escenario está pensado para **una sola máquina**. El Compose no
  configura conexiones entre tres PC; para eso existe
  [`docs/GUIA_PRUEBA_KDS_TRES_PC.md`](docs/GUIA_PRUEBA_KDS_TRES_PC.md).
- Los mensajes `ELECTION`, `OK` y `COORDINATOR` se **simulan en memoria**; la
  disponibilidad sí se comprueba por TCP real.
- El coordinador Bully y el consenso viven en `ms-coordinador`; no se creó un
  microservicio nuevo por fase.
- La Fase 4 es un cálculo determinista de solo lectura: no reemplaza las rondas
  reales de la Fase 3.
- Las claves de `.env.example` son solo para desarrollo local.
- No se realizó ningún `git commit`; los cambios están en el árbol de trabajo.

---

## 14. Enlaces rápidos

- README general del KDS: [`README.md`](README.md)
- Informe Fase 1: [`docs/ape11-fase1/INFORME_FASE1.md`](docs/ape11-fase1/INFORME_FASE1.md)
- Informe Fase 2: [`docs/ape11-fase2/INFORME_FASE2.md`](docs/ape11-fase2/INFORME_FASE2.md)
- Informe Fase 3: [`docs/ape11-fase3/INFORME_FASE3.md`](docs/ape11-fase3/INFORME_FASE3.md)
- Informe Fase 4: [`docs/ape11-fase4/INFORME_FASE4.md`](docs/ape11-fase4/INFORME_FASE4.md)
- Guía de autenticación: [`docs/GUIA_AUTENTICACION_KDS.md`](docs/GUIA_AUTENTICACION_KDS.md)
- Guía de integración: [`docs/GUIA_INTEGRACION_DISPLAY_COCINA.md`](docs/GUIA_INTEGRACION_DISPLAY_COCINA.md)
- Guía del Gateway: [`docs/GUIA_GATEWAY_KDS.md`](docs/GUIA_GATEWAY_KDS.md)
- Prueba en tres PC: [`docs/GUIA_PRUEBA_KDS_TRES_PC.md`](docs/GUIA_PRUEBA_KDS_TRES_PC.md)

