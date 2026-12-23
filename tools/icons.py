"""
Draws the app's launcher icons: writes each as an adaptive icon (vectors, so one
file for every screen) and, given a folder, a PNG of each to look at.

    python3 tools/icons.py [preview folder]

The mark is a V with a dot in its notch: the first letter of the name, and
somebody with both arms up.
"""
import pathlib
import sys

RES = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/res"

# name: background (one colour, or top and bottom), left arm, right arm (foot, tip), dot, extra shapes behind the mark
ICONS = {
    "midnight": (("#123F37", "#061512"), "#CFC2A2", ("#D9CCAC", "#FBF3DF"), "#F2B84B", []),
    "sunset": (("#F0603A", "#7A1B2E"), "#FFD9A0", ("#FFDFAE", "#FFF6E4"), "#FFF1C9", [("circle", 54, 37, 27, "#33FFE2A8")]),
    "rain": (("#1D6F93", "#0A2338"), "#9CCBE0", ("#A8D3E6", "#EAF7FD"), "#FFDF8E", [("circle", 54, 36.5, 17, "#2EFFE9B0")]),
    "neon": (("#2A1147", "#0B0616"), "#7A3BFF", ("#D13BC4", "#FF6FB5"), "#5FF0FF", []),
    "honey": (("#E0A021", "#A8620B"), "#FFF1D1", ("#FFF3D8", "#FFFFFF"), "#4A2506", []),
    "paper": (("#F6EEDC", "#E6DAC0"), "#0F4339", ("#0B2F28", "#1C6656"), "#D8562F", []),
    "ink": (("#0A0A0B", "#0A0A0B"), "#B9B9BD", ("#C6C6CA", "#FFFFFF"), "#FFFFFF", []),
    "record": (("#5A1230", "#22060F"), "#FFE1B8", ("#FFE4BF", "#FFF7EA"), "#FF9A5C",
               [("circle", 54, 54, 36, "#FF0C0B0D"), ("ring", 54, 54, 32, "#26FFFFFF"), ("ring", 54, 54, 28.5, "#1AFFFFFF"),
                ("ring", 54, 54, 25, "#26FFFFFF"), ("circle", 54, 54, 21.5, "#FFB3264E")]),
}
# Smaller on the record, where it is the label.
SCALE = {"record": .58}

LEFT, RIGHT, WIDTH = "M34,40 L54,74", "M54,74 L74,40", 14


def circle(x, y, r):
    return f"M{x - r},{y} a{r},{r} 0 1,0 {2 * r},0 a{r},{r} 0 1,0 {-2 * r},0 Z"


def vector(body):
    return ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Drawn by tools/icons.py -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"\n'
            '    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n' + body + "</vector>\n")


def gradient(attr, y1, y2, a, b, x1=0, x2=0):
    return (f'        <aapt:attr name="android:{attr}">\n            <gradient android:type="linear" android:startX="{x1}" android:startY="{y1}" '
            f'android:endX="{x2}" android:endY="{y2}" android:startColor="{a}" android:endColor="{b}" />\n        </aapt:attr>\n')


def mark(left, right, dot, scale, flat=None):
    s = f'    <group android:pivotX="54" android:pivotY="54" android:scaleX="{scale}" android:scaleY="{scale}">\n'
    line = 'android:strokeWidth="%s" android:strokeLineCap="round" android:strokeLineJoin="round"' % WIDTH
    s += f'    <path android:pathData="{LEFT}" android:strokeColor="{flat or left}" {line} />\n'
    if flat:
        s += f'    <path android:pathData="{RIGHT}" android:strokeColor="{flat}" {line} />\n'
    else:
        s += f'    <path android:pathData="{RIGHT}" {line}>\n' + gradient("strokeColor", 74, 40, *right, 54, 74) + "    </path>\n"
    return s + f'    <path android:pathData="{circle(54, 37.5, 8)}" android:fillColor="{flat or dot}" />\n    </group>\n'


def extras(shapes):
    s = ""
    for kind, x, y, r, c in shapes:
        paint = f'android:fillColor="{c}"' if kind == "circle" else f'android:strokeColor="{c}" android:strokeWidth="0.8"'
        s += f'    <path android:pathData="{circle(x, y, r)}" {paint} />\n'
    return s


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)


def svg(name):
    (top, foot), left, right, dot, shapes = ICONS[name]
    k = SCALE.get(name, 1)

    def col(c):
        return (f"#{c[3:]}", int(c[1:3], 16) / 255) if len(c) == 9 else (c, 1)

    s = ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="288" height="288"><defs>'
         f'<linearGradient id="b" gradientUnits="userSpaceOnUse" x1="0" y1="0" x2="0" y2="108"><stop stop-color="{top}"/><stop offset="1" stop-color="{foot}"/></linearGradient>'
         f'<linearGradient id="r" gradientUnits="userSpaceOnUse" x1="54" y1="74" x2="74" y2="40"><stop stop-color="{right[0]}"/><stop offset="1" stop-color="{right[1]}"/></linearGradient>'
         '<clipPath id="c"><rect x="18" y="18" width="72" height="72" rx="20"/></clipPath></defs><g clip-path="url(#c)"><rect width="108" height="108" fill="url(#b)"/>')
    for kind, x, y, r, c in shapes:
        rgb, a = col(c)
        s += f'<circle cx="{x}" cy="{y}" r="{r}" ' + (f'fill="{rgb}" fill-opacity="{a}"/>' if kind == "circle" else f'fill="none" stroke="{rgb}" stroke-opacity="{a}" stroke-width=".8"/>')
    s += (f'<g transform="translate(54 54) scale({k}) translate(-54 -54)" stroke-width="{WIDTH}" stroke-linecap="round" fill="none">'
          f'<path d="{LEFT}" stroke="{left}"/><path d="{RIGHT}" stroke="url(#r)"/><circle cx="54" cy="37.5" r="8" fill="{dot}" stroke="none"/></g></g></svg>')
    return s


for name, ((top, foot), left, right, dot, shapes) in ICONS.items():
    k = SCALE.get(name, 1)
    first = name == "midnight"
    back = "ic_launcher_background" if first else f"ic_{name}_background"
    front = "ic_launcher_foreground" if first else f"ic_{name}_foreground"
    write(RES / f"drawable/{back}.xml", vector('    <path android:pathData="M0,0h108v108h-108z">\n' + gradient("fillColor", 0, 108, top, foot) + "    </path>\n"))
    write(RES / f"drawable/{front}.xml", vector(extras(shapes) + mark(left, right, dot, k)))
    icon = ('<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
            f'    <background android:drawable="@drawable/{back}" />\n    <foreground android:drawable="@drawable/{front}" />\n'
            '    <monochrome android:drawable="@drawable/ic_mark" />\n</adaptive-icon>\n')
    for n in (["ic_launcher", "ic_launcher_round"] if first else [f"ic_{name}"]):
        write(RES / f"mipmap-anydpi/{n}.xml", icon)
# The status bar's: the mark alone, filling its box.
write(RES / "drawable/ic_notification_logo.xml", vector(mark("", ("", ""), "", 1.62, flat="#FFFFFFFF")).replace('"108dp"', '"24dp"'))
write(RES / "drawable/ic_mark.xml", vector(mark("", ("", ""), "", 1, flat="#FFFFFFFF")))

if len(sys.argv) > 1:
    import cairosvg
    out = pathlib.Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    for name in ICONS:
        cairosvg.svg2png(svg(name).encode(), write_to=str(out / f"{name}.png"), output_width=512, output_height=512)
