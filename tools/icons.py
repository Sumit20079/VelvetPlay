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
# The ones with a drawing of their own. Each is a background and a list of shapes, back to front:
#   ("fill", path, colour or (top, foot, y1, y2))      ("line", path, colour or the same four, width)
def rect(x, y, w, h, r):
    r = min(r, w / 2, h / 2)
    return f"M{x + r:g},{y:g} h{w - 2 * r:g} a{r:g},{r:g} 0 0,1 {r:g},{r:g} v{h - 2 * r:g} a{r:g},{r:g} 0 0,1 {-r:g},{r:g} h{-(w - 2 * r):g} a{r:g},{r:g} 0 0,1 {-r:g},{-r:g} v{-(h - 2 * r):g} a{r:g},{r:g} 0 0,1 {r:g},{-r:g} Z"


def disc(x, y, r):
    return f"M{x - r:g},{y:g} a{r:g},{r:g} 0 1,0 {2 * r:g},0 a{r:g},{r:g} 0 1,0 {-2 * r:g},0 Z"


V = "M34,40 L54,74 L74,40"


def vee(colour, dot, tip=None):
    return [("line", "M34,40 L54,74", colour, 14), ("line", "M54,74 L74,40", tip or colour, 14), ("fill", disc(54, 37.5, 8), dot)]


def bars():
    # Seven bars that hang lower towards the middle: a level meter, and a V.
    out = []
    for i in range(7):
        x, deep = 31.5 + i * 7.5, 1 - abs(i - 3) / 3
        top = 36 + deep * 17
        out.append(("line", f"M{x:g},{top:g} V{top + 11 + deep * 10:g}", ("#B8FFDC", "#1FBF7A", 34, 78), 5))
    return out + [("fill", disc(54, 38, 6.4), "#FFD166")]


def pixels():
    rows = ["X.......X", "XX.....XX", ".XX...XX.", ".XX...XX.", "..XX.XX..", "..XX.XX..", "...XXX...", "....X...."]
    u, x0, y0 = 5, 31.5, 36
    out = [("fill", "".join(rect(x0 + c * u, y0 + r * u + 1.6, u, u, 0) + " " for r, row in enumerate(rows) for c, on in enumerate(row) if on == "X"), "#0B3B22"),
           ("fill", "".join(rect(x0 + c * u, y0 + r * u, u, u, 0) + " " for r, row in enumerate(rows) for c, on in enumerate(row) if on == "X"), "#9BF26B")]
    return out + [("fill", rect(49, 31, 10, 10, 0), "#FFE45C")]


