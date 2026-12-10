# Plan completo: Game Library nativa para Android

> Nombre provisional: **Nexus Library** (cámbialo cuando quieras).
> Objetivo: un “centro de juegos” al estilo consola (inspirado en la experiencia de SteamOS / Xbox, con un diseño **propio**) que reúna en un solo lugar los juegos nativos de Android y los juegos de emuladores (ROMs), descargue sus carátulas, los abra directamente y aplique un “modo juego” (booster ligero) al lanzarlos.

---

## 1. Alcance y qué es realista en Android

Antes de diseñar, conviene tener claro qué permite Android **sin root**, porque eso define el producto:

| Función | ¿Se puede? | Cómo |
|---|---|---|
| Listar todos los juegos instalados (APKs) | ✅ | `PackageManager` + `<queries>` en el manifest; filtro por `ApplicationInfo.category == CATEGORY_GAME` + heurísticas + marcado manual |
| Detectar ROMs de emuladores | ✅ | El usuario elige carpetas con el Storage Access Framework (SAF) y la app las escanea por extensión |
| Abrir un juego nativo | ✅ | `getLaunchIntentForPackage()` |
| Abrir una ROM directamente en su emulador | ✅ (casi siempre) | Intents específicos por emulador (plantillas configurables) |
| Descargar carátulas | ✅ | APIs: SteamGridDB, IGDB, libretro-thumbnails, ScreenScraper |
| Activar “No molestar” | ✅ | `NotificationManager.setInterruptionFilter` (permiso que el usuario concede una vez) |
| Brillo fijo, pantalla siempre encendida, volumen, rotación | ✅ | `WRITE_SETTINGS` (permiso especial) |
| Medir tiempo jugado | ✅ | `UsageStatsManager` (permiso de “Acceso a uso”) |
| Temperatura / estado térmico / batería | ✅ | `PowerManager.getCurrentThermalStatus()`, `getThermalHeadroom()`, `BatteryManager` |
| Overlay flotante durante el juego | ✅ | `SYSTEM_ALERT_WINDOW` |
| Forzar modo rendimiento del sistema, tasa de refresco, FPS reales de otro juego | ⚠️ Solo con **Shizuku** (ADB sin root) | `cmd game mode performance <pkg>`, `settings put system peak_refresh_rate`, `dumpsys SurfaceFlinger` |
| “Liberar RAM” matando apps | ❌ en la práctica | Android vuelve a levantar los procesos; es placebo y gasta batería. **No lo haremos.** |
| Overclock / gobernador de CPU | ❌ | Requiere root. Fuera de alcance |

**Decisión clave:** el booster será honesto: aplica ajustes reales (no molestar, brillo, pantalla encendida, modo rendimiento vía Shizuku si está disponible) y **restaura todo** al salir del juego. Nada de “limpiadores” falsos.

---

## 2. Stack tecnológico

| Capa | Elección | Motivo |
|---|---|---|
| Lenguaje | **Kotlin** 2.x | Estándar moderno de Android |
| UI | **Jetpack Compose** + Material 3 (tema propio) | Animaciones fluidas, fácil hacer UI tipo consola |
| UI para TV/mando | `androidx.tv:tv-material` (opcional) + manejo de foco propio | Navegación con gamepad |
| Arquitectura | **MVVM + UDF** (estado inmutable, `StateFlow`) | Predecible y testeable |
| DI | **Hilt** | Estándar |
| Base de datos | **Room** | Biblioteca de juegos, carátulas, sesiones |
| Preferencias | **DataStore** | Ajustes y perfiles del booster |
| Trabajo en segundo plano | **WorkManager** | Escaneo de ROMs y descarga de carátulas |
| Imágenes | **Coil 3** | Carga/caché de carátulas |
| Red | **Ktor Client** o Retrofit + kotlinx.serialization | APIs de carátulas |
| Colores dinámicos | `androidx.palette` | Fondo que cambia según la carátula |
| Permisos avanzados | **Shizuku API** (opcional) | Funciones “pro” del booster sin root |
| Backend mínimo | **Cloudflare Worker** (gratis) | Proxy para IGDB, para no meter secretos en el APK |
| minSdk / targetSdk | **26** / **35+** | `CATEGORY_GAME` existe desde API 26 |

---

## 3. Arquitectura y módulos

