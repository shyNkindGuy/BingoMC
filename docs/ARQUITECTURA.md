# Arquitectura — AdaptiveBingo (BingoMC)

Este documento describe **cómo está hoy** el plugin y **a dónde va**. El orden de trabajo para llegar
está en [`PLAN.md`](PLAN.md); el diagnóstico y la viabilidad en [`ANALISIS.md`](ANALISIS.md).

## 1. Hoy (v1.0, commit 4705275)

Un solo módulo Maven, paquete `com.shyNkindguy.bingo`, ~1.100 líneas.

```mermaid
flowchart LR
    subgraph Bukkit
        EV[Eventos: pickup, craft, horno, balde, click]
        CMD["/bingo start|map"]
    end
    CMD --> BG[BingoGame<br/>estado + cartillas por UUID + timer 20 min]
    EV --> OL[ObjectiveListener] -->|completePickup Material| BG
    BG --> BC[BingoCard 5x5] --> CELL[BingoCell<br/>BingoObjective + completed]
    BG --> WIN[WinConditionChecker<br/>filas, columnas, diagonales]
    OL --> SB[BingoScoreBoard]
    OL --> MM[BingoMapManager] --> MR[BingoMapRenderer<br/>mapa 128x128 en mano izquierda]
    MR --> ICO[MapIconRegistry + IconPresets<br/>sistema viejo de íconos]
    ICO2[icon/ IconRegistry...<br/>refactor a medias] -.-> MR
```

Limitaciones de diseño (no son bugs, son lo que impide escalar):

- **Todo gira en torno a `Material`**: una casilla = "tener este ítem". No hay cantidades, mobs, logros
  ni condiciones; `ObjectiveType` existe pero nadie lo usa.
- **Los 25 objetivos están escritos en el código** (`ObjectiveFactory`): no hay pool, ni dificultad, ni
  configuración.
- **La lógica depende de Bukkit**: no se puede probar sin servidor (y el contenedor de Claude no puede
  bajar `paper-api`).
- **Estado plano** (`WAITING/RUNNING/ENDED`) sin lobby, cuenta regresiva ni configuración de partida.
- **Sin equipos**: cada jugador tiene su cartilla; no hay forma de compartir casillas ni de hacer lockout.

## 2. Principios del diseño objetivo