DRAWN = {
    # Somebody with both arms up, in headphones.
    "phones": (("#FF8A5B", "#D93D5E"), [("line", "M37,42 A17,17 0 0,1 71,42", "#2A0E22", 5), ("line", "M38,55 L54,79 L70,55", "#FFF4E2", 12), ("fill", disc(54, 43, 10.5), "#FFF4E2"),
                                        ("fill", rect(32, 38, 10, 17, 5), "#2A0E22"), ("fill", rect(66, 38, 10, 17, 5), "#2A0E22")]),
    "cassette": (("#F4E3C1", "#E2C48E"), [("fill", rect(26, 35, 56, 38, 6), "#1F2A44"), ("fill", rect(30, 39, 48, 21, 3), "#FFF6E3"), ("fill", rect(30, 45, 48, 4, 0), "#E4572E"), ("fill", rect(30, 49, 48, 4, 0), "#F3A712"),
                                          ("fill", rect(38, 47, 32, 13, 6.5), "#1F2A44"), ("fill", disc(45, 53.5, 4.4), "#FFF6E3"), ("fill", disc(63, 53.5, 4.4), "#FFF6E3"), ("fill", disc(45, 53.5, 1.7), "#1F2A44"),
                                          ("fill", disc(63, 53.5, 1.7), "#1F2A44"), ("fill", "M38,73 L41,65 H67 L70,73 Z", "#33436B")]),
    "bars": (("#0F2B22", "#04100C"), bars()),
    "pixel": (("#1D7A46", "#0F5230"), pixels()),
    # Two hills with the moon between them.
    "valley": (("#3B2A78", "#E8799A"), [("fill", disc(54, 42, 25), "#22FFE9C7"), ("fill", disc(54, 42, 14), "#FFE9C7"), ("fill", "M0,30 L22,30 L54,80 L86,30 L108,30 V108 H0 Z", "#2B1F5C"),
                                        ("fill", "M0,52 L20,46 L54,86 L88,46 L108,52 V108 H0 Z", "#1A1240")]),
    "waves": (("#FFD9A8", "#FF9E7A"), [("fill", disc(54, 47, 17), "#FFF8EA"), ("fill", "M0,56 C10,50 18,50 27,56 S45,62 54,56 S72,50 81,56 S99,62 108,56 V108 H0 Z", "#3FA7B5"),
                                       ("fill", "M0,66 C10,72 18,72 27,66 S45,60 54,66 S72,72 81,66 S99,60 108,66 V108 H0 Z", "#1F7A94"), ("fill", "M0,77 C10,71 18,71 27,77 S45,83 54,77 S72,71 81,77 S99,83 108,77 V108 H0 Z", "#10506C")]),
    # Three stripes that turn the corner together.
    "stripes": (("#F7EBD3", "#F7EBD3"), [("line", "M31,37 L54,77 L77,37", "#1E5B5E", 7.4), ("line", "M40.400,37 L54,60.500 L67.600,37", "#F0A830", 7.4), ("line", "M49.600,37 L54,44.500 L58.400,37", "#E2512F", 7.4)]),
    "candy": (("#FFB7D5", "#B9A5FF"), vee("#FFFFFF", "#FF5C9A", ("#FFFFFF", "#FFE3F0", 40, 74))),
    "gold": (("#1B1508", "#050402"), [("line", "M34,40 L54,74", ("#FFE9A8", "#A8741A", 40, 74), 14), ("line", "M54,74 L74,40", ("#FFF6D2", "#C98F26", 40, 74), 14), ("fill", disc(54, 37.5, 8), ("#FFF9E2", "#E0A93A", 30, 46))]),
    # A glass tube, lit.
    "tube": (("#10131F", "#07080E"), [("line", V, "#26FF4D6D", 22), ("line", V, "#40FF4D6D", 14), ("line", V, "#FF5C7A", 7), ("line", V, "#FFE3E8", 2.6), ("line", disc(54, 37, 7), "#4036E0FF", 9), ("line", disc(54, 37, 7), "#5FE6FF", 3.6), ("line", disc(54, 37, 7), "#E9FCFF", 1.3)]),
    "heart": (("#FF4F64", "#B3123F"), [("fill", "M54,80 C36,67 27,57 27,46 C27,37 34,31 41,31 C47,31 51.500,34 54,39 C56.500,34 61,31 67,31 C74,31 81,37 81,46 C81,57 72,67 54,80 Z", "#FFF3EC"),
                                       ("line", "M45,48 L54,64 L63,48", "#D81E4A", 7), ("fill", disc(54, 46.6, 4), "#D81E4A")]),
    "aurora": (("#071A33", "#04101F"), [("line", "M12,52 C30,20 44,66 62,38 S92,30 100,20", "#5936F0B0", 20), ("line", "M8,66 C30,36 46,80 66,50 S94,44 102,34", "#4D7C6BFF", 18), ("line", "M8,44 C28,14 44,56 62,28 S92,20 100,10", "#335CE1FF", 12)]
               + vee("#EAFBFF", "#B8FFDD")),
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


def paint(attr, colour):
    """A plain colour as an attribute, or a gradient as what goes inside the path."""
    if isinstance(colour, str):
        return f' android:{attr}="{colour}"', ""
    top, foot, y1, y2 = colour
    return "", gradient(attr, y1, y2, top, foot)


def shapes_xml(shapes):
    s = ""
    for shape in shapes:
        kind, path, colour = shape[:3]
        plain, inside = paint("fillColor" if kind == "fill" else "strokeColor", colour)
        line = "" if kind == "fill" else f' android:strokeWidth="{shape[3]}" android:strokeLineCap="round" android:strokeLineJoin="round"'
        s += f'    <path android:pathData="{path}"{plain}{line}' + (f">\n{inside}    </path>\n" if inside else " />\n")
    return s


def drawn_svg(name):
    (top, foot), shapes = DRAWN[name]
    defs, body = "", ""

    def col(c, i):
        nonlocal defs
        if isinstance(c, str):
            return (f"#{c[3:]}", int(c[1:3], 16) / 255) if len(c) == 9 else (c, 1)
        defs += f'<linearGradient id="g{i}" gradientUnits="userSpaceOnUse" x1="0" y1="{c[2]}" x2="0" y2="{c[3]}"><stop stop-color="{c[0]}"/><stop offset="1" stop-color="{c[1]}"/></linearGradient>'
        return f"url(#g{i})", 1

    for i, shape in enumerate(shapes):
        c, a = col(shape[2], i)
        body += f'<path d="{shape[1]}" ' + (f'fill="{c}" fill-opacity="{a}"/>' if shape[0] == "fill" else f'fill="none" stroke="{c}" stroke-opacity="{a}" stroke-width="{shape[3]}" stroke-linecap="round" stroke-linejoin="round"/>')
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="288" height="288"><defs>{defs}<linearGradient id="b" gradientUnits="userSpaceOnUse" x1="0" y1="18" x2="0" y2="90">'
            f'<stop stop-color="{top}"/><stop offset="1" stop-color="{foot}"/></linearGradient><clipPath id="c"><rect x="18" y="18" width="72" height="72" rx="20"/></clipPath></defs>'
            f'<g clip-path="url(#c)"><rect width="108" height="108" fill="url(#b)"/>{body}</g></svg>')


for name, ((top, foot), shapes) in DRAWN.items():
    write(RES / f"drawable/ic_{name}_background.xml", vector('    <path android:pathData="M0,0h108v108h-108z">\n' + gradient("fillColor", 18, 90, top, foot) + "    </path>\n"))
    write(RES / f"drawable/ic_{name}_foreground.xml", vector(shapes_xml(shapes)))
    write(RES / f"mipmap-anydpi/ic_{name}.xml", '<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
          f'    <background android:drawable="@drawable/ic_{name}_background" />\n    <foreground android:drawable="@drawable/ic_{name}_foreground" />\n'
          '    <monochrome android:drawable="@drawable/ic_mark" />\n</adaptive-icon>\n')

# The status bar's: the mark alone, filling its box.
write(RES / "drawable/ic_notification_logo.xml", vector(mark("", ("", ""), "", 1.62, flat="#FFFFFFFF")).replace('"108dp"', '"24dp"'))
write(RES / "drawable/ic_mark_small.xml", vector(mark("", ("", ""), "", 1.62, flat="#FFFFFFFF")).replace('"108dp"', '"24dp"'))
write(RES / "drawable/ic_mark.xml", vector(mark("", ("", ""), "", 1, flat="#FFFFFFFF")))

if len(sys.argv) > 1:
    import cairosvg
    out = pathlib.Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    for name in ICONS:
        cairosvg.svg2png(svg(name).encode(), write_to=str(out / f"{name}.png"), output_width=512, output_height=512)
    for name in DRAWN:
        cairosvg.svg2png(drawn_svg(name).encode(), write_to=str(out / f"{name}.png"), output_width=512, output_height=512)