```
:app                      → Activity, navegación, tema, punto de entrada (también “launcher” opcional)
:core:designsystem        → Colores, tipografía, componentes (GameCard, Shelf, HeroBanner, FocusRing…)
:core:model               → Modelos de dominio (Game, Platform, Emulator, BoosterProfile…)
:core:database            → Room (entities, DAOs, migraciones)
:core:data                → Repositorios (GameRepository, ArtworkRepository, SessionRepository)
:core:network             → Clientes de SteamGridDB, IGDB (vía proxy), libretro-thumbnails, ScreenScraper
:scanner:android          → Detección de juegos instalados
:scanner:roms             → Escaneo de carpetas SAF, identificación de sistema y de ROM
:launcher                 → Lanzamiento de APKs y de ROMs (plantillas de emuladores)
:booster                  → Modo juego: perfiles, aplicar/restaurar ajustes, servicio en primer plano, overlay
:feature:home             → Pantalla principal tipo consola
:feature:library          → Biblioteca en cuadrícula con filtros
:feature:details          → Ficha del juego
:feature:emulators        → Configuración de sistemas/emuladores/carpetas
:feature:settings         → Ajustes, permisos, cuentas de APIs
```

Flujo de datos:

```
Scanners ──► Repositorio ──► Room ◄── WorkManager (carátulas/metadata)
                                │
                          ViewModels (StateFlow)
                                │
                        Compose UI ──► Launcher ──► Booster (aplica) ──► Juego
                                                         ▲
                              UsageStats/ForegroundService detecta salida ──► Booster (restaura)
```

---

## 4. Modelo de datos (Room)

```kotlin
@Entity data class GameEntity(
    @PrimaryKey val id: String,          // "apk:com.foo.bar" o "rom:<hash>"
    val title: String,
    val type: GameType,                  // NATIVE, ROM
    val platformId: String?,             // "android", "snes", "ps2", "psp", "switch"…
    val packageName: String?,            // si es nativo
    val romUri: String?,                 // content:// de la ROM
    val romCrc32: String?,               // para identificar con bases No-Intro/Redump
    val emulatorOverrideId: String?,     // emulador elegido para este juego
    val coverUrl: String?, val heroUrl: String?, val logoUrl: String?, val iconUrl: String?,
    val coverLocalPath: String?,         // caché local
    val dominantColor: Int?,             // de Palette
    val description: String?, val developer: String?, val releaseYear: Int?, val genres: String?,
    val isFavorite: Boolean, val isHidden: Boolean,
    val addedAt: Long, val lastPlayedAt: Long?, val totalPlayTimeMs: Long,
    val boosterProfileId: String?
)

@Entity data class PlatformEntity(id, name, shortName, extensions: List<String>, iconRes, defaultEmulatorId)
@Entity data class EmulatorEntity(id, name, packageName, launchTemplateJson, isInstalled)
@Entity data class RomFolderEntity(uri, platformId?, lastScanAt)
@Entity data class PlaySessionEntity(id, gameId, startedAt, endedAt)
@Entity data class CollectionEntity(id, name) + CollectionGameCrossRef
```

---

## 5. Detección de juegos

### 5.1 Juegos nativos (APK)

1. En el manifest, declarar visibilidad de apps lanzables (evita el permiso restringido `QUERY_ALL_PACKAGES`):
   ```xml
   <queries>
     <intent>
       <action android:name="android.intent.action.MAIN" />
       <category android:name="android.intent.category.LAUNCHER" />
     </intent>
   </queries>
   ```
2. `queryIntentActivities(MAIN + LAUNCHER)` → lista de apps.
3. Clasificar como juego si:
   - `applicationInfo.category == ApplicationInfo.CATEGORY_GAME`, **o**
   - el flag antiguo `FLAG_IS_GAME`, **o**
   - está en una lista local/remota de paquetes de juegos conocidos (JSON actualizable), **o**
   - el usuario lo marca manualmente como juego (“Añadir a biblioteca”).
4. Excluir los emuladores de la lista de juegos (se muestran en su sección propia).
5. Escuchar instalaciones/desinstalaciones con un `BroadcastReceiver` dinámico (`ACTION_PACKAGE_ADDED/REMOVED`) + reescaneo al abrir la app.

### 5.2 Juegos de emulador (ROMs)

