# Política de privacidad de Nexus Library

_Última actualización: 10 de diciembre de 2026 (descripciones de Wikipedia)_

Nexus Library (“Nexus”) es una biblioteca de juegos que funciona en tu teléfono. No tiene cuentas, anuncios ni
analíticas, y no envía tus datos a ningún servidor propio.

## Qué datos usa y dónde quedan

| Dato | Para qué | Dónde se guarda |
|---|---|---|
| Lista de apps instaladas que se pueden abrir | Detectar juegos y emuladores | Solo en el teléfono |
| Carpetas de ROMs que eliges | Listar tus juegos de emulador | Solo en el teléfono (con el permiso que das en el selector del sistema) |
| Favoritos, ocultos, partidas y tiempo jugado | Biblioteca y estadísticas | Solo en el teléfono |
| Uso de apps (opcional) | Saber cuándo sales de un juego para restaurar ajustes y contar el tiempo | Se consulta en el momento; no se guarda ni se envía |
| API key de SteamGridDB (opcional) | Buscar carátulas | Solo en el teléfono; excluida de las copias de seguridad de Android |

## Conexiones a internet

Nexus solo se conecta a internet para:

- **Wikipedia** (`es.wikipedia.org` y `en.wikipedia.org`): se envía el **nombre del juego** para buscar su
  descripción y año de lanzamiento. No hace falta cuenta ni clave. Los textos son de Wikipedia (licencia CC BY-SA) y
  cada ficha enlaza el artículo de origen. Wikimedia tiene su propia política de privacidad.
- **SteamGridDB** (`steamgriddb.com`), si guardas tu API key: se envía el **nombre del juego** y tu API key para
  buscar carátulas, y luego se descargan las imágenes. SteamGridDB tiene su propia política de privacidad.
- **Libretro Thumbnails en GitHub** (`api.github.com` y `raw.githubusercontent.com`): se descarga la lista pública
  de carátulas de cada consola y luego las imágenes de tus ROMs. No se envía nada tuyo.
- **Spotify** (`open.spotify.com` y su CDN de imágenes), solo si Spotify anuncia la canción (“Mostrar lo que
  escuchas”): se envía el **id de la canción que suena** para obtener su portada. Spotify tiene su propia política
  de privacidad.
- **Google Play**, solo si pulsas “Instalar” en un emulador: Nexus abre la tienda y no envía datos.

No se envían identificadores del teléfono, tu lista de apps, tus ROMs ni tus estadísticas.

## Permisos especiales

Los controles de música no piden permisos: envían las mismas teclas multimedia que unos audífonos.


Todos son opcionales y se conceden a mano desde la pantalla Booster:

- **No molestar**: silenciar notificaciones mientras juegas.
- **Modificar ajustes del sistema**: pantalla encendida, brillo fijo y pantalla en horizontal durante la partida.
  Al terminar se restauran tus valores.
- **Acceso a uso de apps**: detectar el fin de la partida.
- **Mostrar sobre otras apps**: la burbuja de rendimiento.
- **Notificaciones**: la notificación de sesión y el aviso de temperatura.

## Copias de seguridad

La función “Exportar” crea un archivo en el lugar que elijas. Nexus no lo sube a ningún sitio. Ese archivo
no incluye la API key.

## Niños

Nexus no está dirigida a menores de 13 años y no recopila datos de nadie.

## Cambios y contacto

Si esta política cambia, se actualizará este documento y su fecha. Para dudas, abre un issue en el
repositorio del proyecto.
