# Guía técnica

Notas para compilar, revisar o modificar Nexus Library. Para instalar y usar la app, mira el [README](../README.md).
El plan original del proyecto está en [PLAN.md](../PLAN.md).

## Estructura

| Módulo | Contenido |
|---|---|
| `:app` | Activity, navegación, pantallas (Inicio, Biblioteca, Ficha, Actividad, Agregar app, Ajustes), widgets con Glance y WorkManager |
| `:core:model` | Modelos de dominio puros (Kotlin/JVM) |
| `:core:designsystem` | Tema y componentes Compose (GameCard, Shelf, NexusBackground, NexusSwitch) |
| `:core:database` | Room: entidades, DAOs, módulo Hilt |
| `:core:data` | Repositorios, sincronización de la biblioteca, carátulas, preferencias y copias de seguridad |
| `:core:network` | Clientes de SteamGridDB, libretro-thumbnails y Wikipedia (Ktor) |
| `:scanner:android` | Detección y clasificación de apps instaladas (juego / emulador / otra) |
| `:scanner:roms` | Escaneo de carpetas SAF e identificación de ROMs (sistema, título, multidisco) |
| `:booster` | Modo juego: No molestar, pantalla/brillo/rotación, burbuja, aviso térmico, mosaico de ajustes rápidos y tiempo jugado; restaura todo al salir |
| `:launcher` | Abre juegos nativos y ROMs con plantillas de emuladores (`launcher/src/main/assets/emulators.json`) |

## Compilar

Requisitos: JDK 17+ (probado con 21) y Android SDK con la plataforma 37.1 (Gradle la descarga sola si falta).

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest
```

El APK queda en `app/build/outputs/apk/debug/`. La variante debug usa el id `dev.nexus.library.debug`, así que se
instala junto a la versión normal. Incluye una galería de widgets para revisarlos sin colocarlos a mano
(`WidgetGalleryActivity`, solo en debug).

## Emuladores

Las plantillas de `emulators.json` dicen cómo abrir una ROM en cada emulador (actividad, extras, URI o ruta).
Están basadas en la documentación de cada emulador y de otros frontends; **hay que verificarlas en un
dispositivo real** porque los emuladores cambian entre versiones. Si la actividad de una plantilla ya no existe,
la app reintenta en modo genérico (“abrir archivo con…”). Para agregar un emulador: añade su plantilla al JSON y
su paquete a `<queries>` en `launcher/src/main/AndroidManifest.xml` (un test lo comprueba).

## Game Booster

Al pulsar JUGAR, Nexus guarda el estado del sistema, aplica el modo juego y lanza un servicio en primer plano.
La sesión termina al volver a Nexus, con “Terminar sesión” en la notificación o (con “Acceso a uso de apps”)
tras 30 s fuera del juego; entonces se restaura cada ajuste a su valor previo y se suma el tiempo jugado.
El estado guardado vive en DataStore, así que también se restaura si Android cerró la app. No hay “limpieza
de RAM” ni promesas de FPS.

El mosaico **Modo juego** de los ajustes rápidos activa lo mismo sin un juego concreto y sigue activo entre
partidas hasta apagarlo.

## Modo consola

- **Mando:** D-pad o stick para moverse, A abrir, B atrás, L1/R1 cambiar de pestaña, Y buscar, Start ir al inicio.
- **Modo launcher:** un `activity-alias` con `CATEGORY_HOME` (apagado por defecto) que se activa desde Ajustes.
  Con él activo aparece la pestaña Apps (cajón con todas las aplicaciones) y el botón Inicio vuelve a la portada.
- **Actividad:** tiempo total, últimos 7 días, juegos más jugados y tiempo por sistema.
- **Copia de seguridad:** JSON con favoritos, ocultos, tiempo jugado, partidas y emuladores elegidos.
  Al restaurar nunca se reduce el tiempo jugado ni se duplican partidas. No incluye la API key ni las carpetas de ROMs.

## Interfaz y mando

- Pantalla completa en horizontal, con fondo animado, carátulas que brillan al enfocarse y transiciones entre pantallas.
- Inicio funciona como en una consola: la portada muestra el juego enfocado, con su descripción.
- Con mando aparecen los botones de cada acción: **A** abrir/aceptar, **B** atrás, **X** favorito, **Y** buscar,
  **L1/R1** pestañas, **L2/R2** tamaño de carátulas y **START** inicio. Al tocar la pantalla se ocultan.
- Inicio abre con un carrusel de destacados que avanza solo; debajo, Continuar jugando, Favoritos, lo agregado
  hace poco y un acceso por sistema.
- Las ayudas de botones se adaptan al mando: ✕ ○ □ △ y OPTIONS con uno de PlayStation, LB/RB/LT/RT y ≡ con
  uno de Xbox, y letras A/B/X/Y con cualquier otro.
- Las carátulas pueden ser chicas, medianas o grandes (selector en Biblioteca o L2/R2 con mando).
- Descripciones y año de lanzamiento desde Wikipedia (español y, si no hay, inglés), con enlace a la fuente.

## Calidad y publicación

- Tests unitarios: `.\gradlew.bat testDebugUnitTest`.
- Tests en emulador o teléfono (Room, migraciones y UI): `.\gradlew.bat :core:database:connectedDebugAndroidTest :core:designsystem:connectedDebugAndroidTest`.
- Release con R8: `.\gradlew.bat assembleRelease` (firma y publicación en [PUBLICACION.md](PUBLICACION.md)).
- GitHub Actions compila, ejecuta los tests y pasa lint en cada push a `main` (`.github/workflows/android.yml`).
- Privacidad: [PRIVACY.md](../PRIVACY.md).
- Ilustraciones del README: `docs/images/`; el logo en SVG y PNG está en `branding/`.