1. El usuario agrega carpetas con `ACTION_OPEN_DOCUMENT_TREE` (SAF) y se guarda el permiso persistente (`takePersistableUriPermission`). Esto evita `MANAGE_EXTERNAL_STORAGE`, que Google Play restringe.
2. Estructura recomendada (pero no obligatoria): `ROMs/snes`, `ROMs/ps2`, `ROMs/psp`… Si la carpeta tiene nombre de sistema, se asigna automáticamente.
3. Tabla de sistemas → extensiones (ampliable):

   | Sistema | Extensiones |
   |---|---|
   | NES | .nes, .zip |
   | SNES | .sfc, .smc, .zip |
   | GB/GBC | .gb, .gbc |
   | GBA | .gba |
   | N64 | .n64, .z64, .v64 |
   | NDS | .nds |
   | 3DS | .3ds, .cci, .cxi |
   | GameCube/Wii | .iso, .rvz, .gcz, .wbfs |
   | PS1 | .cue/.bin, .chd, .pbp |
   | PS2 | .iso, .chd |
   | PSP | .iso, .cso, .chd |
   | Switch | .nsp, .xci |
   | Genesis/MD | .md, .gen, .smd |

   Extensiones ambiguas (`.iso`, `.chd`, `.zip`) se resuelven por carpeta, por cabecera del archivo o preguntando al usuario.
4. Juegos multi-disco: agrupar `.cue`/`.m3u` para mostrar un solo juego.
5. Identificación: calcular CRC32 (o leer cabecera / ID de disco en PS1/PS2/PSP) y cruzar con las bases de datos de libretro (No-Intro/Redump) para obtener el **nombre oficial** → esto hace que las carátulas coincidan mucho mejor.
6. Limpiar el nombre de archivo como respaldo: quitar `(USA)`, `[!]`, `(Rev 1)`, etc.
7. Escaneo en `WorkManager` con progreso visible y escaneo incremental (solo archivos nuevos/modificados).

---

## 6. Lanzamiento de juegos

### 6.1 Nativos
```kotlin
packageManager.getLaunchIntentForPackage(pkg)?.let {
    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(it)
}
```

### 6.2 ROMs: plantillas de emulador

Cada emulador lanza juegos de forma distinta y **cambian entre versiones**, así que no se programan “a fuego”: se definen en un **JSON de plantillas** que se puede actualizar sin sacar nueva versión de la app (y que el usuario avanzado puede editar).

```json
{
  "id": "retroarch_snes9x",
  "name": "RetroArch (Snes9x)",
  "package": "com.retroarch.aarch64",
  "activity": "com.retroarch.browser.retroactivity.RetroActivityFuture",
  "action": "android.intent.action.MAIN",
  "extras": {
    "ROM": "{file.path}",
    "LIBRETRO": "/data/data/com.retroarch.aarch64/cores/snes9x_libretro_android.so",
    "CONFIGFILE": "{retroarch.config}"
  },
  "data": null,
  "flags": ["NEW_TASK", "CLEAR_TASK"],
  "uriMode": "path"
}
```

- `uriMode`: `path` (ruta real), `content` (URI de SAF con `FLAG_GRANT_READ_URI_PERMISSION`) o `view` (`ACTION_VIEW` con la URI). Algunos emuladores solo aceptan rutas reales; para ellos se convierte la URI de SAF a ruta cuando sea posible.
- Plantillas iniciales a investigar y **probar en dispositivo real** (los nombres de actividades/extras deben verificarse con cada emulador): RetroArch (varios cores), PPSSPP, DuckStation, NetherSX2/AetherSX2, Dolphin, DraStic/melonDS, Azahar/Lime3DS (3DS), forks de Switch (Eden, Citron, etc.), My Boy!/Pizza Boy, Lemuroid, M64Plus FZ.
- Referencia útil: los frontends **ES-DE** y **Daijisho** documentan cómo lanzan cada emulador; sirven para validar las plantillas.
- Si el emulador no está instalado → mostrar botón “Instalar” que abre su página en Play Store / web oficial.
- Por juego se puede elegir otro emulador (ej.: PS1 en DuckStation o en RetroArch).

**Importante legal:** la app **no descarga ni enlaza ROMs, BIOS ni claves**. Solo organiza lo que el usuario ya tiene. Ponerlo en el aviso legal y en la ficha de la tienda.

---

## 7. Carátulas y metadatos

Orden de búsqueda por tipo de juego, con caché local y posibilidad de elegir manualmente:

