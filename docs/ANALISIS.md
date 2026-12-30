# Análisis del repositorio — 2026-10-23

Revisión completa de BingoMC (plugin `AdaptiveBingo`) para decidir cómo seguir. Diseño objetivo en
[`ARQUITECTURA.md`](ARQUITECTURA.md), orden de trabajo en [`PLAN.md`](PLAN.md).

## 1. Estado

- **Último commit:** `4705275` en `master` (12-ene-2026, merge del PR #9 `feat/icons-map`).
- **Tamaño:** 28 archivos Java, ~1.100 líneas, un solo módulo Maven, Paper 1.20.4, Java 17.
- **Qué funciona (antes del último commit):** cartilla 5×5 por jugador (mismos 25 ítems en distinto
  orden) dibujada en un mapa en la mano izquierda; detección al recoger, craftear, sacar del horno,
  llenar balde y hacer clic; victoria por línea (filas, columnas, diagonales); a los 20 min gana quien
  tenga más casillas; scoreboard lateral; `/bingo start` y `/bingo map`.
- **Dónde quedó:** el commit "refactorización de icons + pendiente" empezó un sistema nuevo de íconos
  (`icon/`: categorías, definiciones, registro, renderer) y lo dejó a medias: **`master` no compilaba**
  (17 errores: presets vacíos, faltaban `getWidth/getHeight`, `register`, `registerIngot`). Se arregló
  en la tarea 0.1 completando lo mínimo; la unificación con el sistema viejo es la tarea 0.5.

## 2. Ramas

Todas fusionadas en `master`; no hay trabajo suelto.

| Rama | Último commit | PR | Estado |
|---|---|---|---|
| `feat/core-bingo` | `a8a9cf8` | #2, #3 | fusionada |
| `feat/bingo5x5` | `786c6ec` | #4, #5 | fusionada |
| `fix/cube-issue` | `ab430e1` | #6, #7 | fusionada |
| `feat/icons-map` | `6f4c170` | #8, #9 | fusionada (deja el build roto) |
| `claude/compassionate-davinci-y5x96q` | — | — | rama de trabajo de Claude, sale de `master` |

Se trabaja siempre desde `master` actualizado. Las ramas `feat/*` y `fix/*` viejas se pueden borrar
cuando quieras (no tienen nada que no esté en `master`).

## 3. Bugs y deuda encontrados

| # | Problema | Dónde | Tarea |
|---|---|---|---|
| 1 | `master` no compila (paquete `icon/` a medias) | `icon/*` | 0.1 ✔ |
| 2 | `/bingo start` siempre manda también "Uso: /bingo start" (falta `return`) | `BingoCommand` | 0.3 ✔ |
| 3 | El timer de 20 min no se cancela: si empiezas otra partida antes, la corta | `BingoGame.start` | 0.3 ✔ |
| 4 | Llenar un balde no redibuja el mapa ni revisa victoria | `ObjectiveListener.onBucketFill` | 0.3 ✔ |
| 5 | Cualquiera puede iniciar; no hay `stop`, permisos ni reset de scoreboard | `BingoCommand`, `plugin.yml` | 0.3 ✔ |
| 6 | Clic en un ítem de un cofre (sin sacarlo) completa la casilla | `onInventoryClick` | 0.4 ✔ |
| 7 | El mapa reemplaza la mano izquierda (borra escudo/tótem) y se cae al morir | `BingoMapManager.giveMap` | 0.4 ✔ |
| 8 | Objetivos con id/nombre/ítem que no coinciden ("Diamante" → `POLISHED_DIORITE_SLAB`, "Barca de Acacia" → `WHITE_WOOL`…) y sin pool | `ObjectiveFactory` | 0.5 ✔ |
| 9 | Dos sistemas de íconos en paralelo; `rendered` nunca se usa (redibuja 128×128 cada tick) | `game/MapIconRegistry`, `icon/`, `BingoMapRenderer` | 0.5 ✔ |
| 10 | `ObjectiveType` sin usar; todo es `Material` | `game/` | 1.2 ✔ |
| 11 | `pom.xml`: `java.version 17` pero compilaba a 16, sin tests ni CI | `pom.xml` | 0.1 ✔ |

## 4. Referencias (repos con esto ya hecho)

| Proyecto | Qué tomar | Licencia |
|---|---|---|
| [BingoReloaded](https://github.com/Steaf23/BingoReloaded) (Paper, 700+ commits) | módulos `common`/`paper`; `gameloop/phase` (`PregameLobby`, `BingoGame`, `PostGamePhase`); `tasks/data` (`ItemTask`, `AdvancementTask`, `StatisticTask`) con *trackers*; cartas armadas desde listas con mín/máx; modos Regular, Complete-X, Lockout, Hot-Swap, Blitz; votación de modo; [modos](https://github.com/Steaf23/BingoReloaded/wiki/Gamemodes), [cartas](https://github.com/Steaf23/BingoReloaded/wiki/Custom-Bingo-Cards) | GPL-3.0 |
| [minecraft-bingo](https://github.com/Extremelyd1/minecraft-bingo) (Paper) | equipos con colores y dispersión; tiers S–D con `/itemdistribution`; condiciones de victoria (línea, carta llena, lockout, timer); pregeneración de mundo y world border | GPL-3.0 |
| [Bingo mod (Fabric/NeoForge)](https://www.modpackindex.com/mod/117479/bingo) | objetivos, dificultades y tags 100 % por datos (JSON en datapacks); tablero visible en pantalla | ver su repo |
| [Lockout Bingo](https://www.curseforge.com/minecraft/mc-mods/lockout-bingo) | reglas de lockout (la casilla es del primero) | ver su página |

**Ojo con la licencia:** los dos plugins de Paper son GPL-3.0. Leer sus ideas y su diseño está bien;
**copiar código** obliga a que este repo también sea GPL-3.0. Este repo todavía no tiene licencia: si
lo vas a publicar, decide una (MIT si quieres que cualquiera lo use; GPL-3.0 si quieres copiar código de
ellos).

## 5. Viabilidad

- **Como proyecto personal / aprendizaje: muy viable.** La base es chica y entendible; el plan te lleva
  por lo que más enseña en Java de servidor: eventos, máquina de estados, diseño por datos, tests,
  persistencia y CI. Unas 25 tareas, cada una un PR chico.
- **Como plugin público: viable solo con diferencial.** BingoReloaded ya cubre el bingo "clásico" muy
  completo. Lo que este plugin puede tener distinto: (1) **la cartilla en un mapa en la mano**, sin
  resource pack ni mod en el cliente; (2) **español primero**; (3) **la capa propia** de logros,
  objetos especiales, conjuntos y estados (Fase 3), que los otros no tienen.
- **Como servidor: decidir después de la Fase 2.** Un servidor necesita jugadores, hosting (desde un VPS
  chico o un host de Minecraft) y moderación. Recomendación: terminar Fases 0–2, jugar con amigos en un
  servidor local o barato, y recién ahí decidir la Fase 4 (por eso la automatización no la empieza).
- **Versión:** Paper ya va en 26.x (Java 25). Se eligió **1.21.11 + Java 21** como paso estable
  (BingoReloaded también la soporta); con el núcleo separado de Bukkit (tarea 1.1), subir a 26.x después
  toca solo el módulo `plugin`.

## 6. Decisiones del dueño (2026-10-23)

| Tema | Decisión |
|---|---|
| Alcance | Primero el motor del bingo (tipos de casilla, conjuntos, condiciones, estados de partida); después, encima, la capa de servidor (logros y estadísticas persistentes, ítems especiales, sets, estados) |
| Versión | Paper 1.21.11 + Java 21 |
| Aprobación | Claude fusiona el PR cuando el CI está verde (1 PR a la vez) |
| Ritmo | Ventanas de 5 h, todos los días. Desde 2026-10-24: trabajo continuo hasta el límite de uso (al ponerse verde el CI, fusionar y seguir); la tarea programada de cada hora retoma cuando el límite se reinicia |

## 7. Revisión para Demo, Cartilla Visual y Decisiones (2026-12-29)

Con las Fases 0–3 terminadas (PR #30, 254 tests en verde), se auditó el repositorio completo frente a una
partida real de demostración y frente a los referentes actuales (*BingoReloaded*, *Extremelyd1/minecraft-bingo*
y *Yet Another Bingo* de fennifith).

### Hallazgos antes de jugar una demo
1. **Íconos en el mapa (`IconRegistry`):** solo había 8 ítems registrados a mano en matrices `8×8` (+ `*_INGOT`
   en gris y `*_LOG`) e `IconLoader` estaba vacío; ~75 % de las 67 tareas por defecto caían en el cuadrado gris
   `GENERIC_BLOCK` (incluso conjuntos como `"3 lanas de colores"` dibujaban dos cuadrados grises iguales).
2. **Flujo de inicio y muerte (`StartActions`):** `config.yml` traía `dispersion: 0` y `limpiar_inventario: false`;
   al activar limpieza/dispersión tampoco curaba vida/hambre/XP/efectos, no forzaba `SURVIVAL`, no ponía de día
   ni fijaba el punto de reaparición en el spawn del equipo (al morir reaparecían en el spawn central del mundo).
3. **Acceso rápido al detalle (`CardMenu`):** hacer clic derecho con el mapa en mano no abría `/bingo card`, y
   aún era posible colgar la cartilla en un `ItemFrame`.

### Decisiones del dueño (2026-12-29)
| Tema | Decisión y motivo |
|---|---|
| Configuración de fábrica vs. Demo | **Base conservadora en `config.yml` + `perfiles:` (`demo`, `clasico`, `lockout`, `caos`)** para `/bingo start <perfil>`. Evita borrar inventarios por accidente a quien instale el plugin en un servidor survival existente y da control total en vivo durante una demo sin editar YAML (tarea 5.1 ✔) |
| Cartilla en pantalla (Mapa vs. HUD) | **Enfoque híbrido (tareas 5.2 ✔ y 5.3 ✔):** (1) Resource Pack ligero (`adaptivebingo-hud.zip`, ~20 KB, cero PNGs de Mojang redistribuidos: referencia `minecraft:item/*` y `minecraft:block/*` del cliente y usa `min_format: 65` sin `pack_format` deprecado en 1.21.11) servido automáticamente por `HudPackServer` (`hud_puerto: 8765` o `hud_url`) con fuente bitmap RGB + *negative space* y `ShadowColor.none()` en `BossBar.Color.PURPLE` transparente para fijar la cartilla en la **esquina superior izquierda o derecha** dejando la **mano izquierda libre** (`/bingo hud`); (2) fallback automático al **mapa en mano izquierda con sprites `16×16` reales** (`cache/icons-1.21.11.bin` + `ColoredIcons` offline) para quien no cargue el pack (`PlayerResourcePackStatusEvent`) |
| Visualización de conjuntos (`alguno`/`todos`) | **Carrusel animado (tareas 5.2 ✔ y 5.3 ✔):** la casilla rota cada ~1,5 s (`30` ticks) entre los objetos que **aún faltan** del conjunto junto al contador de progreso (`1/3`) tanto en el HUD superior como en el mapa `16×16` |
| Evolución posterior (Fase 6) | Anotada en `PLAN.md`: modos al vuelo y GUI de lobby (6.1), `/coords` y `/bingo mochila` de equipo (6.2), recompensas *Bingo Roguelike* al completar casillas difíciles/líneas (6.3) y modos *Blitz* / *Niebla* (6.4) |
| Pulido tras primera prueba en vivo (GCP, 2026-12-30) | **Tarea 5.4 ✔:** HUD más pegado a la esquina (`EDGE_OFFSET = 236`), escala `LARGE` (`27×27`) para `3×3`, nueva cartilla `media` (`4×4`) en `cards.yml`, mapa inicial en hotbar (slot 9, mano izquierda libre) con descarte limpio (`Q`) y recuperación vía `/bingo map`, regreso inmediato al lobby + curación al detener con `/bingo stop` (sin esperar `espera_final`) y aviso en chat al iniciar sin perfil |
| Flujo de trabajo | Igual que en `CLAUDE.md`: 1 tarea = 1 PR contra `master`, documentación y registro de decisiones al día, y fusión automática al ponerse verde el CI |
