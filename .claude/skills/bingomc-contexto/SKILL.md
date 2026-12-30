---
name: bingomc-contexto
description: Contexto del proyecto BingoMC / AdaptiveBingo, el plugin de bingo para Minecraft (Paper, Java, Maven) de shyNkindguy - qué está hecho, dónde quedó, decisiones tomadas, arquitectura objetivo y plan. Úsala siempre que se hable de BingoMC, AdaptiveBingo, el bingo de Minecraft, la cartilla en el mapa, objetivos/tareas/casillas, logros, conjuntos de objetos, condiciones, modos (lockout, carta llena) o de convertirlo en servidor, aunque no se nombre el repo.
---

# BingoMC — contexto

Repo `shyNkindGuy/BingoMC`, plugin `AdaptiveBingo` (`com.shyNkindguy.bingo.AdaptiveBingo`). Proyecto
personal, con idea de llegar a servidor. Todo en español (commits, mensajes, docs).

## Qué está hecho
- `/bingo start [perfil] [cartilla] [semilla]`: cartilla por equipo o jugador (`normal` 5×5 o `rapida` 3×3
  de `cards.yml`, con perfiles `demo`, `clasico`, `lockout`, `caos` en `config.yml`) y tareas sorteadas por
  partida de `tasks/*.yml` (67 por defecto: ítems, mobs, logros, estadísticas y conjuntos con carrusel cada
  1,5 s, algunas con condiciones), `/bingo reload` para releer los YAML, **cartilla visual híbrida** (`HudService`:
  HUD RGB arriba a la izquierda/derecha con mano izquierda libre vía Resource Pack ligero automático, o respaldo a
  mapa `16×16` real en `BingoMapRenderer`; `/bingo hud [izquierda|derecha|mapa|ocultar]`) y scoreboard lateral
  (`BingoScoreBoard`). `/bingo map` vuelve a dar el mapa físico; `/bingo stop` detiene la partida (`bingo.admin`).
- Casilla completa cuando el `Material` está en el inventario real (escaneo un tick después de
  recoger/clic/arrastrar/cerrar/craftear/horno/balde). Modos de victoria completos (`WinMode`: líneas, carta llena,
  N casillas, lockout, tiempo), estadísticas, logros propios, ítems especiales de caos, conjuntos con estados,
  ranking `/bingo top`, PlaceholderAPI y `AdaptiveBingoApi`.
- Historia: estructura base → comando → cartilla + tablero → 5×5 con mapa y timer → fix de baldes →
  íconos en el mapa → refactor de íconos a medias (`icon/`). Todas las ramas viejas están fusionadas.