| Fuente | Para | Qué da | Notas |
|---|---|---|---|
| **SteamGridDB** | Nativos y ROMs | Carátula vertical (grid), hero (banner ancho), logo, icono | Ideal para el look tipo Steam. API key gratuita (el usuario puede poner la suya) |
| **IGDB** (Twitch) | Nativos y ROMs | Carátula, descripción, género, año, capturas | Requiere client secret → pasar por **proxy** (Cloudflare Worker) |
| **libretro-thumbnails** | ROMs | Boxart, capturas de título y de juego | Gratis, por nombre No-Intro exacto (por eso importa identificar bien la ROM) |
| **ScreenScraper** | ROMs | Todo: cajas 2D/3D, videos, descripción | Requiere cuenta del usuario; límites por día |
| Icono de la app + Palette | Fallback nativos | Genera una carátula con el icono y degradado | Siempre disponible offline |

Pipeline:
1. Juego nuevo → `ArtworkWorker` en cola (con restricciones: red disponible; opción “solo Wi‑Fi”).
2. Buscar por nombre limpio (+ plataforma) → coincidencia por similitud de texto (Jaro‑Winkler) → si la confianza es baja, marcar “revisar”.
3. Descargar a almacenamiento interno, extraer color dominante con Palette, guardar en Room.
4. En la ficha: botón **“Cambiar carátula”** que muestra todas las opciones de SteamGridDB para elegir.
5. Permitir imagen personalizada desde la galería.

---

## 8. Diseño e interfaz

### 8.1 Dirección visual
- Tema **oscuro** por defecto, fondo casi negro con un **degradado/blur dinámico** tomado de la carátula enfocada (cambia suavemente al moverte).
- Tipografía con carácter para títulos (ej. *Space Grotesk*, *Rajdhani* u *Outfit*) + una sans legible para texto.
- Tarjetas con esquinas redondeadas, **escala + brillo + borde luminoso** al enfocar, sonido sutil y vibración háptica corta.
- Animaciones con springs (Compose `animate*AsState`, `SharedTransitionLayout` para pasar de la tarjeta a la ficha).
- Diseño **original**: se toma la idea de experiencia de consola, no logotipos, colores ni layouts copiados de Steam/Xbox.

### 8.2 Pantallas

1. **Inicio (Home)** – horizontal, estilo consola
   - Hero grande con el último juego jugado (imagen hero + logo + botón “Jugar” + tiempo jugado).
   - Filas (“shelves”) horizontales: *Continuar jugando*, *Favoritos*, *Agregados recientemente*, *Android*, *PS2*, *PSP*, *SNES*…, *Colecciones*.
   - Barra superior: hora, batería, estado térmico, Wi‑Fi, acceso a booster y ajustes.
2. **Biblioteca**
   - Cuadrícula de carátulas verticales, filtros (plataforma, favoritos, no jugados, ocultos), orden (nombre, último jugado, tiempo jugado, agregado), búsqueda.
   - Vista alternativa: lista compacta.
3. **Ficha del juego**
   - Imagen hero a pantalla completa con degradado, logo, botón grande **Jugar**, emulador que se usará, tiempo total, última sesión, descripción, capturas.
   - Opciones: favorito, cambiar carátula, cambiar emulador, perfil de booster, añadir a colección, ocultar.
4. **Plataformas / Emuladores**
   - Tarjetas por sistema con contador de juegos, emulador asignado, estado (instalado / falta).
   - Gestión de carpetas de ROMs y botón “Reescanear”.
5. **Game Booster**
   - Interruptores de cada ajuste, perfiles (Rendimiento / Equilibrado / Batería), estado de permisos, estado de Shizuku.
6. **Ajustes**
   - Apariencia, cuentas de APIs (SteamGridDB/ScreenScraper), solo Wi‑Fi para descargas, copia de seguridad de la biblioteca (export/import JSON), modo launcher.
7. **Onboarding** (primera vez)
   - Bienvenida → escaneo de juegos instalados → agregar carpetas de ROMs → conceder permisos del booster (cada uno explicado) → descarga de carátulas con progreso.

### 8.3 Controles y formatos
- **Soporte completo de mando** (Bluetooth/USB, controles tipo Backbone/Razer Kishi): A = abrir, B = atrás, Y = favorito, X = opciones, LB/RB = cambiar de sección, Start = menú. Implementar con `onKeyEvent` + `FocusRequester` y un anillo de foco visible.
- Táctil igual de cómodo.
- Horizontal como modo principal (“Big Picture”), vertical adaptado.
- Soporte de tablets, plegables y Android TV / handhelds Android (Retroid, AYN Odin, Anbernic) usando *window size classes*.
- **Modo launcher** opcional: declarar `CATEGORY_HOME` para poder usar la app como pantalla de inicio del teléfono (experiencia de consola completa). Ideal en handhelds.

