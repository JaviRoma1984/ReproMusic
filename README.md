# ReproMusic

Reproductor de música para Android (Kotlin + Jetpack Compose + Media3/ExoPlayer) que se maneja **por carpetas**.
Funciona con la pantalla apagada, desde la notificación, desde un widget del escritorio, con los botones de los
auriculares y del coche, y es compatible con **Android Auto**.

- Local: `C:\Users\j-f-r\Documents\DEV\Repositorios\ReproMusic`
- GitHub: https://github.com/JaviRoma1984/ReproMusic

## Cómo se usa

### Carpetas
La pestaña **Carpetas** muestra tu música tal como está en el móvil: *Almacenamiento interno* y *Tarjeta SD* y, dentro,
sus carpetas. Se entra tocando una carpeta y se sube con la flecha o con «Atrás». La ruta de arriba (Inicio › Tarjeta SD ›
Musica › …) también se puede tocar. La biblioteca se lee de lo que Android ya tiene indexado (MediaStore), sin permiso de
«todos los archivos»; si copias música nueva, se actualiza sola (o con el botón de recargar).

### Qué suena cuando eliges algo
| Tocas… | Suena… |
| --- | --- |
| una **canción** | **solo esa canción** (una vez, sin aleatorio ni repetición) |
| **Reproducir carpeta** (o el ▶ de una carpeta) | **todas las canciones de esa carpeta** |

En «Reproducir carpeta» hay dos casillas que se pueden elegir o no (se recuerdan):
- **Aleatorio**: las canciones de la carpeta suenan en orden aleatorio.
- **Infinito**: al acabar la carpeta vuelve a empezar, sin parar.

Menú ⋮ → «Incluir subcarpetas al reproducir carpeta»: si se marca, «Reproducir carpeta» también mete las subcarpetas.

### Favoritas ♡
Cada canción tiene un **corazón hueco**. Al pulsarlo pasa a favorita (corazón relleno) y sube a la **cabeza de la lista de su
carpeta**, ordenadas **alfabéticamente por título** entre ellas; el resto sigue debajo en el orden de la carpeta. Al volver a
pulsarlo vuelve a su sitio. «Reproducir carpeta» respeta ese orden (las favoritas suenan primero). El corazón también está en la
pantalla «Reproduciendo» y **en el widget, a la derecha de los mandos** (marca o desmarca la canción que suena; relleno si ya es
favorita). Si la carpeta ya está sonando, el nuevo orden se usa la próxima vez que se reproduzca la carpeta.

### Volver atrás
En «Ecualizador» y «Colores» hay una flecha arriba a la izquierda (y el botón Atrás del móvil hace lo mismo) que vuelve a «Carpetas».

### Minimizar
Arriba a la derecha (en «Carpetas» y en «Reproduciendo») hay un botón **Minimizar**: la app desaparece y te quedas en el
escritorio con el widget; la música sigue sonando. Útil al abrir la app pulsando la carátula del widget.

### Pantalla «Reproduciendo» y mini reproductor
Barra de abajo con carátula, título, grupo y anterior · play/pausa · siguiente (sin botón de stop). Al tocarla se abre la pantalla
completa: carátula grande, barra de progreso, aleatorio, repetir (todo / una), favorita.

### Widget del escritorio (5 de ancho × 1 de alto)
Izquierda: carátula cuadrada (si la canción no tiene, el mismo dibujo que el icono de la app: un tocadiscos con fila de botones
arriba, columna a la derecha, disco de vinilo y brazo con la aguja cruzado por encima, sobre el color de la combinación
elegida; los botones destacados y la etiqueta son turquesa). En el centro, de arriba abajo: **título**, **grupo** y los mandos
**anterior · play ⇄ pausa · siguiente** (play/pausa, el más grande); el título y el grupo quedan **centrados sobre esos tres
mandos**. A la derecha, el **corazón ♡ de favorita**, grande y centrado en altura (marca o desmarca la canción que suena;
relleno si ya es favorita). No hay botón de stop. Pulsar la carátula (o los textos) abre la ventana de carpetas, en la carpeta
de la canción que suena. Se añade desde el menú ⋮ → «Añadir widget al escritorio» o desde Widgets del escritorio.

### Ecualizador
Pestaña **Ecualizador**: un toque en un estilo de música (Rock, Pop, Jazz, Clásica, Electrónica, Hip-Hop, Metal, Acústica,
Voz/podcast, Graves, Agudos) aplica su ajuste; las 5 bandas se pueden retocar a mano («Personalizado»). Usa el ecualizador
de Android enganchado a la sesión de audio del reproductor.

### Colores y transparencia
Pestaña **Colores**: las 8 combinaciones de colores de la app **IntCom** (Claro, Oscuro, Rosa, Blanco y manzana, Blanco y
naranja, Blanco y morado, Rojo y negro, Lima y negro; valores tomados de su hoja de estilos, salvo el rojo de «Rojo y negro»,
que en IntCom tira a rosa y aquí es un rojo vivo sobre negro 100 %). Se aplican a la app y al widget.
Dos barras con bolita (0 % = opaco): **transparencia de la app** y **transparencia del widget**.

