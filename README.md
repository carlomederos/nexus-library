<div align="center">

<img src="docs/images/banner.png" alt="Nexus Library: todos tus juegos, en una biblioteca con alma de consola" width="100%">

<br><br>

[![Versión](https://img.shields.io/github/v/release/carlomederos/nexus-library?style=for-the-badge&label=versi%C3%B3n&color=7C5CFF)](https://github.com/carlomederos/nexus-library/releases/latest)
[![Descargas](https://img.shields.io/github/downloads/carlomederos/nexus-library/total?style=for-the-badge&label=descargas&color=2EE6A6)](https://github.com/carlomederos/nexus-library/releases)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#instalación)
[![Licencia MIT](https://img.shields.io/badge/licencia-MIT-38D9FF?style=for-the-badge)](LICENSE)

<br>

<a href="https://github.com/carlomederos/nexus-library/releases/latest/download/NexusLibrary.apk"><img src="docs/images/descargar.png" alt="Descargar APK" width="318"></a>

<sub>Gratis · Sin anuncios · ≈ 4 MB · <a href="https://github.com/carlomederos/nexus-library/releases">Todas las versiones</a></sub>

</div>

<br>

**Nexus Library** reúne en un solo lugar los juegos instalados en tu Android y las ROMs de tus emuladores, y los presenta como una consola: carátulas grandes, un carrusel con el arte de cada juego, navegación completa con mando y un **Game Booster** que prepara el teléfono cada vez que pulsas **Jugar**. Sin cuentas, sin anuncios y sin analíticas.

<p align="center">
  <a href="#capturas">Capturas</a> ·
  <a href="#funciones">Funciones</a> ·
  <a href="#cómo-funciona">Cómo funciona</a> ·
  <a href="#consolas-y-emuladores">Consolas</a> ·
  <a href="#instalación">Instalación</a> ·
  <a href="#primeros-pasos">Primeros pasos</a> ·
  <a href="#privacidad-y-permisos">Privacidad</a> ·
  <a href="#compilar-desde-el-código">Compilar</a>
</p>

## Capturas

<p align="center">
  <img src="docs/images/captura-inicio.png" width="49%" alt="Inicio: carrusel con el arte de cada juego y la fila Continuar jugando">
  <img src="docs/images/captura-biblioteca.png" width="49%" alt="Biblioteca con las carátulas de todos los juegos">
</p>
<p align="center">
  <img src="docs/images/captura-actividad.png" width="49%" alt="Actividad: tiempo jugado y gráfica de los últimos 7 días">
  <img src="docs/images/captura-booster.png" width="49%" alt="Game Booster con sus opciones">
</p>
<p align="center"><sub>Inicio · Biblioteca · Actividad · Game Booster. Las capturas usan juegos de demostración.</sub></p>

## Funciones

### Una biblioteca para todos tus juegos

- Detecta automáticamente los **juegos instalados** de Android y agrega las **ROMs** de las carpetas que elijas.
- **Inicio estilo consola**: carrusel con el fondo de cada juego, fila *Continuar jugando* y acceso directo a jugar.
- **Búsqueda**, orden (A–Z, recientes o agregados), **filtros por consola**, favoritos y juegos ocultos.
- Carátulas de tres tamaños y la opción de agregar a mano cualquier app.

### Carátulas y descripciones automáticas

- Las ROMs reciben carátula sin hacer nada, de la colección libre [libretro-thumbnails](https://github.com/libretro-thumbnails/libretro-thumbnails).
- Con una API key gratuita de [SteamGridDB](https://www.steamgriddb.com) también llegan carátulas para los juegos de Android, fondos y logos.
- Cada juego muestra su descripción de Wikipedia.

### Tus emuladores de siempre

- Cada ROM se abre en el emulador que elijas: RetroArch, PPSSPP, Dolphin, DuckStation, melonDS y [más](#consolas-y-emuladores).
- Un emulador por consola o uno distinto para un juego concreto; también sirve cualquier otra app instalada.
- Guías para dejar cada emulador listo.

### Game Booster

Al pulsar **Jugar**, Nexus prepara el teléfono, y al salir del juego lo deja todo como estaba.

- **No molestar**, pantalla siempre encendida, **brillo fijo** y rotación bloqueada.
- **Burbuja flotante** con batería, temperatura, duración de la partida y controles de música.
- Aviso si el teléfono se calienta demasiado.
- Mosaico **Modo juego** en los ajustes rápidos, para activarlo sin abrir la app.

### Actividad

- Tiempo jugado en total y esta semana, número de partidas y tus juegos más jugados.
- Gráfica de los últimos 7 días.

### Widgets para la pantalla de inicio

<img src="docs/images/widgets.png" alt="Widgets de Nexus Library: Continuar jugando, Estado, Esta semana, Favoritos y Juegos de una consola" width="100%">

**Continuar jugando**, **Favoritos**, **Juegos de una consola**, **Estado** (batería, temperatura, RAM y el control conectado con su batería) y **Esta semana**, en varios tamaños.

### Hecha para jugar con mando

- Todo se controla con el mando: D-pad para moverte, A y B para abrir y volver, L1/R1 para cambiar de pestaña y la palanca derecha para desplazarte.
- Los botones en pantalla se dibujan como los de tu control: PlayStation, Xbox o genérico.
- Aviso opcional al conectar un control, con acceso directo a Nexus o al Modo juego.

### Y además

- **Modo consola**: usa Nexus como pantalla de inicio del teléfono.
- **Fondo** animado, oscuro, con una imagen tuya o con un video en bucle.
- Barra superior con RAM, temperatura, batería, hora y controles de música.
- **Copia de seguridad** de favoritos, ocultos, tiempo jugado, partidas y emuladores elegidos.

## Cómo funciona

<img src="docs/images/como-funciona.png" alt="Tus juegos y ROMs pasan por Nexus Library, que los ordena con carátulas y estadísticas, y se abren en su app o en tu emulador" width="100%">

## Consolas y emuladores

| Sistema | Emuladores compatibles |
| --- | --- |
| NES · Super Nintendo | RetroArch |
| Game Boy · Game Boy Color | RetroArch |
| Game Boy Advance | RetroArch, Pizza Boy GBA, My Boy! |
| Nintendo 64 | RetroArch, Mupen64Plus FZ |
| Nintendo DS | RetroArch, DraStic, melonDS |
| Nintendo 3DS | Azahar / Lime3DS |
| GameCube · Wii | Dolphin |
| Nintendo Switch | Eden, Citron |
| Sega Genesis / Mega Drive | RetroArch |
| PlayStation | RetroArch, DuckStation |
| PlayStation 2 | NetherSX2 / AetherSX2 |
| PlayStation Portable | RetroArch, PPSSPP |

Si usas otro emulador, puedes elegir cualquier app instalada. Nexus no incluye emuladores, juegos, ROMs ni BIOS.

## Instalación

1. Descarga **[NexusLibrary.apk](https://github.com/carlomederos/nexus-library/releases/latest/download/NexusLibrary.apk)** desde tu teléfono, o búscala en la página de [versiones](https://github.com/carlomederos/nexus-library/releases).
2. Ábrela. Si Android lo pide, permite **Instalar apps desconocidas** para tu navegador o tu administrador de archivos.
3. Toca **Instalar**. Si Play Protect muestra un aviso (pasa con las apps que no vienen de Google Play), toca **Más detalles** y luego **Instalar de todas formas**.

> **Para actualizar**, descarga la versión nueva e instálala encima: tus juegos, tiempos y ajustes se conservan. Si quieres enterarte de cada versión nueva, puedes seguir este repositorio con [Obtainium](https://github.com/ImranR98/Obtainium).

## Primeros pasos

1. **Agrega tus ROMs**: en *Ajustes → Emuladores y ROMs → Configurar emuladores y carpetas*, elige las carpetas donde tienes tus ROMs y el emulador de cada consola. Los juegos de Android aparecen solos.
2. **Carátulas (opcional)**: las ROMs ya tienen carátula. Para los juegos de Android, fondos y logos, crea una cuenta gratis en [steamgriddb.com](https://www.steamgriddb.com), copia tu API key (*Preferencias → API*) y pégala en *Ajustes → Carátulas · SteamGridDB*.
3. **Game Booster**: en la pestaña *Booster*, activa las opciones que quieras y concede los permisos que pida; cada uno explica para qué sirve.
4. **Widgets**: mantén presionada la pantalla de inicio, entra a *Widgets* y busca Nexus Library. El mosaico *Modo juego* se agrega desde el Booster.
5. **Mando**: conéctalo y úsalo en toda la app. En *Ajustes → Mando* puedes activar el aviso al conectarlo.

## Privacidad y permisos

Nexus no tiene cuentas, anuncios ni analíticas. Tu biblioteca, tus tiempos y tus ajustes se quedan en el teléfono; la lista de apps instaladas solo se usa para encontrar tus juegos y emuladores, y nunca sale del dispositivo. Nexus se conecta a internet únicamente para:

- buscar **descripciones en Wikipedia**, enviando el nombre del juego;
- descargar **carátulas** de libretro-thumbnails (en GitHub), sin enviar nada tuyo, y, si guardas tu API key, de **SteamGridDB**, enviando el nombre del juego y tu key;
- mostrar la **portada de la canción** que suena en Spotify, si Spotify la anuncia, enviando el id de la canción.

Todos los detalles están en la [política de privacidad](PRIVACY.md).

| Permiso | Para qué se usa | ¿Es necesario? |
| --- | --- | --- |
| Internet | Carátulas y descripciones | Sí |
| Notificaciones | Modo juego activo, aviso de temperatura y de control conectado | Opcional |
| Acceso a "No molestar" | Silenciar notificaciones mientras juegas | Opcional |
| Modificar ajustes del sistema | Brillo fijo, pantalla encendida y rotación | Opcional |
| Acceso a uso de apps | Saber cuándo sales del juego, restaurar todo y contar tu tiempo | Recomendado |
| Mostrar sobre otras apps | Burbuja de rendimiento | Opcional |
| Dispositivos cercanos | Nombre y batería del control Bluetooth | Opcional |

Nexus no pide acceso a tus notificaciones, ni a tus contactos, fotos o ubicación.

## Compilar desde el código

**Requisitos:** JDK 17 o superior (Android Studio ya lo trae) y el SDK de Android con la plataforma 37.1, que Gradle descarga sola si falta.

```bash
git clone https://github.com/carlomederos/nexus-library.git
cd nexus-library
./gradlew assembleDebug       # APK de prueba (se instala junto a la normal)
./gradlew testDebugUnitTest   # pruebas unitarias
```

En Windows usa `gradlew.bat`. Las APK quedan en `app/build/outputs/apk/`. `assembleRelease` genera la versión optimizada con R8, sin firmar: fírmala con tu propia clave para instalarla. Más detalles en la [guía técnica](docs/DESARROLLO.md) y en la [guía de publicación](docs/PUBLICACION.md).

### Estructura del proyecto

| Módulo | Contenido |
| --- | --- |
| `app` | Interfaz con Jetpack Compose, navegación, ajustes y widgets |
| `booster` | Game Booster: servicio del modo juego, burbuja y mosaico de ajustes rápidos |
| `launcher` | Abre juegos y ROMs, y el catálogo de emuladores |
| `scanner:android` · `scanner:roms` | Detección de juegos instalados y de ROMs |
| `core:data` | Repositorios, sincronización de la biblioteca y copias de seguridad |
| `core:database` | Base de datos local con Room |
| `core:network` | Clientes de SteamGridDB, libretro-thumbnails y Wikipedia |
| `core:model` · `core:designsystem` | Modelos compartidos, tema y componentes visuales |

**Tecnologías:** Kotlin, Jetpack Compose (Material 3), Hilt, Room, Ktor, Coil, Media3, Glance, WorkManager y DataStore.

## Licencia

Nexus Library se distribuye bajo la [licencia MIT](LICENSE).

Nexus Library no está afiliada a Nintendo, Sony, Sega ni a los autores de los emuladores mencionados; las marcas pertenecen a sus dueños. Usa solo juegos que tengas derecho a usar. Las descripciones provienen de [Wikipedia](https://www.wikipedia.org) (CC BY-SA) y las carátulas de [libretro-thumbnails](https://github.com/libretro-thumbnails/libretro-thumbnails) y [SteamGridDB](https://www.steamgriddb.com).

<br>

<div align="center">
  <img src="branding/nexus-mark.svg" width="48" alt="">
  <br>
  <sub>Hecha por <a href="https://github.com/carlomederos">carlomederos</a></sub>
</div>