---

## 9. Game Booster (“modo juego”)

### 9.1 Flujo
```
Usuario pulsa Jugar
  → Booster.apply(perfil)         // guarda el estado anterior de cada ajuste
  → Lanza el juego
  → ForegroundService "Sesión de juego" (notificación discreta)
       · cada ~3 s consulta UsageStatsManager: ¿el juego sigue en primer plano?
       · registra la sesión (para tiempo jugado)
  → Cuando el usuario sale del juego (o tras X min en otra app)
  → Booster.restore()             // vuelve todo como estaba
```

### 9.2 Ajustes que aplica (sin root)
| Ajuste | Permiso | Detalle |
|---|---|---|
| No molestar (prioridad o total) | Acceso a “No molestar” | Bloquea notificaciones y banners; opcional permitir llamadas |
| Brillo fijo / desactivar brillo automático | `WRITE_SETTINGS` | Evita cambios bruscos y throttling extra |
| Tiempo de pantalla al máximo | `WRITE_SETTINGS` | La pantalla no se apaga en cutscenes |
| Bloquear rotación | `WRITE_SETTINGS` | Horizontal fijo |
| Volumen multimedia preestablecido | ninguno | `AudioManager` |
| Aviso de batería/temperatura | ninguno | Alerta si el estado térmico llega a SEVERE |
| Overlay flotante | `SYSTEM_ALERT_WINDOW` | Batería, temperatura, hora, duración de sesión, acceso rápido a captura/DND |

### 9.3 Modo avanzado con Shizuku (opcional, sin root)
Si el usuario instala y activa Shizuku, se desbloquea:
- `cmd game mode performance <paquete>` (Android 12+, en juegos/dispositivos que lo soportan).
- Forzar tasa de refresco máxima mientras juega (`settings put system peak_refresh_rate / min_refresh_rate`) y restaurar después.
- Contador de **FPS real** en el overlay (lectura de `dumpsys SurfaceFlinger --latency`/`gfxinfo`).
- Desactivar animaciones del sistema durante el juego.

### 9.4 Lo que NO se hará (y se explica en la app)
- “Limpiar RAM” / matar procesos: Android los reinicia y empeora batería.
- Prometer “+X % FPS”: se comunica como “optimizar el entorno”, no como milagro.

---

## 10. Permisos (resumen)

| Permiso | Para qué | Cuándo se pide |
|---|---|---|
| `<queries>` launcher | Ver apps instaladas | Automático |
| SAF (árbol de carpetas) | Leer ROMs | Al agregar carpeta |
| `INTERNET` | Carátulas | Automático |
| `ACCESS_NOTIFICATION_POLICY` | No molestar | Al activar el booster |
| `WRITE_SETTINGS` | Brillo, timeout, rotación | Al activar el booster |
| `PACKAGE_USAGE_STATS` | Detectar fin de sesión, tiempo jugado | Onboarding (opcional) |
| `SYSTEM_ALERT_WINDOW` | Overlay | Al activar overlay |
| `FOREGROUND_SERVICE` (+ tipo `specialUse`) | Sesión de juego | Automático |
| `POST_NOTIFICATIONS` | Notificación de sesión/escaneo | Onboarding |
| Shizuku | Funciones avanzadas | Solo si el usuario lo activa |

Cada permiso se pide **en contexto** con una pantalla que explica por qué, y la app funciona aunque se nieguen (degradación elegante).

---

## 11. Hoja de ruta por fases

### Fase 0 – Preparación (1 semana)
- Crear proyecto Android Studio (Compose, Kotlin DSL, version catalog), estructura de módulos, Hilt, Room, CI básica (GitHub Actions: build + tests + lint).
- Diseño en Figma: tokens de color/tipografía, Home, Biblioteca, Ficha, Booster.
- Obtener API keys (SteamGridDB, Twitch/IGDB) y crear el proxy en Cloudflare Worker.

