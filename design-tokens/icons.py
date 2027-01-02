#!/usr/bin/env python3
"""Writes the website's icons as Android's vector drawables.

    python3 design-tokens/icons.py ../Para

Each is the website's own drawing, path for path. Add a line to ICONS for a new one: the drawable's
name, the file in Para it is drawn in, and the symbol or component there, or None for the whole file. Uses Python's own library
only.
"""

import re
import sys
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "androidApp/src/main/res/drawable"
UI = "src/shared/ui"
EXPLORE = "src/app/public-map/explore-cards-icons.tsx"
LOCATOR = "src/features/locator/locator-sign.tsx"
ICONS = {
    "ic_close": (f"{UI}/route-icons.svg", "close"),
    "ic_filter": (f"{UI}/route-icons.svg", "filter"),
    "ic_information": (f"{UI}/route-icons.svg", "information"),
    "ic_arrow_right": (f"{UI}/route-icons.svg", "arrow-right"),
    "ic_circle_arrow_right": (f"{UI}/route-icons.svg", "circle-arrow-right"),
    "ic_ikot": (f"{UI}/route-icons.svg", "ikot"),
    "ic_arrow_left": (f"{UI}/arrow-left-icon.tsx", "ArrowLeftIcon"),
    "ic_chevron_down": (f"{UI}/route-icons.svg", "chevron-down"),
    "ic_chevron_right": ("src/features/routes/map/map-data-source-sheet.tsx", "ChevronRightIcon"),
    "ic_end": (f"{UI}/route-icons.svg", "end"),
    "ic_overview": (f"{UI}/route-icons.svg", "overview"),
    "ic_reload": (f"{UI}/route-icons.svg", "reload"),
    "ic_search": ("src/features/routes/search/magnifier-icon.tsx", "MagnifierIcon"),
    "ic_terminal": (f"{UI}/route-icons.svg", "terminal"),
    "ic_hintuan": (f"{UI}/route-icons.svg", "hintuan"),
    "ic_start": (f"{UI}/route-icons.svg", "start"),
    "ic_switch_vertical": (f"{UI}/route-icons.svg", "switch-vertical"),
    "ic_bus": (f"{UI}/vehicle-icons.svg", "bus"),
    "ic_e_jeep": (f"{UI}/vehicle-icons.svg", "e-jeep"),
    "ic_ferry": (f"{UI}/vehicle-icons.svg", "ferry"),
    "ic_jeepney": (f"{UI}/vehicle-icons.svg", "jeepney"),
    "ic_train": (f"{UI}/vehicle-icons.svg", "train"),
    "ic_uv_express": (f"{UI}/vehicle-icons.svg", "uv-express"),
    "ic_two": ("src/features/routes/cards/mode-filter-icon.tsx", "PointToPointIcon"),
    "ic_alert": ("src/design-system/primitives/field-icons.tsx", "AlertCircleIcon"),
    "ic_route": (EXPLORE, "RouteIcon"),
    "ic_location": (EXPLORE, "LocationIcon"),
    "ic_navigation": (LOCATOR, "NavigationIcon"),
    "ic_navigation_outline": (LOCATOR, "NavigationOutlineIcon"),
    "ic_settings": ("src/features/contribute/account/settings-icon.svg", None),
    "ic_navigation_off": (LOCATOR, "NavigationOffIcon"),
}

# The map's loader, whose parts move on their own (map-loader.css), each with its own colours.
LOADER = "src/features/routes/map/jeepney.svg"


def with_arrow(source, para):
    """Para's navigation arrow is a constant of its own, which two of the locator's drawings share."""
    if "{NAVIGATION_PATH}" not in source:
        return source
    arrow = re.search(r"'(M[^']+)'", (para / f"{UI}/navigation-path.ts").read_text())[1]
    return source.replace("{NAVIGATION_PATH}", f'"{arrow}"')


def drawing(source, name):
    """The markup of one icon: a whole file, a sprite's symbol, or what a component returns."""
    if name is None:
        return source
    if match := re.search(rf'<symbol id="{re.escape(name)}".*?</symbol>', source, re.S):
        return match[0]
    component = re.search(rf"function {name}\(.*?\n}}\n", source, re.S)
    if not component:
        sys.exit(f"No drawing named {name}")
    return re.search(r"<svg.*?</svg>", component[0], re.S)[0]


def attribute(tag, name):
    """An attribute by its SVG name, or as React writes it: stroke-width, strokeWidth."""
    camel = re.sub(r"-(\w)", lambda part: part[1].upper(), name)
    match = re.search(rf'\b(?:{name}|{camel})=["{{]"?([^"}}]+)', tag, re.S)
    return match[1] if match else None


