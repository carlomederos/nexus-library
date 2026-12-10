# Nexus Library

Biblioteca de juegos estilo consola para Android: reúne juegos nativos y ROMs de emuladores,
descarga sus carátulas, los lanza directamente y aplica un “modo juego”.

El plan completo está en [PLAN.md](PLAN.md).

## Estructura

| Módulo | Contenido |
|---|---|
| `:app` | Activity, navegación, pantallas (Inicio, Biblioteca, Ficha, Agregar app, Ajustes), WorkManager |
| `:core:model` | Modelos de dominio puros (Kotlin/JVM) |
| `:core:designsystem` | Tema y componentes Compose (GameCard, Shelf, NexusBackground) |
| `:core:database` | Room: entidades, DAOs, módulo Hilt |
| `:core:data` | Repositorios, sincronización de la biblioteca, carátulas, preferencias |
| `:core:network` | Cliente de SteamGridDB (Ktor) |
| `:scanner:android` | Detección y clasificación de apps instaladas (juego / emulador / otra) |
| `:scanner:roms` | Escaneo de carpetas SAF e identificación de ROMs (sistema, título, multidisco) |
| `:booster` | Modo juego: No molestar, pantalla/brillo/rotación, overlay, aviso térmico y tiempo jugado; restaura todo al salir |
| `:launcher` | Abre juegos nativos y ROMs con plantillas de emuladores (`launcher/src/main/assets/emulators.json`) |

## Compilar

Requisitos: JDK 17+ (probado con 21) y Android SDK con la plataforma 37.1 (Gradle la descarga sola si falta).

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest
```

El APK queda en `app/build/outputs/apk/debug/`.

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
