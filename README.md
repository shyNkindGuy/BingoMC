# AdaptiveBingo (BingoMC)

Plugin de bingo para servidores **Paper 1.21.11** de Minecraft (Java 21). Cada jugador o equipo recibe una cartilla
(5×5 por defecto) de objetivos visible **fija en la esquina superior izquierda o derecha de la pantalla** (dejando la
mano izquierda libre para escudo o tótem gracias a un Resource Pack ligero automático, con respaldo automático a un
mapa con sprites `16×16` reales si el jugador no carga el pack); gana el primero en completar una línea (fila, columna
o diagonal) o según el modo elegido. Antes de empezar hay una cuenta regresiva; si se acaba el tiempo (20 minutos por
defecto), gana quien tenga más casillas (o empatan los que tengan más).

| Comando | Qué hace |
|---|---|
| `/bingo start [perfil] [cartilla] [semilla]` | Empieza la partida con todos los jugadores conectados (permiso `bingo.admin`, ops por defecto). Acepta un perfil de `config.yml` (`demo`, `clasico`, `lockout`, `caos`), una cartilla de `cards.yml` y una semilla en cualquier orden |
| `/bingo stop` | Detiene la partida en curso (permiso `bingo.admin`) |
| `/bingo pause` | Pausa la partida (el tiempo no corre y nadie se mueve) o la sigue (permiso `bingo.admin`) |
| `/bingo reload` | Vuelve a leer los YAML (`config.yml`, `cards.yml`, `tasks/*.yml`, etc.) y regenera el pack del HUD; si tienen un error, dice dónde y sigue con los de antes (permiso `bingo.admin`) |
| `/bingo hud [izquierda\|derecha\|mapa\|ocultar]` | Mueve tu cartilla arriba a la izquierda o a la derecha (mano izquierda libre), pasa al mapa `16×16` o la oculta |
| `/bingo map` | Vuelve a dar el mapa físico con la cartilla |
| `/bingo card` | Abre la cartilla en un cofre, con el avance de cada casilla en su descripción (también con clic derecho llevando el mapa en la mano principal) |
| `/bingo item <id> [jugador]` | Da un ítem especial de `items.yml` (permiso `bingo.admin`) |
| `/bingo conjunto <id> [jugador]` | Da todas las piezas de un conjunto de `sets.yml` (permiso `bingo.admin`) |
| `/bingo logros` | Los logros: los que ya tienes y los que te faltan, con lo que piden |
| `/bingo top [victorias\|partidas\|casillas\|tiempo]` | Los 10 mejores del servidor (por defecto, por victorias) |
| `/bingo stats [jugador]` | Tus estadísticas (o las de otro): partidas, victorias, casillas y la victoria más rápida. Las partidas detenidas con `/bingo stop` no cuentan |
| `/bingo team unir <color>` · `salir` · `lista` | Armar equipos antes de la partida (rojo, azul, verde, amarillo, celeste, morado, naranja, rosa, blanco, gris). Quien no tiene equipo juega solo |
| `/bingo team random [n]` | Reparte a todos al azar en `n` equipos (2 por defecto; permiso `bingo.admin`) |

En equipo, la cartilla es compartida: lo que completa uno cuenta para todos. En el chat, `#mensaje` lo lee
solo tu equipo.

## Tareas y cartillas
La primera vez que arranca, el plugin crea en `plugins/AdaptiveBingo/`:
- `tasks/basicos.yml`, `tasks/medios.yml`, `tasks/dificiles.yml`: listas de tareas, cada una con su
  dificultad (`tier` S–D). Cualquier otro `.yml` en `tasks/` es otra lista. Tipos de tarea: tener un ítem
  (`item`, con cantidad), matar mobs (`matar`), conseguir un logro de Minecraft (`logro`; al empezar se le
  quitan a cada jugador los logros de su cartilla para que cuenten), llegar a una estadística desde que
  empezó la partida (`estadistica`: saltos, bloques picados…) y conjuntos (`alguno`: "3 lanas de colores
  distintos"; `todos`: "las 3 herramientas de hierro", con carrusel animado cada 1,5 s entre los ítems que
  aún faltan y contador `1/3`). Cualquier tarea puede llevar `condiciones`:
  dimensión, de día o de noche, bioma, debajo de cierta Y o sin haber muerto (con emblemas propios en el HUD
  y punto morado en el mapa).
