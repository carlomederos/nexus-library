# Guía de publicación

## 1. Clave de firma (una sola vez)

La clave identifica a la app para siempre: guárdala con su contraseña en un lugar seguro y **nunca** la subas a git
(`*.jks`, `*.keystore` y `keystore.properties` ya están en `.gitignore`).

```powershell
keytool -genkeypair -v -keystore nexus-release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias nexus
```

Crea `keystore.properties` en la raíz del proyecto:

```properties
storeFile=nexus-release.jks
storePassword=…
keyAlias=nexus
keyPassword=…
```

En Google Play conviene activar **Play App Signing**: Google guarda la clave de la app y tú firmas solo la de subida.

## 2. Compilar

```powershell
.\gradlew.bat bundleRelease      # .aab para Google Play
.\gradlew.bat assembleRelease    # .apk para GitHub Releases / instalación directa
```

Antes de cada versión, sube `versionCode` (+1) y `versionName` en `app/build.gradle.kts`.

Para probar un release sin la clave final (solo en tu equipo):

```powershell
.\gradlew.bat assembleRelease -PnexusSignWithDebug=true
```

## 3. Lista de verificación

- [ ] `.\gradlew.bat testDebugUnitTest lintDebug` en verde.
- [ ] `.\gradlew.bat :core:database:connectedDebugAndroidTest :core:designsystem:connectedDebugAndroidTest` con un emulador o teléfono conectado y desbloqueado (Room, migraciones y UI).
- [ ] Probar el APK de release en un teléfono real: escaneo, ROMs, JUGAR con un emulador real, booster y salida.
- [ ] Probar en gama baja (Android 8–10), gama media y una marca agresiva con la batería (Xiaomi o Samsung).
- [ ] Revisar que `PRIVACY.md` siga siendo cierta y publicarla en una URL (GitHub Pages sirve).

## 4. Ficha de Google Play

**Nombre:** Nexus Library: biblioteca de juegos

**Descripción corta (80):** Todos tus juegos y ROMs en una biblioteca tipo consola, con modo juego.

**Descripción larga (borrador):**

> Nexus reúne en una sola biblioteca los juegos instalados en tu teléfono y tus ROMs de emulador, con carátulas,
> estadísticas y un modo juego honesto.
>
> • Detecta tus juegos de Android y tus ROMs (NES, SNES, GBA, N64, DS, 3DS, GameCube, Wii, PS1, PS2, PSP y más).
> • Abre cada ROM directamente en tu emulador favorito (RetroArch, PPSSPP, DuckStation, Dolphin…).
> • Descripción y año de cada juego desde Wikipedia, y carátulas con SteamGridDB (usa tu propia API key gratuita).
> • Interfaz de consola: control total con mando, ayudas de botones en pantalla y animaciones.
> • Modo juego: No molestar, pantalla encendida, brillo fijo y overlay de batería y temperatura. Todo se restaura al salir.
> • Tiempo jugado y actividad de la semana.
> • Manejable con mando y opción de usarla como pantalla de inicio.
>
> Nexus no incluye ni descarga juegos ni ROMs. Usa solo copias que tengas legalmente.

**Categoría:** Herramientas (o Personalización). **Clasificación de contenido:** sin contenido sensible.

## 5. Formulario de seguridad de los datos

- ¿Recopila o comparte datos? **No.** Los nombres de juegos que se envían a Wikipedia y a SteamGridDB no están
  ligados a la identidad del usuario. Revisa la definición vigente de Play al rellenarlo.
- Cifrado en tránsito: **sí** (HTTPS).
- Eliminación de datos: todo está en el teléfono; desinstalar o borrar los datos de la app lo elimina.

## 6. Declaraciones de permisos en Play Console

| Permiso | Justificación |
|---|---|
| `FOREGROUND_SERVICE_SPECIAL_USE` | Mantener la sesión de juego activa: detecta el fin de la partida, restaura los ajustes del sistema que el usuario activó y muestra el overlay. Solo corre mientras el usuario juega, con notificación visible y botón “Terminar sesión”. |
| `PACKAGE_USAGE_STATS` | Opcional. Saber cuándo el usuario sale del juego para restaurar ajustes y contar el tiempo jugado. No se envía. |
| `SYSTEM_ALERT_WINDOW` | Opcional. Burbuja de batería, temperatura y duración durante la partida. |
| `WRITE_SETTINGS` | Opcional. Brillo fijo, pantalla encendida y bloqueo de rotación durante la partida, restaurados al salir. |
| `ACCESS_NOTIFICATION_POLICY` | Opcional. Activar “No molestar” durante la partida. |
| `<queries>` LAUNCHER, HOME y paquetes de emuladores | Listar juegos y emuladores instalados sin `QUERY_ALL_PACKAGES`. |

No se usan `QUERY_ALL_PACKAGES`, `MANAGE_EXTERNAL_STORAGE` ni `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`. Las ROMs se
leen con el selector de carpetas del sistema (SAF).

## 7. Otras tiendas

- **GitHub Releases:** sube el APK de `assembleRelease` firmado con el nombre `NexusLibrary.apk`: el README enlaza
  `releases/latest/download/NexusLibrary.apk`, que siempre apunta a la última versión. El workflow `release.yml` lo
  hace al crear un tag `v*` si configuras los secretos del repositorio; sin ellos termina sin compilar nada.
  Las versiones publicadas hasta ahora están firmadas con la clave de depuración de este equipo
  (`%USERPROFILE%\.android\debug.keystore`, lo mismo que `-PnexusSignWithDebug=true`). Android solo instala una
  actualización encima si viene firmada con la misma clave: guarda ese archivo, y si algún día cambias a una clave
  propia, avisa en la versión que hay que desinstalar la anterior (exportando antes la copia de seguridad).
- **F-Droid:** el proyecto no usa servicios de Google ni librerías propietarias. Haría falta una receta de metadatos
  y builds reproducibles.