1. **Núcleo puro + adaptador Paper.** La lógica (cartilla, tareas, progreso, condiciones, victoria,
   generador) vive en un módulo `core` **sin dependencias de Bukkit**, probado con JUnit. El módulo
   `plugin` traduce eventos de Paper a eventos del núcleo y pinta la UI. Mismo enfoque que
   [BingoReloaded](https://github.com/Steaf23/BingoReloaded) (`common` + `paper`).
2. **Todo por datos.** Tareas, listas, cartillas, modos y logros se definen en YAML dentro de
   `plugins/AdaptiveBingo/`. El código no tiene objetivos ni textos fijos.
3. **Claves de texto, no enums.** En el núcleo un ítem es `"minecraft:diamond"`, un mob
   `"minecraft:zombie"`, un logro `"minecraft:story/mine_diamond"`. El adaptador convierte desde
   `Material`/`EntityType`/`Advancement`. Así el núcleo no se rompe con cada versión de Minecraft.
4. **Equipos siempre.** Jugar solo = equipo de 1. El progreso se guarda por equipo.
5. **Partida = máquina de estados** con fases explícitas y transiciones probadas.
6. **Eventos de dominio.** El núcleo publica `CasillaCompletada`, `PartidaTerminada`, etc.; la UI, las
   estadísticas y los logros se suscriben. Nada llama a la UI desde la lógica.

## 3. Módulos y paquetes

```
BingoMC/
├── pom.xml                      (padre, Java 21, Paper 1.21.11)
├── core/                        sin Bukkit · tests JUnit · corre en cualquier JVM
│   └── com.shyNkindguy.bingo.core
│       ├── task/                Task, TaskType, ItemTask, KillTask, AdvancementTask,
│       │                        StatisticTask, SetTask (any_of / all_of)
│       ├── condition/           Condition, InDimension, TimeOfDay, InBiome, BelowY, NoDeath, AllOf/AnyOf
│       ├── event/               TaskEvent (sealed): ItemObtained, EntityKilled, AdvancementDone,
│       │                        StatisticChanged · EventContext (dimensión, bioma, hora, Y, muertes)
│       ├── card/                Card (N×N), Cell, CellState
│       ├── catalog/             Catalog, TaskList + Tier, CardSpec, CardGenerator, lector de YAML
│       ├── progress/            ProgressTracker (por equipo), TaskProgress (n/m)
│       ├── win/                 WinMode: Lines, Blackout, Lockout, CompleteX, TimeOnly (2.3 ✔)
│       ├── game/                GameSession, Phase (LOBBY, COUNTDOWN, RUNNING, ENDED), GameSettings (2.1 ✔)
│       ├── team/                Team, TeamColor, TeamRegistry (2.2 ✔)
│       ├── bus/                 DomainEvents (CellCompleted, GameEnded) (3.1 ✔)
│       ├── stats/               PlayerStats, StatsBook, StatsRepository (3.1 ✔)
│       ├── achievement/         Achievement, GameRule/CellRule, AchievementTracker (3.2 ✔)
│       ├── item/                SpecialItem, ItemEffect, Reroll, BiomeTargets (3.3 ✔)
│       ├── status/              PlayerStatus, ItemSet, StatusResolver (3.4 ✔)
│       └── hud/                 HudMode (izquierda/derecha/mapa/ocultar), HudSettings (5.3 ✔)
└── plugin/                      Paper 1.21.11 · depende de core
    └── com.shyNkindguy.bingo
        ├── AdaptiveBingo        arranque: carga config, crea servicios, registra listeners/comandos
        ├── commands/            /bingo start|stop|pause|hud|map|card|team|reload|stats|top|logros|item|conjunto
        ├── api/ + hooks/        AdaptiveBingoApi (ServicesManager) y PlaceholderAPI (3.5 ✔, docs/API.md)
        ├── config/              CatalogService (tasks/ + cards.yml + config.yml), TaskAvailability
        ├── events/              traducen eventos de Paper → TaskEvent (+ EventContext) y sesión/pack
        ├── adapter/             Keys (Material/EntityType/Statistic/Advancement ↔ "minecraft:...")
        ├── icon/                IconLoader (sprites 16×16 + refs HUD), IconRegistry, ColoredIcons, TaskIcons (5.2 ✔)
        ├── ui/hud/              HudPackBuilder, HudPackServer, HudComposer, HudSprites, HudService (5.3 ✔)
        ├── ui/                  BingoMapRenderer, CardMenu (GUI), BingoScoreBoard, GameBossBar, Texts
        └── storage/             StatsService (3.1 ✔; StatsRepository YAML en core/stats, SQLite después)
```

Desde la tarea 1.1 el repo ya tiene esta forma: `core/` (hoy `task/`, `event/`, `progress/`, `card/`,
`catalog/` y `win/`) y `plugin/` (con `adapter/Keys` y `config/CatalogService`). Los paquetes que faltan
se crean así a medida que llegan sus tareas.

## 4. Modelo de dominio

```mermaid
classDiagram
    class Task {
        <<interface>>
        +id() String
        +displayName() String
        +icon() String
        +target() int
        +apply(TaskEvent, EventContext, TaskProgress) TaskProgress
    }
    Task <|.. ItemTask : item + cantidad
    Task <|.. KillTask : mob + cantidad
    Task <|.. AdvancementTask : logro de MC
    Task <|.. StatisticTask : estadística ≥ N
    Task <|.. SetTask : any_of N / all_of
    Task <|.. ConditionalTask
    ConditionalTask o-- Task : envuelve
    ConditionalTask o-- Condition : 1..*
    class Condition {
        <<interface>>
        +test(EventContext) boolean
    }
    class Card {
        +size int
        +cells Cell[][]
    }
    Card *-- Cell
    Cell o-- Task
    Cell *-- CellState : por equipo
    class GameSession {
        +phase Phase
        +settings GameSettings
        +teams TeamRegistry
        +card(TeamId) Card
    }
    GameSession o-- WinCondition
    GameSession o-- Card
```

- **`Task.apply`** recibe un evento y devuelve el progreso nuevo (inmutable). Desde la tarea 1.5 es
  `apply(TaskEvent, EventContext, TaskProgress)` en `core/task` (con un `apply(evento, progreso)` por defecto
  sin contexto). Un `ItemTask` de "16 troncos de roble" avanza con `ItemObtained("minecraft:oak_log",
  total=…)`; un `KillTask` con `EntityKilled`; un `SetTask any_of 3` mira el inventario entero
  (`InventoryScanned`) y cuenta cuántos de sus ítems tiene a la vez (el máximo, como todo progreso).
- **`ConditionalTask`** = tarea + condición (`core/condition`: `InDimension`, `TimeOfDay`, `InBiome`,
  `BelowY`, `NoDeath`, `AllOf`, `AnyOf`): "chuleta **en el Nether**", "mata una gallina **de noche**",
  "oro crudo **debajo de Y 0**". Solo deja pasar el evento si la condición se cumple en el `EventContext`
  de ese momento (lo arma el plugin: `PlayerContexts`). `Task.base()` da la tarea de adentro, para saber
  el tipo. Las condiciones son las mismas piezas que después usan los logros (Fase 3).
- **`CellState`**: `PENDIENTE`, `EN_PROGRESO(n/m)`, `COMPLETADA(equipo, segundo)`, `BLOQUEADA` (lockout).
- **`WinCondition`** (estrategia): `Line(n)` (n líneas), `Blackout` (carta llena), `Lockout` (la casilla
  es del primero; gana la mayoría y se elimina a quien ya no alcanza), `CompleteX(n)`, `TimeLimit` (al
  acabar el tiempo gana quien tenga más; empate → desempate o muerte súbita).
- **Fases** de `GameSession`:

```mermaid
stateDiagram-v2
    [*] --> LOBBY
    LOBBY --> COUNTDOWN : /bingo start (admin)
    COUNTDOWN --> LOBBY : /bingo stop
    COUNTDOWN --> RUNNING : 10 s
    RUNNING --> ENDED : WinCondition cumple · tiempo agotado · /bingo stop
    ENDED --> LOBBY : resumen + reset
```

## 5. Flujo de un evento

```mermaid
sequenceDiagram
    participant P as Paper (EntityPickupItemEvent…)
    participant L as listener/
    participant S as GameSession (core)
    participant T as ProgressTracker
    participant W as WinCondition
    participant B as DomainEvents
    participant U as UI (mapa, scoreboard, bossbar)
    P->>L: evento
    L->>L: Material → "minecraft:diamond", arma EventContext
    L->>S: onTaskEvent(jugador, TaskEvent, ctx)
    S->>T: aplicar a la cartilla del equipo
    T-->>S: casillas que cambiaron
    S->>B: CellCompleted(equipo, casilla)
    S->>W: ¿ganó alguien?
    W-->>S: sí → ENDED
    B->>U: redibujar mapa del equipo, título + sonido, anuncio
```

Detección de ítems: en vez de mirar el ítem clicado (hoy se puede marcar una casilla con solo hacer
clic en un cofre), el listener revisa **el inventario del jugador** un tick después de pickup, craft,
horno, balde o clic, y emite `ItemObtained` con el total real.

## 6. Configuración por datos (YAML)

Así se leen desde las tareas 1.3–1.5 (`tipo` por defecto `item`, también en español: `matar`, `logro`,
`estadistica`, `alguno`, `todos`; `cantidad` por defecto 1; `id` por defecto `<tipo>:<qué>`, con
`[condiciones]` al final si las tiene; `icono` y `condiciones` opcionales en todas):

```yaml
# plugins/AdaptiveBingo/tasks/basicos.yml
lista: basicos
tier: D
tareas:
  - { item: oak_log, nombre: Tronco de roble, cantidad: 16 }
  - { item: bread, nombre: Pan }
  - { tipo: matar, mob: zombie, nombre: Zombi, cantidad: 3, icono: zombie_head }

# plugins/AdaptiveBingo/tasks/dificiles.yml
lista: dificiles
tier: S
tareas:
  - { item: diamond, nombre: Diamante, cantidad: 3 }
  - { tipo: logro, logro: story/enter_the_nether, nombre: Entrar al Nether }
  - { tipo: alguno, nombre: 3 lanas distintas, necesita: 3,
      de: [white_wool, red_wool, blue_wool, yellow_wool, black_wool] }
  - { tipo: todos, nombre: Herramientas de hierro, de: [iron_pickaxe, iron_axe, iron_shovel] }
  - { item: cooked_porkchop, nombre: Chuleta en el Nether, condiciones: [ { dimension: nether } ] }
  - { item: sand, nombre: Arena, cantidad: 8,
      condiciones: [ { alguna: [ { bioma: desert }, { bioma: beach } ] } ] }
  - { tipo: matar, mob: zombie, nombre: Zombi de noche sin morir, condiciones: [ { hora: noche, sin_morir: true } ] }
  - { tipo: estadistica, estadistica: jump, nombre: Saltos, cantidad: 500 }
  - { tipo: estadistica, estadistica: mine_block, de: stone, nombre: Piedra picada, cantidad: 64 }
```

```yaml
# plugins/AdaptiveBingo/cards.yml — cuántas tareas salen de cada lista
por_defecto: normal
cartillas:
  normal:
    tamaño: 5                      # de 3 a 7
    listas:
      basicos:   { min: 8, max: 12 }
      medios:    { min: 8, max: 14 }
      dificiles: { min: 2, max: 4 }
  rapida:
    tamaño: 3
    listas: { basicos: { min: 5, max: 7 }, medios: { min: 2, max: 4 } }
```

El generador (`CardGenerator`) elige con semilla (`/bingo start [cartilla] [semilla]`: partidas
repetibles), sin repetir tareas (los ids son únicos en todo el catálogo), respetando los mínimos y
máximos de cada lista (idea de las listas de BingoReloaded y los tiers S–D de
[minecraft-bingo](https://github.com/Extremelyd1/minecraft-bingo)). Todo se valida al leer: un error
en `/bingo reload` dice archivo y tarea ("tasks/basicos.yml, tarea 3: falta nombre") y deja el
catálogo anterior.

## 7. Capa de servidor (Fase 3, encima del bingo)

Todo se cuelga de `DomainEvents`; el bingo no sabe que existe.

| Pieza | Qué es | Reutiliza |
|---|---|---|
| `PlayerProfile` + `StatsRepository` | partidas, victorias, casillas, mejor tiempo por jugador; YAML primero, SQLite después (misma interfaz) | eventos `GameEnded`, `CellCompleted` |
| `Achievement` (logros propios) | `achievements.yml`: disparador + condiciones ("gana 5 partidas", "carta llena en < 30 min", "lockout sin morir") | `Condition` del núcleo |
| Ítems especiales | ítems marcados con `PersistentDataContainer` (reroll de casilla, brújula al bioma, escudo anti-PvP) para un modo "Caos" | `Task`/`SetTask` para entregarlos como recompensa |
| Conjuntos de objetos | llevar N piezas marcadas da un bonus | `SetTask` (all_of) para la detección |
| Estados del jugador (`PlayerStatus`) | modificadores de partida o recompensa: velocidad, visión nocturna, sin hambre | se aplican al entrar a `RUNNING` y se quitan en `ENDED` |

## 8. UI/UX

- **Cartilla visual híbrida (HUD superior + Mapa `16×16`, tareas 5.2 y 5.3):**
  - **HUD en esquina superior izquierda o derecha** (`ui/hud/`): `HudPackBuilder` genera en memoria un mini
    Resource Pack determinista (~20 KB, sin redistribuir PNGs de Mojang) y `HudPackServer` lo sirve por HTTP al
    entrar; `HudComposer` compone las `N×N` casillas en una `BossBar` morada invisible (`ShadowColor.none()`,
    avance neto `0 px`) con marcos dentados de logro, emblemas temáticos por condición y **mano izquierda libre**.
  - **Fallback automático a mapa `16×16`** (`PlayerResourcePackStatusEvent` o `/bingo hud mapa`): renderer
    contextual por jugador con sprites `16×16` reales cacheados desde Mojang (`cache/icons-1.21.11.bin`, o
    `ColoredIcons` offline), `tintCompleted`, tilde pixel-art, bloqueo en lockout y clic derecho para abrir
    `/bingo card`.
  - **Carrusel de conjuntos:** cada 1,5 s rota entre los objetos que aún faltan por conseguir junto al contador
    `1/3`, tanto en el HUD como en el mapa.
- **GUI de la cartilla** (`/bingo card` o clic derecho con el mapa): inventario 6×9 con el ítem de cada casilla y lore de progreso.
- **Scoreboard** sin parpadeo (líneas con `Team` en vez de reiniciar puntajes), **bossbar** con el tiempo,
  **título + sonido** al completar, anuncio global con el color del equipo.
- **Textos en `messages.yml`** (español por defecto), nunca en el código.