- `cards.yml`: las cartillas (`normal` 5×5, `media` 4×4 y `rapida` 3×3) con cuántas tareas salen de cada lista.
- `config.yml`: cómo se juega: cartilla por defecto, vista inicial de la cartilla (`hud`: `izquierda`,
  `derecha`, `mapa` u `ocultar`, más `hud_puerto: 8765` o `hud_url` para servir automáticamente el mini
  Resource Pack del HUD), segundos de cuenta regresiva (10; durante la cuenta
  nadie se mueve), minutos de partida (20; 0 = sin límite), PvP, una semilla fija opcional y el modo:
  `linea` (o `2 lineas`…), `carta llena`, `10 casillas`, `lockout` (la casilla es del primer equipo que la
  completa) o `tiempo` (gana quien tenga más al final; si empatan, quien llegó primero). Y cómo empieza:
  `dispersion` (repartir a los equipos en círculo a N bloques del spawn y fijar ahí su reaparición),
  `borde` (borde del mundo durante la partida), `limpiar_inventario` (vacía inventario y prepara vida, hambre,
  XP, efectos, modo supervivencia y hora de día) y un `kit` para cada jugador; además trae `perfiles` listos
  (`demo`, `clasico`, `lockout`, `caos`) para `/bingo start <perfil>`. Y cómo termina: un resumen en el chat
  (casillas de cada equipo, las del ganador con el tiempo y quién, y el MVP), fuegos artificiales durante
  `espera_final` segundos y, si se quiere, `volver_al_terminar` (cada uno a donde estaba al empezar, con su
  modo de juego y respawn anteriores) y `limpiar_al_terminar`.

- `messages.yml`: todos los textos del juego (con colores `&` y variables `{jugador}`); si borras uno, vuelve
  el de por defecto.
- `achievements.yml`: los logros propios (14 de ejemplo): al terminar una partida ("gana en menos de 10
  minutos", "gana sin morir", "gana 5 partidas", "gana en lockout") o al completar una casilla ("de noche",
  "en el Nether", "en el primer minuto"). Cada uno se desbloquea una vez por jugador y se avisa en el chat.
- `items.yml`: los ítems especiales del modo caos (`caos` en `config.yml`: cada cuántos minutos se reparte uno
  al azar). Se usan con clic derecho: el dado cambia una casilla sin completar por otra tarea, la brújula
  apunta al bioma que pide una casilla y el escudo hace que ningún jugador te pueda pegar por un rato. No
  cuentan para las casillas y se quitan al terminar.
- `sets.yml`: conjuntos (explorador, minero, nadador, glotón). Sus piezas salen en el modo caos o con
  `/bingo conjunto`; llevando suficientes piezas del mismo conjunto se tienen sus estados (velocidad, visión
  nocturna, prisa minera, sin hambre…). En `config.yml`, `estados` da estados a todos durante la partida.
- `stats.yml`: las estadísticas y los logros de cada jugador. Las escribe el plugin al terminar cada partida;
  si lo editas, que sea con el servidor apagado (si queda con un error, el plugin lo avisa y no lo pisa).

Quien entra al servidor con la partida empezada recibe su cartilla con las mismas tareas.

El formato está explicado en los comentarios de los propios archivos. Después de editar: `/bingo reload`.

Con [PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/) instalado, hay `%adaptivebingo_victorias%`,
`%adaptivebingo_top_victorias_1%` y más para scoreboards y hologramas; otros plugins pueden usar la API de Java.
Las dos cosas están en [docs/API.md](docs/API.md).

**Documentación:** [arquitectura](docs/ARQUITECTURA.md) · [plan de trabajo](docs/PLAN.md) · [API](docs/API.md) ·
[análisis y viabilidad](docs/ANALISIS.md)

## Compilar
```bash
mvn -B verify            # deja plugin/target/AdaptiveBingo-<versión>.jar (versión del pom.xml padre)
mvn -B -pl core verify   # solo el núcleo del bingo (no necesita el repositorio de Paper)
```
El proyecto tiene dos módulos: `core/` (la lógica del bingo, sin Bukkit) y `plugin/` (lo de Paper:
comandos, eventos, mapa); el `.jar` del plugin ya lleva `core` adentro.
Cada PR compila y corre los tests en GitHub Actions (`.github/workflows/build.yml`); el `.jar` queda
como artefacto del run.

---

## Tuto de crear BINGO PAPER MC DESDE 0, explicado por un bobo

JAVA 21 (NO ES NECESARIO LA ULTIMA VERSION, SE ELIGIRÁ EN EL IDE AL DESAROLLAR):
https://www.oracle.com/java/technologies/javase/jdk21-archive-downloads.html

LUEGO, COMPROBAR en CMD(terminal):
java -version
> java version "21.0.x"

PAPERMC SERVER 1.21.11 (LA QUE USA EL PLUGIN; PAPER 1.21 PIDE JAVA 21):
https://fill-ui.papermc.io/projects/paper/version/1.21.11

INTELLIJ IDEA (IDE JAVA RECOMENDADO):
https://www.jetbrains.com/es-es/idea/download/?section=windows

Luego, configuramos todo el IDE de preferencia INTELLIJ para utilizar la versión 21 de JAVA y elegimos MAVEN como libreria

Inicializaremos el JAR de el servidor Paper que instalamos antes, y cada que hagamos cambios en el plugin lo reemplazaremos desde la carpeta PLUGINS del Paper