def path(tag, svg):
    data = re.sub(r"\s+", " ", attribute(tag, "d"))
    if attribute(svg, "stroke") == "currentColor":
        look = (
            f'android:strokeColor="#FF000000" android:strokeWidth="{attribute(svg, "stroke-width")}"'
            f' android:strokeLineCap="{attribute(svg, "stroke-linecap") or "butt"}"'
            f' android:strokeLineJoin="{attribute(svg, "stroke-linejoin")}"'
        )
    else:
        look = 'android:fillColor="#FF000000"'
        if attribute(tag, "fill-rule") == "evenodd":
            look += ' android:fillType="evenOdd"'
    return f'<path {look} android:pathData="{data}" />'


def group(tag):
    if not attribute(tag, "transform"):
        return "<group>"
    moved = re.fullmatch(r"translate\(([-\d.]+)[ ,]+([-\d.]+)\)", attribute(tag, "transform") or "")
    if not moved:
        sys.exit(f"Only a moved group is read, not {tag}")
    return f'<group android:translateX="{moved[1]}" android:translateY="{moved[2]}">'


def vector(markup):
    svg = re.match(r"<(?:svg|symbol)\b[^>]*>", markup, re.S)[0]
    left, top, width, height = attribute(svg, "viewBox").split()
    is_moved = float(left) or float(top)
    move = f'<group android:translateX="{-float(left):g}" android:translateY="{-float(top):g}">'
    lines = [move] if is_moved else []
    for tag in re.findall(r"<[^!][^>]*>", markup[len(svg) :], re.S):
        if tag.startswith("<path"):
            lines.append(path(tag, svg))
        elif tag.startswith("<g"):
            lines.append(group(tag))
        elif tag == "</g>":
            lines.append("</group>")
        elif tag not in ("</path>", "</svg>", "</symbol>"):
            sys.exit(f"Only paths and moved groups are read, not {tag[:80]}")
    return (
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{width}dp"\n    android:height="{height}dp"\n'
        f'    android:viewportWidth="{width}"\n    android:viewportHeight="{height}">\n    '
        + "\n    ".join([*lines, "</group>"] if is_moved else lines)
        + "\n</vector>\n"
    )


def coloured(source, paths):
    """Some of a drawing's paths in the colours they have there, on the whole drawing's canvas."""
    svg = re.search(r"<svg\b[^>]*>", source, re.S)[0]
    _, _, width, height = attribute(svg, "viewBox").split()
    lines = [
        f'<path android:fillColor="{attribute(tag, "fill")}" android:pathData="{attribute(tag, "d")}" />'
        for tag in re.findall(r"<path[^>]*>", paths, re.S)
    ]
    return (
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{width}dp"\n    android:height="{height}dp"\n'
        f'    android:viewportWidth="{width}"\n    android:viewportHeight="{height}">\n    '
        + "\n    ".join(lines)
        + "\n</vector>\n"
    )


def loader_parts(source):
    """The jeepney's road, its dashes, the body's three cuts and the two wheels, back to front."""
    source = re.sub(r"<!--.*?-->", "", source, flags=re.S)
    road, dashes = re.findall(r"<path[^>]*>", source, re.S)[:2]
    groups = re.findall(r'<g class="map-loader-(?:cut|wheel)">(.*?)</g>', source, re.S)
    if "map-loader-dashes" not in dashes or len(groups) != 5:
        sys.exit("The loader's jeepney has other parts than these")
    names = ("road", "dashes", "body_1", "body_2", "body_3", "wheel_back", "wheel_front")
    return {
        f"loader_{name}": coloured(source, paths)
        for name, paths in zip(names, (road, dashes, *groups))
    }


def write(name, xml):
    (RES / f"{name}.xml").write_text('<?xml version="1.0" encoding="utf-8"?>\n' + xml)


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    para = Path(sys.argv[1])
    RES.mkdir(parents=True, exist_ok=True)
    for name, (path, symbol) in ICONS.items():
        header = f"<!-- {symbol or 'All of it'}, from Para's {path}, by design-tokens/icons.py. -->\n"
        source = with_arrow((para / path).read_text(), para)
        xml = header + vector(drawing(source, symbol))
        write(name, xml)
    for name, xml in loader_parts((para / LOADER).read_text()).items():
        write(name, f"<!-- From Para's {LOADER}, by design-tokens/icons.py. -->\n" + xml)


if __name__ == "__main__":
    main()
