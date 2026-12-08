#!/usr/bin/env python3
"""
Erzeugt die Schnee-Animationen fuers Widget als AnimatedVectorDrawables.

Warum Vektoren: Ein ViewFlipper mit Bitmaps schafft im Widget nur etwa 7 Bilder pro Sekunde.
Ein AnimatedVectorDrawable in einem ProgressBar laeuft dagegen im Startbildschirm selbst,
auf dessen RenderThread, mit voller Bildwiederholrate und ohne Updates aus der App.

Pro Widget-Groesse entstehen zwei Ebenen:
  snow_<v>_base  ferne und mittlere Flocken (immer sichtbar)
  snow_<v>_near  grosse, nahe Flocken (nur bei starkem Schnee)
und ein Layout widget_snow_<v>, das beide als ProgressBar uebereinanderlegt.

Jede Flocke steht zweimal im Pfad: bei y und bei y - H. Die Ebene faellt in einem Durchlauf
um genau H, danach liegt die Kopie dort, wo das Original begann: Die Schleife schliesst nahtlos.

Neu erzeugen:  python3 tools/snow/gen_snow.py
"""
import random
from pathlib import Path

RES = Path(__file__).resolve().parents[2] / "app/src/main/res"

# Viewport in dp, passend zu den Standardgroessen der Widgets
VARIANTS = {
    "s": (158, 158),
    "m": (338, 158),
    "l": (338, 354),
    "xl": (338, 560),
}

# name, Flocken pro dp², Radius (dp), Deckkraft, Fallgeschwindigkeit (dp/s), Pendelweite (dp)
LAYERS = {
    "far": (0.0010, (0.55, 0.85), 0.50, 16, 1.4),
    "mid": (0.0006, (0.90, 1.30), 0.72, 26, 2.4),
    "near": (0.00045, (1.45, 2.10), 0.92, 40, 3.6),
}

# Zwei Pendelgruppen je Ebene mit verschiedenen Takten, damit nicht alle Flocken gleich schwingen
SWAY_MS = (2600, 3700)


def f(v: float) -> str:
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return s if s not in ("-0", "") else "0"


def circle(x: float, y: float, r: float) -> str:
    return f"M{f(x - r)},{f(y)}a{f(r)},{f(r)} 0 1,0 {f(2 * r)},0a{f(r)},{f(r)} 0 1,0 {f(-2 * r)},0"


def layer_xml(name: str, w: int, h: int, rnd: random.Random) -> tuple[str, list[str]]:
    density, (rmin, rmax), alpha, speed, sway = LAYERS[name]
    count = max(8, round(w * h * density))
    paths = ["", ""]
    for i in range(count):
        r = rnd.uniform(rmin, rmax)
        x = rnd.uniform(-sway, w + sway)
        y = rnd.uniform(0, h)
        paths[i % 2] += circle(x, y, r) + circle(x, y - h, r)
    fall_ms = round(h / speed * 1000)
    groups = []
    targets = [
        f"""    <target android:name="{name}_fall">
        <aapt:attr name="android:animation">
            <objectAnimator
                android:propertyName="translateY"
                android:valueFrom="0"
                android:valueTo="{h}"
                android:valueType="floatType"
                android:duration="{fall_ms}"
                android:repeatCount="infinite"
                android:repeatMode="restart"
                android:interpolator="@android:anim/linear_interpolator" />
        </aapt:attr>
    </target>"""
    ]
    for k, path in enumerate(paths):
        groups.append(
            f"""            <group android:name="{name}_sway{k}">
                <path
                    android:fillColor="#FFFFFF"
                    android:fillAlpha="{f(alpha)}"
                    android:pathData="{path}" />
            </group>"""
        )
        direction = (-sway, sway) if k == 0 else (sway, -sway)
        targets.append(
            f"""    <target android:name="{name}_sway{k}">
        <aapt:attr name="android:animation">
            <objectAnimator
                android:propertyName="translateX"
                android:valueFrom="{f(direction[0])}"
                android:valueTo="{f(direction[1])}"
                android:valueType="floatType"
                android:duration="{SWAY_MS[k]}"
                android:repeatCount="infinite"
                android:repeatMode="reverse"
                android:interpolator="@android:anim/accelerate_decelerate_interpolator" />
        </aapt:attr>
    </target>"""
        )
    group = f"""        <group android:name="{name}_fall">
{chr(10).join(groups)}
        </group>"""
    return group, targets


def avd(names: list[str], w: int, h: int, seed: int) -> str:
    rnd = random.Random(seed)
    groups, targets = [], []
    for name in names:
        g, t = layer_xml(name, w, h, rnd)
        groups.append(g)
        targets += t
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Erzeugt von tools/snow/gen_snow.py, nicht von Hand bearbeiten -->
<animated-vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt">
    <aapt:attr name="android:drawable">
        <vector
            android:width="{w}dp"
            android:height="{h}dp"
            android:viewportWidth="{w}"
            android:viewportHeight="{h}">
{chr(10).join(groups)}
        </vector>
    </aapt:attr>
{chr(10).join(targets)}
</animated-vector>
"""


def bar(view_id: str, drawable: str) -> str:
    # indeterminateOnly=false: Der ProgressBar dehnt das Bild auf die volle Flaeche,
    # statt es mit festem Seitenverhaeltnis mittig einzupassen.
    return f"""    <ProgressBar
        android:id="@+id/{view_id}"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:maxWidth="10000dp"
        android:maxHeight="10000dp"
        android:indeterminate="true"
        android:indeterminateOnly="false"
        android:indeterminateDrawable="@drawable/{drawable}"
        android:importantForAccessibility="no" />"""


def layout(v: str) -> str:
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Erzeugt von tools/snow/gen_snow.py, nicht von Hand bearbeiten -->
<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:importantForAccessibility="noHideDescendants">
{bar("snow_base", f"snow_{v}_base")}
{bar("snow_near", f"snow_{v}_near")}
</FrameLayout>
"""


def main() -> None:
    for i, (v, (w, h)) in enumerate(VARIANTS.items()):
        (RES / "drawable" / f"snow_{v}_base.xml").write_text(avd(["far", "mid"], w, h, 100 + i))
        (RES / "drawable" / f"snow_{v}_near.xml").write_text(avd(["near"], w, h, 200 + i))
        (RES / "layout" / f"widget_snow_{v}.xml").write_text(layout(v))
        print(f"snow {v}: {w}x{h}")


if __name__ == "__main__":
    main()
