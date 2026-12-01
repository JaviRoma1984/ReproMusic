"""Genera los iconos de la app a partir del dibujo del CD del widget (ic_cover_placeholder.xml).

El icono de la app y el CD del widget son el MISMO dibujo: el tocadiscos visto desde arriba con la fila de botones de
arriba, la columna de la derecha, el disco de vinilo y el brazo con la aguja cruzado encima.
Uso (desde la raiz del proyecto):  python tools/gen_icono.py
"""
import re
from pathlib import Path

DRAWABLE = Path("app/src/main/res/drawable")
# Quita del CD vectorial el boton elipse sobrante (primer boton de la columna: queda el rectangulo ambar).
txt = (DRAWABLE / "ic_cover_placeholder.xml").read_text(encoding="utf-8")
m = re.search(r'    <path\s+android:fillColor="#FFF5A623"\s+android:pathData="M85\.4,35\.4m-4\.3,-3[^"]*"\s*/>\n', txt)
if m:
    (DRAWABLE / "ic_cover_placeholder.xml").write_text(txt.replace(m.group(0), ""), encoding="utf-8")

src = (DRAWABLE / "ic_cover_placeholder.xml").read_text(encoding="utf-8")

# Elementos del dibujo: todos los <path> menos el primero (la tarjeta con degradado).
paths = re.findall(r"    <path\s.*?/>\n|    <path\s.*?</path>\n", src, re.S)
elementos = "".join(paths[1:])

# 96 -> zona segura del icono adaptable (108 dp, 66 dp visibles seguros): escala 0,62 y centrado.
ESC = 0.62
DESP = (108 - 96 * ESC) / 2

fg = f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Icono de la app = el mismo dibujo que el CD del widget (tocadiscos con botones, disco y brazo con la aguja).
     Generado por tools/gen_icono.py a partir de ic_cover_placeholder.xml. El fondo es el degradado de
     ic_launcher_background.xml. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <group
        android:scaleX="{ESC}"
        android:scaleY="{ESC}"
        android:translateX="{DESP:.2f}"
        android:translateY="{DESP:.2f}">
{elementos}    </group>
</vector>
"""
(DRAWABLE / "ic_launcher_foreground.xml").write_text(fg, encoding="utf-8")

mono = f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Icono tematico (una sola tinta) del mismo dibujo: botones, disco con etiqueta, brazo y aguja. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <group
        android:scaleX="{ESC}"
        android:scaleY="{ESC}"
        android:translateX="{DESP:.2f}"
        android:translateY="{DESP:.2f}">
        <!-- fila de botones de arriba -->
        <path
            android:fillColor="#FFFFFFFF"
            android:pathData="M12.5,11.5m-3.4,0a3.4,3.4 0 1 1 6.8,0a3.4,3.4 0 1 1 -6.8,0M22.1,11.5m-3.4,0a3.4,3.4 0 1 1 6.8,0a3.4,3.4 0 1 1 -6.8,0M31.7,11.5m-3.4,0a3.4,3.4 0 1 1 6.8,0a3.4,3.4 0 1 1 -6.8,0M41.3,11.5m-2.6,0a2.6,2.6 0 1 1 5.2,0a2.6,2.6 0 1 1 -5.2,0" />
        <!-- columna de botones de la derecha -->
        <path
            android:fillColor="#FFFFFFFF"
            android:pathData="M82.6,33.4h5.6a1.6,1.6 0 0 1 1.6,1.6v2.8a1.6,1.6 0 0 1 -1.6,1.6h-5.6a1.6,1.6 0 0 1 -1.6,-1.6v-2.8a1.6,1.6 0 0 1 1.6,-1.6zM82.6,46.9h5.6a1.6,1.6 0 0 1 1.6,1.6v2.8a1.6,1.6 0 0 1 -1.6,1.6h-5.6a1.6,1.6 0 0 1 -1.6,-1.6v-2.8a1.6,1.6 0 0 1 1.6,-1.6zM82.6,58.4h5.6a1.6,1.6 0 0 1 1.6,1.6v2.8a1.6,1.6 0 0 1 -1.6,1.6h-5.6a1.6,1.6 0 0 1 -1.6,-1.6v-2.8a1.6,1.6 0 0 1 1.6,-1.6zM85.4,76.8m-4.3,0a4.3,4.3 0 1 1 8.6,0a4.3,4.3 0 1 1 -8.6,0" />
        <!-- disco: aro, surco y etiqueta con agujero -->
        <path
            android:strokeColor="#FFFFFFFF"
            android:strokeWidth="3"
            android:pathData="M41.3,57.6m-27.5,0a27.5,27.5 0 1 1 55,0a27.5,27.5 0 1 1 -55,0" />
        <path
            android:strokeColor="#FFFFFFFF"
            android:strokeWidth="1.4"
            android:pathData="M41.3,57.6m-19,0a19,19 0 1 1 38,0a19,19 0 1 1 -38,0" />
        <path
            android:fillColor="#FFFFFFFF"
            android:fillType="evenOdd"
            android:pathData="M41.3,57.6m-8.2,0a8.2,8.2 0 1 1 16.4,0a8.2,8.2 0 1 1 -16.4,0M41.3,57.6m-1.9,0a1.9,1.9 0 1 1 3.8,0a1.9,1.9 0 1 1 -3.8,0" />
        <!-- brazo y aguja -->
        <path
            android:strokeColor="#FFFFFFFF"
            android:strokeWidth="3.2"
            android:strokeLineCap="round"
            android:pathData="M71,21.1L52.8,55.7" />
        <path
            android:strokeColor="#FFFFFFFF"
            android:strokeWidth="5"
            android:strokeLineCap="round"
            android:pathData="M52.8,55.7L48.5,64.8" />
        <path
            android:fillColor="#FFFFFFFF"
            android:pathData="M71,21.1m-5.3,0a5.3,5.3 0 1 1 10.6,0a5.3,5.3 0 1 1 -10.6,0" />
    </group>
</vector>
"""
(DRAWABLE / "ic_launcher_monochrome.xml").write_text(mono, encoding="utf-8")

print("iconos generados; elementos:", len(paths) - 1)