## Android Auto y coche

La app es un servicio multimedia estándar (`MediaLibraryService` de Media3) con un árbol de navegación por carpetas, y declara
`com.google.android.gms.car.application` → `media`. Dentro de cada carpeta, el primer elemento es «Reproducir toda la
carpeta» (usa Aleatorio/Infinito). Una canción suelta suena sola, igual que en el móvil. También sirve para el **Bluetooth
del coche** (título, carátula y botones).

Como la app se instala por cable (no desde Google Play), Android Auto la oculta por defecto. Para verla, **en el móvil**:
Ajustes → Android Auto → toca 10 veces «Versión» → menú ⋮ → «Ajustes para desarrolladores» → activa **«Orígenes desconocidos»**.
(Es un ajuste del móvil: lo cambia el usuario.) Para probarlo sin coche existe el *Desktop Head Unit* de Google (SDK Manager →
Android Auto Desktop Head Unit) y «Iniciar servidor de unidad principal» en esos mismos ajustes (hay que reiniciarlo en cada sesión).
Probado así el 01-12-2026: ReproMusic sale entre las apps de música, las carpetas se navegan (pestañas «Almacenamiento interno» y «Tarjeta SD»),
una canción suelta suena sola (cola de 1), «Reproducir toda la carpeta» pone toda la carpeta en la cola (con Aleatorio/Infinito) y las canciones
muestran su carátula real.

## Compilar e instalar

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-23"
.\gradlew assembleDebug testDebugUnitTest
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Copia de pruebas con otro nombre y datos propios: `.\gradlew assembleDebug -PidSuffix=.pruebas` (se instala aparte; desinstalarla al acabar).

## Código

```
app/src/main/java/com/repromusic/app/
  MainActivity.kt        pantalla, permisos, pestañas, abrir carpetas desde el widget
  library/Library.kt     MediaStore → carpetas; orden natural; orden de reproducción con favoritas
  playback/              PlaybackService (ExoPlayer + sesión), PlayerConnection (mando de la app), Items
  widget/Widget.kt       widget 5×1 (RemoteViews) y su actualización
  art/Art.kt             carátulas (incrustada o cover.jpg/folder.jpg) y ArtProvider para notificación/coche
  eq/EqualizerController.kt   estilos y bandas
  ui/                    Compose: carpetas, reproductor, ecualizador, colores (IntCom)
  data/Stores.kt         favoritas, opciones de carpeta, última cola
```

## Norma de trabajo (fases)

✅ = lo ha comprobado el usuario · 🟡 = hecho, sin su visto bueno · ⬜ = pendiente

**01-12-2026: todas las fases (F1–F11) confirmadas por el usuario.**

| Fase | Qué es | Estado |
| --- | --- | --- |
| F1 | Proyecto base (Kotlin + Compose + Media3), compila; 4 pruebas unitarias (orden natural y favoritas) | ✅ |
| F2 | Permiso de música y navegador de carpetas (tarjeta SD incluida), ruta navegable | ✅ |
| F3 | Una canción suena sola; carpeta entera con Aleatorio e Infinito opcionales | ✅ |
| F4 | Corazón hueco → favorita (en la lista y en «Reproduciendo»); sube a la cabeza de la carpeta (alfabético) | ✅ |
| F4b | Corazón en el widget, a la derecha de los mandos (marca/desmarca la canción que suena) | ✅ |
| F4c | El corazón del widget también funciona con la app cerrada (no solo con la app abierta) | ✅ |
| F5 | Mini reproductor, pantalla «Reproduciendo», notificación, retomar la última cola | ✅ |
| F6 | Widget 5×1: aspecto (carátula con esquinas como las del widget, CD en los colores de la combinación, título, grupo y mandos en el color elegido) | ✅ |
| F6b | Widget: los botones controlan la música y la carátula abre la app en la carpeta que suena | ✅ |
| F6c | Botón Minimizar (la app se va y queda el escritorio con el widget) | ✅ |
| F7 | Ecualizador por estilos de música | ✅ |
| F8 | Colores de IntCom (las otras 7 combinaciones) + transparencia de la app y del widget | ✅ |
| F8b | «Rojo y negro»: negro 100 % (#000000) y un rojo vivo, no rosa | ✅ |
| F9 | Icono de la app y CD del widget (sin carátula): disco de vinilo con el brazo y la aguja cruzados por encima | ✅ |
| F10 | Android Auto y Bluetooth del coche: probado con el simulador de Google (aparece, carpetas, canción suelta, carpeta entera, carátulas) | ✅ |
| F10b | Botones del Bluetooth del coche y de los auriculares: el «play» va a la última app que sonó (el 01-12-2026 abrió Rocket Player); falta comprobar que ahora va a ReproMusic | 🟡 |
| F11 | Probado en el móvil (visto bueno global del usuario) | ✅ |
