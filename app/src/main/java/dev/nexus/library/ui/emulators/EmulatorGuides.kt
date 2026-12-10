package dev.nexus.library.ui.emulators

/**
 * Guías paso a paso para dejar cada emulador listo. Lo que se configura dentro del emulador (idioma,
 * controles en pantalla, orientación, táctil) Android no deja cambiarlo desde otra app: hay que explicarlo.
 * Los menús de RetroArch se nombran en español y, entre paréntesis, en inglés (sale en inglés hasta cambiarlo).
 */
data class GuideStep(val title: String, val detail: String)

data class EmulatorGuide(val title: String, val intro: String, val steps: List<GuideStep>)

object EmulatorGuides {

    private val retroArch = EmulatorGuide(
        title = "Configurar RetroArch",
        intro = "Se hace una sola vez. RetroArch guarda estos ajustes y Nexus solo le dice qué juego abrir.",
        steps = listOf(
            GuideStep(
                "1. Instálalo desde su web, no desde Play Store",
                "La versión de Play Store no puede leer tus ROMs cuando la abre otra app (pantalla negra). " +
                    "Si ya la tienes, desinstálala. Luego entra a retroarch.com → Download → Android y baja la versión " +
                    "AArch64 (64 bits). Ábrela una vez y acepta “Permitir acceso a todos los archivos”.",
            ),
            GuideStep(
                "2. Ponlo en español",
                "Ajustes → Usuario → Idioma → Español  (Settings → User → Language → Spanish).",
            ),
            GuideStep(
                "3. Descarga los núcleos",
                "Menú principal → Actualizador en línea → Descargador de núcleos (Main Menu → Online Updater → " +
                    "Core Downloader). Baja el del sistema que vas a jugar; en Nexus elige ese mismo núcleo con " +
                    "“Cambiar emulador” (ej. “RetroArch · mGBA”).",
            ),
            GuideStep(
                "4. Quita los botones de la pantalla si usas mando",
                "Ajustes → Superposición en pantalla → Superposición en pantalla → “Ocultar superposición al conectar " +
                    "un mando” = Sí  (Settings → On-Screen Display → On-Screen Overlay → Hide Overlay When Controller " +
                    "Is Connected). Si nunca los quieres: “Mostrar superposición” = No. También puedes bajar su opacidad.",
            ),
            GuideStep(
                "5. Orientación de la pantalla",
                "Ajustes → Vídeo → Salida → Orientación de pantalla (Settings → Video → Output → Screen Orientation). " +
                    "Para DS o juegos verticales elige “Normal”/vertical; para el resto, horizontal.",
            ),
            GuideStep(
                "6. Abrir el menú y salir del juego con el mando",
                "Ajustes → Entrada → Combinación para abrir el menú (Settings → Input → Menu Toggle Controller Combo): " +
                    "elige por ejemplo L3 + R3 o Start + Select. Desde ese menú: “Cerrar contenido” para volver a Nexus.",
            ),
            GuideStep(
                "7. Guarda la configuración",
                "Menú principal → Configuración → Guardar configuración actual (Configuration File → Save Current " +
                    "Configuration). Así no se pierde nada al cerrar.",
            ),
        ),
    )

    private val ds = EmulatorGuide(
        title = "Nintendo DS: pantalla táctil",
        intro = "Los juegos de DS usan la pantalla de abajo como táctil. Así se maneja según el emulador:",
        steps = listOf(
            GuideStep(
                "Recomendado: melonDS o DraStic (apps propias)",
                "Tocas directamente la pantalla de abajo con el dedo, aunque juegues con mando. Ponen las dos pantallas " +
                    "una sobre otra en vertical o lado a lado en horizontal. melonDS es gratis; DraStic es de pago y muy fluido.",
            ),
            GuideStep(
                "Si usas RetroArch (núcleo melonDS / DeSmuME)",
                "Primero oculta los botones en pantalla (guía de RetroArch, paso 4): mientras se vean, tapan el táctil. " +
                    "Luego, en el juego: menú → Opciones del núcleo → Pantalla/Entrada → “Modo táctil” = Táctil " +
                    "(Core Options → Touch Mode = Touch). Con mando, “Joystick” usa la palanca derecha como puntero.",
            ),
            GuideStep(
                "Que abra siempre en horizontal",
                "En Nexus: pestaña Booster → activa “Juegos siempre en horizontal” (pide el permiso de modificar " +
                    "ajustes del sistema). Mientras juegas la pantalla queda acostada y al volver se restaura.",
            ),
            GuideStep(
                "Diseño de pantallas",
                "Opciones del núcleo → Diseño de pantalla (Screen Layout): “Top/Bottom” en vertical o “Left/Right” en " +
                    "horizontal para ver las dos completas.",
            ),
        ),
    )

    private val switchLike = EmulatorGuide(
        title = "Primeros pasos",
        intro = "Este emulador necesita archivos del sistema que Nexus no puede incluir.",
        steps = listOf(
            GuideStep("Firmware y claves", "Ábrelo una vez y sigue su asistente para cargar las claves/firmware de tu propia consola."),
            GuideStep("Carpeta de juegos", "Si te lo pide, elige la misma carpeta de ROMs que agregaste en Nexus."),
        ),
    )

    private val generic = EmulatorGuide(
        title = "Primeros pasos",
        intro = "La mayoría de emuladores funcionan sin configurar nada. Si algo no va:",
        steps = listOf(
            GuideStep("Ábrelo una vez solo", "Acepta los permisos que pida (sobre todo el acceso a archivos)."),
            GuideStep("Controles", "En sus ajustes busca “Ocultar controles táctiles con mando” y el idioma."),
            GuideStep("Si se queda en negro", "Prueba abrir la ROM desde el propio emulador; si ahí tampoco abre, la ROM o el emulador son el problema."),
        ),
    )

    /** Guías que aplican a un emulador concreto y, si es de DS, la del táctil. */
    fun forEmulator(templateId: String, platformId: String): List<EmulatorGuide> = buildList {
        add(
            when (templateId) {
                "retroarch" -> retroArch
                "eden", "citron", "azahar" -> switchLike
                else -> generic
            },
        )
        if (platformId == "nds") add(ds)
    }
}