### Fase 1 – MVP de biblioteca nativa (2–3 semanas)
- Escáner de APKs + clasificación de juegos + marcado manual.
- Room + repositorio.
- Home con hero y filas, Biblioteca en cuadrícula, Ficha básica.
- Lanzar juegos nativos.
- Carátulas desde SteamGridDB + fallback con icono/Palette.
- ✅ **Entregable:** APK que muestra tus juegos Android con carátulas y los abre.

### Fase 2 – Emuladores y ROMs (3–4 semanas)
- Gestión de carpetas SAF, escáner de ROMs, tabla de sistemas.
- Identificación por CRC/cabecera + bases libretro; limpieza de nombres.
- Sistema de plantillas JSON de emuladores; detección de emuladores instalados.
- Pruebas reales con RetroArch, PPSSPP, DuckStation, NetherSX2, Dolphin, DraStic, Azahar, emulador de Switch.
- Carátulas de libretro-thumbnails / ScreenScraper.
- ✅ **Entregable:** biblioteca unificada nativos + ROMs, abriendo cada ROM en su emulador.

### Fase 3 – Game Booster (2 semanas)
- Perfiles, aplicar/restaurar, servicio de sesión, tiempo jugado.
- Overlay flotante.
- Integración opcional con Shizuku.
- ✅ **Entregable:** “Jugar” activa modo juego y lo revierte al salir.

### Fase 4 – Experiencia de consola y pulido (2–3 semanas)
- Navegación completa con mando, sonidos de UI, hápticos, transiciones compartidas.
- Modo launcher (`CATEGORY_HOME`), soporte tablet/handheld/TV.
- Colecciones, búsqueda, estadísticas (tiempo por juego/plataforma).
- Backup/restauración de la biblioteca.
- Optimización: Baseline Profiles, carga de imágenes con tamaños adecuados, inicio rápido (< 1 s a la Home con caché).

### Fase 5 – Calidad y publicación (1–2 semanas)
- Tests: unitarios (clasificador, parser de nombres, plantillas), Room, UI con Compose Testing; pruebas en 3–4 dispositivos reales (gama baja, media, alta, handheld).
- Privacidad: política de privacidad (no se recopilan datos personales; las búsquedas a APIs solo llevan nombres de juegos).
- Publicación: Google Play (revisar políticas de permisos: evitar `QUERY_ALL_PACKAGES` y `MANAGE_EXTERNAL_STORAGE`, justificar `specialUse`) y/o GitHub Releases / F-Droid.

**Total estimado:** ~11–15 semanas para una persona a tiempo parcial-medio.

---

## 12. Riesgos y mitigaciones

| Riesgo | Mitigación |
|---|---|
| Muchos juegos no declaran `CATEGORY_GAME` | Lista de paquetes conocidos + marcado manual + sugerencias (“¿Es esto un juego?”) |
| Los intents de emuladores cambian entre versiones | Plantillas en JSON actualizables remotamente + editor para el usuario |
| Emuladores que no aceptan URIs `content://` | Modo `path`; si no se puede resolver, mostrar instrucciones |
| Límites/claves de APIs de carátulas | Caché agresiva, proxy propio, permitir que el usuario use su API key |
| Coincidencias erróneas de carátulas | Identificación por hash + selector manual |
| Políticas de Google Play | SAF en lugar de acceso total, `<queries>` en lugar de `QUERY_ALL_PACKAGES`, sin descargas de ROMs |
| Diferencias entre fabricantes (Samsung, Xiaomi, etc. matan servicios) | Pantalla que guía a quitar optimización de batería para la app; restauración del booster también al reabrir la app |

---

## 13. Ideas para después (v2)
- Sincronización de la biblioteca en la nube y entre dispositivos.
- Logros / RetroAchievements (API pública) en la ficha de juegos retro.
- Videos de previsualización en la ficha (ScreenScraper).
- Widgets de pantalla de inicio (“Continuar jugando”).
- Temas intercambiables y fondos animados.
- Integración con streaming en la nube (abrir Xbox Cloud / GeForce NOW como “plataforma” más).
- Backup de partidas guardadas de emuladores.

---

## 14. Primeros pasos concretos
1. Crear el proyecto en Android Studio con plantilla *Empty Activity (Compose)*, `minSdk 26`.
2. Configurar módulos `:core:*`, Hilt y Room.
3. Implementar `InstalledGamesScanner` y una pantalla simple con la lista → probar en tu teléfono.
4. Conectar SteamGridDB y mostrar carátulas.
5. Diseñar la Home tipo consola y la navegación con mando.
6. Pasar a ROMs (Fase 2).
