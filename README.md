# Icon Launcher

Launcher (pantalla de inicio) para Android hecho en Kotlin + Jetpack Compose, centrado en cambiar el aspecto de los iconos.

## Qué hace

- **Pantalla de inicio** con reloj, apps favoritas y dock (hasta 5 apps), sobre tu fondo de pantalla.
- **Cajón de apps** (desliza hacia arriba) con buscador que ignora tildes. Pulsa "Ir" en el teclado para abrir el primer resultado.
- **Formas de icono**: original, círculo, squircle, cuadrado redondeado, cuadrado, lágrima, arco y hexágono. Los iconos adaptativos se recortan desde sus capas, así que cualquier forma queda limpia.
- **Tamaño** de icono (36 a 80 dp), número de **columnas** (3 a 6) y mostrar u ocultar **nombres**.
- **Packs de iconos de terceros** (formato Nova / ADW / Apex / Go, que es el que usan casi todos los de Google Play). Si una app no está en el pack, se "viste" con el iconback/iconmask del pack para que combine.
- **Icono por app**: mantén pulsado un icono, "Personalizar icono", y elige uno de cualquier pack instalado (con sugerencias y buscador) o una imagen de tu galería. También puedes **renombrar** la app.
- Ocultar apps, añadir o quitar de inicio y dock, información de la app y desinstalar desde el mismo menú.

## Cómo usarlo

- Desliza hacia arriba o toca la flecha: cajón de apps.
- Mantén pulsado el fondo: ajustes de iconos (también con el engranaje del cajón).
- Mantén pulsado un icono: menú de la app.
- En Ajustes, "Elegir launcher predeterminado" para dejarlo como pantalla de inicio.

## Compilar

Necesitas Android Studio (Ladybug o más nuevo) o JDK 17 con el SDK de Android 35.

```bash
./gradlew assembleDebug
# APK en app/build/outputs/apk/debug/app-debug.apk
```

Si subes el proyecto a GitHub, el workflow `.github/workflows/build.yml` compila el APK automáticamente y lo deja como artefacto descargable en la pestaña Actions.

Requisitos: Android 8.0 (API 26) o superior.

## Estructura

```
app/src/main/java/com/kronos/iconlauncher/
├── MainActivity.kt          Actividad HOME y navegación
├── LauncherViewModel.kt     Estado, caché y renderizado de iconos
├── data/
│   ├── AppRepository.kt     Apps instaladas (LauncherApps) y cambios de paquetes
│   └── Settings.kt          Ajustes y personalizaciones por app
├── icons/
│   ├── IconShape.kt         Formas / máscaras
│   ├── IconRenderer.kt      Recorte de iconos adaptativos y antiguos
│   └── IconPackManager.kt   Lectura de packs (appfilter.xml, drawable.xml)
└── ui/                      Inicio, cajón, ajustes y selector de iconos
```