## Dónde quedó
- 2026-10-23 · tarea **0.1**: `master` no compilaba por el paquete `icon/` a medias; se completó lo
  mínimo, se agregó JUnit 5 + test de victoria, CI (`.github/workflows/build.yml`), `CLAUDE.md`, `docs/`
  y esta skill (PR #10).
- 2026-10-23 · tarea **0.2**: Paper 1.21.11 + Java 21, plugin v1.1.0, `plugin.yml` con
  `${project.version}` y `api-version: '1.21'` (PR #11).
- 2026-10-23 · tarea **0.3**: `/bingo stop` + permiso `bingo.admin`, timer cancelable, empates por
  tiempo, balde por `handleProgress`, `BingoGame.onEnd` limpia scoreboard y mapas, fuera `/bingotest`.
  (PR #12).
- 2026-10-23 · tarea **0.4**: detección por inventario real (`ScanQueue`), cartilla marcada con PDC
  que no pisa la mano izquierda, no se duplica, no cae al morir y no se tira (PR #13).
- 2026-10-23 · tarea **0.5**: pool de 43 objetivos con nombres en español (`ObjectivePool`, id derivado
  del ítem), sorteo de 25 por partida, un solo sistema de íconos (`icon/`; se borraron
  `game/IconPresets` y `game/MapIconRegistry`), `drawScaled` y renderer contextual que solo redibuja al
  cambiar (PR #14). **Fase 0 completa.**
- 2026-10-24 · tarea **1.1**: Maven multi-módulo. `core/` (sin Bukkit: `card/` con `BingoCard` N×N,
  `BingoObjective` por clave `"minecraft:…"`, `ObjectivePool.draw`; `win/`) y `plugin/` (Paper +
  `adapter/Keys`; shade mete `core` en el `.jar`, que sale en `plugin/target/`). `mvn -pl core verify`
  corre en el contenedor (PR #15).
- 2026-10-24 · tarea **1.2**: modelo de tareas en `core`: `Task`/`ItemTask` (con cantidad), `TaskEvent`
  sellado (`ItemObtained`), `TaskProgress` (solo sube) y `ProgressTracker`; `BingoCell` guarda tarea +
  progreso (adiós `BingoObjective` y `ObjectiveType`). El escaneo suma totales por ítem; el mapa muestra
  cantidad y barra (PR #16).
- 2026-10-24 · tarea **1.3**: tareas en YAML. `core/catalog/` (`CatalogLoader` con SnakeYAML `provided`,
  `CatalogParser` que valida con mensajes "archivo, tarea N: …", `Catalog`, `TaskList` + `Tier`,
  `CardSpec` con mín/máx, `CardGenerator` con semilla); por defecto `tasks/{basicos,medios,dificiles}.yml`
  y `cards.yml` (`normal` 5×5, `rapida` 3×3) que se copian a `plugins/AdaptiveBingo/` la primera vez;
  plugin `config/CatalogService`, `/bingo reload`, `/bingo start [cartilla] [semilla]` y autocompletado.
  Adiós `ObjectivePool` y `ObjectiveFactory` (PR #17).
- 2026-10-24 · tarea **1.4**: tipos `matar`/`kill` (`KillTask`, `EntityKilled`), `logro`/`advancement`
  (`AdvancementTask`, `AdvancementDone`; al empezar `AdvancementReset` quita los logros de la cartilla) y
  `estadistica`/`statistic` (`StatisticTask` + `de`, `StatisticReached`, `StatisticPoller` cada segundo con
  `StatisticBaseline`); `icono` opcional en todas; `TaskAvailability` filtra lo que no existe con motivo;
  `CardUpdater` centraliza mensaje/scoreboard/mapa/victoria; marcas 5×5 por tipo en el mapa (`TaskIcons`).
  59 tareas por defecto (PR #18).
- 2026-10-24 · tarea **1.5**: conjuntos `alguno`/`todos` (`SetTask` con `InventoryScanned`) y condiciones
  (`core/condition`: dimensión, hora, bioma, debajo de Y, sin morir, `alguna`; `ConditionalTask`,
  `EventContext`, `Task.base()`), contexto armado por `PlayerContexts` en `CardUpdater`; mapa: dos ítems
  para conjuntos y punto morado si hay condiciones. 67 tareas por defecto. **Fase 1 completa.**
  (PR #19).
- 2026-10-24 · tarea **2.1**: `core/game` (`Phase`, `GameSession` con señales por segundo, `GameSettings`)
  y `config.yml` (cartilla, `cuenta_regresiva`, `duracion`, `pvp`, `semilla`; se recarga con `/bingo
  reload`). `BingoGame` sobre `GameSession`: cuenta regresiva con títulos y jugadores congelados
  (`SessionListener`), `onStart` al "¡YA!", duración configurable, PvP apagable y cartilla para quien entra
  a mitad. Adiós `GameState` (PR #20).
- 2026-10-24 · tarea **2.2**: equipos. `core/team` (`TeamColor`, `Team` de color o solo, `TeamRegistry`);
  `BingoGame` con cartilla por equipo (`teamCards`, `teammates`, `teamInGame`; solos al empezar, se deshacen
  al terminar); `/bingo team unir|salir|random|lista` (`TeamCommand`, solo fuera de partida); avisos y
  mapas para todo el equipo; scoreboard con tabla de equipos y nombres coloreados (`TeamColors`); chat
  `#mensaje`; sin fuego amigo (PR #21).
- 2026-10-24 · tarea **2.3**: modos de victoria (`core/win/WinMode`: N líneas, carta llena, N casillas,
  lockout, por tiempo) en `config.yml` `modo` (texto en español: "2 lineas", "carta llena"…); desempate por
  tiempo (`BingoCell.completedAt`, `TimeLimitWinners.winners`); lockout bloquea la tarea en las cartillas
  de los demás (cruz roja en el mapa, aviso, fin si no quedan libres) (PR #22).
- 2026-10-24 · tarea **2.4**: UX. `messages.yml` (`core/text/Messages` + `ui/Texts`; ya no hay textos en el
  código del plugin), bossbar (`GameBossBar`, `BingoGame.onTick`), título + sonido al completar y anuncio
  con color de equipo, `/bingo card` (`CardMenu`, lore con tipo/avance/condiciones/bloqueo;
  `Condition.description`), scoreboard sin parpadeo (prefijos de `Team`) (PR #23).
- 2026-10-24 · tarea **2.5**: inicio de partida. `StartRules` + `ScatterPlanner` en `core/game`; `config.yml`
  `dispersion`, `borde`, `limpiar_inventario`, `kit`; `game/StartActions` (al repartir: inventarios,
  teletransporte por equipo a un lugar seguro, borde; al "¡YA!": kit; restaura el borde; lo mismo para
  quien entra tarde). `/bingo pause` (`Phase.PAUSED`: tiempo quieto, nada cuenta, jugadores congelados,
  bossbar "En pausa") (PR #24).
- 2026-10-24 · tarea **2.6**: fin de partida. `core/game/GameSummary` (casillas por equipo con segundo y
  quién —`BingoCell.completedBy`—, MVP) y `EndRules` (`config.yml` `espera_final`, `volver_al_terminar`,
  `limpiar_al_terminar`); `BingoGame.finish(ganadores)` manda el resumen; `game/EndActions`: fuegos
  artificiales del color del ganador, vuelta a donde empezó cada uno (`StartActions.origins`) y limpieza.
  **Fase 2 completa** (PR #25).
- 2026-10-24 · tarea **3.1**: `core/bus` (`DomainEvents`, `CellCompleted`, `GameEnded`) publicados por
  `BingoGame`; `core/stats` (`PlayerStats`, `StatsBook`, `YamlStatsRepository` → `stats.yml` validado);
  plugin `storage/StatsService` (no pisa un `stats.yml` roto) y `/bingo stats [jugador]`. Las partidas
  detenidas no cuentan (PR #26).
- 2026-10-24 · tarea **3.2**: logros propios. `achievements.yml` (14 por defecto; `al: partida` o `al:
  casilla` con las condiciones del motor) leído por `AchievementParser`; `core/achievement` (`GameRule`,
  `CellRule`, `AchievementTracker` → `AchievementUnlocked`); los desbloqueados van en `stats.yml`
  (`logros:`); aviso en el chat + título (`AchievementAnnouncer`) y GUI `/bingo logros` (`AchievementMenu`,
  `ReadOnlyMenu`). `GameEnded` lleva modo y muertes; `CellCompleted`, el `EventContext` (PR #27).
- 2026-10-24 · tarea **3.3**: ítems especiales. `items.yml` (dado `cambiar_casilla`, brújula `brujula_bioma`,
  escudo `escudo_pvp`) con `SpecialItemParser`; `core/item` (`Reroll`, `BiomeTargets`), `Timers` y
  `ChaosRules` (`config.yml` `caos`); plugin `items/SpecialItems` (PDC), `ChaosDealer`,
  `events/SpecialItemListener` y `/bingo item`. No cuentan en el escaneo y se quitan al terminar.
  (PR #28).
- 2026-10-24 · tarea **3.4**: conjuntos y estados. `core/status` (`PlayerStatus`, `ItemSet`, `StatusResolver`),
  `sets.yml` (`SetParser`) y `config.yml` `estados` (en `StartRules`); plugin: piezas en `SpecialItems` (PDC
  `pieza`), caos con piezas, `game/StatusApplier` (efectos de 20 s refrescados cada segundo) y `/bingo conjunto`.
  (PR #29).
- 2026-10-24 · tarea **3.5**: ranking y API. `core/stats/Ranking` + `/bingo top`, `core/stats/Placeholders` +
  `hooks/BingoExpansion` (PlaceholderAPI `softdepend`, dependencia `provided` de repo.extendedclip.com),
  `api/AdaptiveBingoApi` en el `ServicesManager` (`docs/API.md`), `DomainEvents.Subscription`. **Fase 3
  completa.** (PR #30).
- 2026-12-29 · tarea **5.1**: demo lista y perfiles de partida. `GameConfig` + `StartRequest` en `core/game`,
  `CatalogParser.parseConfig` con `perfiles:` en `config.yml` (`demo`, `clasico`, `lockout`, `caos` que heredan
  de la base conservadora), `/bingo start [perfil] [cartilla] [semilla]` con autocompletado; `StartActions` con
  `Snapshot` previo, preparación vital al limpiar inventario (vida, hambre, XP, efectos, fuego, `SURVIVAL`),
  amanecer/clima despejado y respawn del equipo al morir sin cama; `EndActions` restaura modo y respawn; clic
  derecho con el mapa en mano (o agachado al aire con mano vacía y mapa en `offhand`) abre `/bingo card` y evita
  colgarlo en marcos. Plan de Fases 5 y 6 anotado en `docs/PLAN.md` y decisiones en `docs/ANALISIS.md` §7 (PR #31).
- 2026-12-29 · tarea **5.2**: sprites `16×16` reales en el mapa y carrusel de conjuntos. `IconLoader` extrae las
  texturas `16×16` oficiales de Minecraft 1.21.11 desde Mojang (ítems, bloques, cabezas, cofres, escudos y camas)
  y las cachea como bytes de `MapPalette` en `cache/icons-1.21.11.bin` (sin PNGs de Mojang en git); `ColoredIcons`
  da respaldo offline con color/forma por material sin `RegistryAccess`; `IconRenderer.tintCompleted` atenúa en
  verde y `BingoMapRenderer` dibuja tilde pixel-art, contador `1/3` y rota cada 1,5 s los ítems pendientes de cada
  `SetTask` (`BingoCell.pendingSetItems`, `TaskIcons.carouselMaterial`) (PR #32).
- 2026-12-30 · tarea **5.3**: cartilla HUD en esquina superior + modo híbrido. `core/hud` (`HudMode`, `HudSettings`
  con `hud`, `hud_puerto: 8765`, `hud_url` en `config.yml`), `IconLoader` guarda también `cache/hud-textures-1.21.11.bin`
  (`ClientTextureRef`), y `plugin/ui/hud` (`HudPackBuilder` genera en memoria `adaptivebingo-hud.zip` ~20 KB con
  `min_format: 65` sin PNGs de Mojang, `HudPackServer` lo sirve por HTTP, `HudSprites` + `HudGlyphTable` +
  `HudComposer` componen la grilla N×N en `BossBar.Color.PURPLE` invisible con `ShadowColor.none()` y avance neto
  `0 px`, marcos dentados de logro, 7 emblemas de condición y carrusel de conjuntos cada 1,5 s). `HudService` ofrece
  el pack al entrar, deja la mano izquierda libre si carga o entrega el mapa `16×16` de respaldo según
  `PlayerResourcePackStatusEvent`, y suma `/bingo hud [izquierda|derecha|mapa|ocultar]` (PR #33).
- 2026-12-30 · tarea **5.4**: pulido tras la primera prueba en vivo (GCP). HUD más arrimado a la esquina
  (`EDGE_OFFSET = 236`), escala `LARGE` (`27×27`, `ClientTextureRef.advanceAt`) para `3×3`, cartilla intermedia
  `media` (`4×4`) en `cards.yml`, mapa inicial en slot 9 (mano izquierda libre) incluso con HUD activo con descarte
  limpio al tirarlo (`Q`) y recuperación con `/bingo map`, regreso inmediato al lobby con curación al usar
  `/bingo stop` (`BingoGame.wasAborted`, `EndActions`) y aviso en chat al iniciar sin perfil. **Fase 5 completa.** (PR #34).

## Decisiones (no volver a preguntar)
| Tema | Decisión |
|---|---|
| Alcance | 1º motor del bingo (tipos de casilla: ítem con cantidad, mob, logro de MC, estadística, conjuntos any_of/all_of, condiciones dimensión/hora/bioma/Y/sin morir, fases de partida, equipos, modos). 2º capa de servidor encima (estadísticas y logros propios persistentes, ítems especiales PDC, sets con bonus, estados del jugador). 3º Fase 5 (demo + cartilla visual híbrida) y Fase 6 (lobby, sinergia de equipo, roguelike, modos dinámicos) |
| Versión | Paper **1.21.11 + Java 21** (26.x/Java 25 más adelante, solo toca el módulo `plugin`) |
| Perfiles de partida | Raíz de `config.yml` conservadora (sin borrar inventarios por accidente) + `perfiles:` (`demo`, `clasico`, `lockout`, `caos`) para `/bingo start <perfil>` (2026-12-29) |
| Cartilla visual | Enfoque híbrido: HUD en esquina superior izq/der vía Server Resource Pack automático (mano izquierda libre) + fallback a mapa con sprites `16×16` reales; conjuntos con carrusel animado cada ~1,5 s de lo que falta + contador `1/3` (2026-12-29) |
| Aprobación | Fusionar cada PR apenas el CI se ponga en verde y todo esté OK; 1 PR por tarea con registro completo en docs (confirmado 2026-12-29) |
| Ritmo | Continuo hasta el límite de uso: al ponerse verde el CI se fusiona y se sigue con la próxima tarea en el momento; la tarea programada de cada hora solo retoma después de que el límite se reinicia (2026-10-24) |
| Servidor (Fase 4) | Lo decide el dueño después de jugar con amigos |

## Arquitectura objetivo (resumen de `docs/ARQUITECTURA.md`)
- **`core` sin Bukkit** (tests en cualquier JVM) + **`plugin`** Paper que traduce eventos → `TaskEvent`.
- `Task` (`apply(evento, contexto, progreso)`) con `ItemTask`, `KillTask`, `AdvancementTask`,
  `StatisticTask`, `SetTask`, `ConditionalTask` + `Condition`; `Card` N×N con `CellState` por equipo;
  `WinCondition` (línea, carta llena, lockout, complete-X, tiempo); `GameSession` con fases
  `LOBBY → COUNTDOWN → RUNNING → ENDED`; `DomainEvents` para que UI, estadísticas y logros se suscriban.
- Todo por YAML: `tasks/*.yml` (listas con tier S–D), `cards.yml` (mín/máx por lista),
  `achievements.yml`, `messages.yml`. Claves de texto `"minecraft:diamond"` en el núcleo.
- Diferencial frente a BingoReloaded / minecraft-bingo (GPL-3.0, tomar ideas, no código): cartilla en
  mapa sin resource pack, español primero, capa propia de logros/objetos/sets/estados.

## Trampas conocidas
- El contenedor de Claude no llega a `repo.papermc.io`: ahí solo corre `mvn -pl core verify`; el
  módulo `plugin` se valida con `javac` + JUnit console + stubs de Bukkit en el scratchpad y la verdad
  es el CI. Por eso la lógica nueva va en `core`.
- Maven Central puede responder 429: reintentar con espera.
- En los tests del plugin (CI) no hay servidor: `Material.isBlock()/isItem()/isEdible()`, `Registry`,
  `Bukkit.*` y logros fallan; los enums y sus `getKey()` sí andan. Inyectar lo que pida servidor.
- `_` no es identificador válido (Java 9+). Los presets de íconos usan `o` como transparente.
- La cartilla se reconoce por la marca PDC, no por el id del mapa: todo ítem de cartilla nuevo debe
  pasar por `BingoMapManager.giveMap`. Todavía se puede guardar en un cofre o un marco (no es trampa:
  solo se pierde la cartilla hasta `/bingo map`).
