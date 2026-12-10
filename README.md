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
| `:launcher` | Abre los juegos |

## Compilar

Requisitos: JDK 17+ (probado con 21) y Android SDK con la plataforma 37.1 (Gradle la descarga sola si falta).

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest
```

El APK queda en `app/build/outputs/apk/debug/`.
