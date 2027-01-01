#!/usr/bin/env python3
"""Copies the website's design tokens into this repository.

Reads a checkout of ParaOrg/Para, whose stylesheets are the one source, and writes:

- design-tokens/tokens.json, every token with its value worked out, for any platform to read
- the app's Kotlin copy of them
- the font files the app draws with, and their licence

Run it with the path of the checkout:

    python3 design-tokens/generate.py ../Para

With --check it writes nothing, and fails when what is here is out of date.
Uses Python's own library only.
"""

import json
import math
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parent
FOUNDATION = "src/design-system/foundation"
KOTLIN = REPO / "androidApp/src/main/kotlin/ph/para/app/design"
FONTS = {
    "livvic-regular": "livvic_regular",
    "livvic-medium": "livvic_medium",
    "livvic-semi-bold": "livvic_semi_bold",
    "livvic-bold": "livvic_bold",
    "livvic-black": "livvic_black",
}
# Tailwind's own colours and type scale, which Para's tokens build on. Its package pins the version.
TAILWIND = "node_modules/tailwindcss/theme.css"
REM_PX = 16
# Among the semantic tokens, all colours but for these. Nothing the app draws uses a gradient yet.
NOT_COLOURS = ("--gradient-",)
# Para's own curves. Tailwind's three are not in its design.
EASES = ("enter", "exit", "move", "pill")


def without_comments(css):
    return re.sub(r"/\*.*?\*/", "", css, flags=re.S)


def blocks(css, opening):
    """The insides of every block whose selector is `opening`."""
    found = []
    for match in re.finditer(opening + r"\s*\{", css):
        depth, at = 1, match.end()
        while depth:
            depth += {"{": 1, "}": -1}.get(css[at], 0)
            at += 1
        found.append(css[match.end() : at - 1])
    return found


def declarations(block):
    flat = re.sub(r"@keyframes[^{]*\{(?:[^{}]*\{[^{}]*\})*[^{}]*\}", "", block)
    pairs = re.findall(r"(--[\w-]+)\s*:\s*([^;]+);", flat)
    return {name: re.sub(r"\s+", " ", value).strip() for name, value in pairs}


def linear_to_byte(value):
    value = min(max(value, 0.0), 1.0)
    curved = 12.92 * value if value <= 0.0031308 else 1.055 * value ** (1 / 2.4) - 0.055
    return round(curved * 255)


def oklch(text):
    """CSS Color 4's own sums, from oklch() to sRGB, clipped as a browser's screen clips."""
    light, chroma, hue = text.split()
    light = float(light.rstrip("%")) / 100
    hue = 0.0 if hue == "none" else math.radians(float(hue))
    a, b = float(chroma) * math.cos(hue), float(chroma) * math.sin(hue)
    l = (light + 0.3963377774 * a + 0.2158037573 * b) ** 3
    m = (light - 0.1055613458 * a - 0.0638541728 * b) ** 3
    s = (light - 0.0894841775 * a - 1.2914855480 * b) ** 3
    return tuple(
        map(
            linear_to_byte,
            (
                4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
                -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
                -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s,
            ),
        )
    )


def colour(value, known):
    """A colour as #RRGGBBAA, or None when the value is not a colour."""
    value = value.strip()
    if match := re.fullmatch(r"var\((--[\w-]+)\)", value):
        return colour(known[match[1]], known) if match[1] in known else None
    if match := re.fullmatch(r"#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})", value):
        digits = match[1] if len(match[1]) == 6 else "".join(c * 2 for c in match[1])
        return f"#{digits.upper()}FF"
    if match := re.fullmatch(r"oklch\(([^)]+)\)", value):
        return "#%02X%02X%02XFF" % oklch(match[1])
    if match := re.fullmatch(r"rgb\((\d+) (\d+) (\d+) / ([\d.]+)\)", value):
        red, green, blue = (int(match[i]) for i in (1, 2, 3))
        return "#%02X%02X%02X%02X" % (red, green, blue, round(float(match[4]) * 255))
    # Mixed with transparent, a colour keeps itself and takes the share as its opacity.
    mix = r"color-mix\(in \w+, (.+?) ([\d.]+)%, transparent\)"
    if match := re.fullmatch(mix, value):
        base = colour(match[1], known)
        return f"{base[:7]}{round(float(match[2]) / 100 * 255):02X}" if base else None
    return None


def named_colour(name, raw, known):
    """A token's colour. One written in a way this can't read stops it, never goes missing."""
    value = colour(raw, known)
    if value is None:
        sys.exit(f"{name} is not a colour this can read: {raw}")
    return value


def pixels(value):
    """A length in pixels: rem, px, or a bare 0."""
    if value.endswith("rem"):
        return round(float(value[:-3]) * REM_PX, 3)
    return float(value.removesuffix("px"))


def split_layers(value):
    return re.split(r",\s*(?![^()]*\))", flatten_mixes(value))


def flatten_mixes(value):
    # A mix holds commas and brackets of its own. Commas in it become a mark that is undone later.
    def hide(match):
        return match[0].replace(",", "\x00")

    return re.sub(r"color-mix\((?:[^()]|\([^()]*\))*\)", hide, value)


def shadow(value, known):
    layers = []
    for layer in split_layers(value):
        layer = layer.replace("\x00", ",").strip()
        is_inset = layer.startswith("inset ")
        x, y, blur, spread, paint = layer.removeprefix("inset ").split(" ", 4)
        layers.append(
            {
                "inset": is_inset,
                "x": pixels(x),
                "y": pixels(y),
                "blur": pixels(blur),
                "spread": pixels(spread),
                "color": colour(paint, known),
            }
        )
    return layers


def type_scale(known):
    sizes = {}
    for name, value in known.items():
        match = re.fullmatch(r"--text-([\w]+(?:-(?:lower|upper))?)", name)
        if not match or f"{name}--line-height" not in known:
            continue
        size = pixels(value)
        over = re.fullmatch(r"calc\(([\d.]+) / ([\d.]+)\)", known[f"{name}--line-height"])
        ratio = float(over[1]) / float(over[2]) if over else float(known[f"{name}--line-height"])
        sizes[match[1]] = {"size": size, "lineHeight": round(size * ratio, 3)}
    return sizes


def read_tokens(para):
    def css(path):
        return without_comments((para / path).read_text())

    tokens = css(f"{FOUNDATION}/tokens.css")
    shared = css(f"{FOUNDATION}/para-colours.css")
    commuter = css(f"{FOUNDATION}/commuter-colours.css")

    known = {}
    for block in blocks(css(TAILWIND), "@theme default"):
        known |= declarations(block)
    for block in blocks(tokens, "@theme"):
        known |= declarations(block)
    shadows = {}
    for block in blocks(tokens, "@theme inline"):
        found = declarations(block)
        shadows |= {k: v for k, v in found.items() if k.startswith("--shadow-")}
        known |= {k: v for k, v in found.items() if k.startswith("--color-")}
    semantics = {}
    for block in blocks(tokens, ":root"):
        semantics |= declarations(block)
    # The light values. The page's dark ones are in a block of their own, which no page uses yet.
    light = r":root,\s*\[data-appearance='light'\]"
    for block in blocks(shared, light) + blocks(commuter, light):
        semantics |= declarations(block)
    known |= semantics

    return {
        "color": {
            name[2:]: named_colour(name, raw, known)
            for name, raw in semantics.items()
            if not name.startswith(NOT_COLOURS)
        },
        "type": type_scale(known),
        "spacing": pixels(known["--spacing"]),
        "radius": {
            name.removeprefix("--radius-"): pixels(value)
            for name, value in known.items()
            if name.startswith("--radius-")
        },
        "shadow": {
            name.removeprefix("--shadow-"): shadow(value, known) for name, value in shadows.items()
        },
        "duration": {
            name.removeprefix("--transition-duration-"): int(value.removesuffix("ms"))
            for name, value in known.items()
            if name.startswith("--transition-duration-") and value.endswith("ms")
        },
        "ease": {
            name.removeprefix("--ease-"): [float(n) for n in match[1].split(",")]
            for name, value in known.items()
            if name.startswith("--ease-")
            and (match := re.fullmatch(r"cubic-bezier\(([^)]+)\)", value.replace(" ", "")))
        },
    }


def camel(name):
    # A name in Kotlin can't start with a digit: 2xl is xl2.
    name = re.sub(r"^(\d+)([a-z]+)", r"\2\1", name)
    head, *rest = re.split(r"-+", name)
    return head + "".join(part[:1].upper() + part[1:] for part in rest)


def constant(name):
    return name.upper().replace("-", "_")


def number(value):
    return str(int(value)) if value == int(value) else str(value)


HEADER = """// Written by design-tokens/generate.py from Para's stylesheets. Change them there, not here.

package ph.para.app.design
"""


def kotlin_colour(value):
    return f"Color(0x{value[7:]}{value[1:7]})"


def colours_file(tokens):
    lines = [f"    val {camel(n)} = {kotlin_colour(v)}" for n, v in tokens["color"].items()]
    return (
        f"{HEADER}\nimport androidx.compose.ui.graphics.Color\n\n"
        "/** The website's colours, by the names its stylesheets give them. */\n"
        "internal object ParaColors {\n" + "\n".join(lines) + "\n}\n"
    )


def shadow_layer(layer):
    kind = "inset" if layer["inset"] else "drop"
    lengths = ", ".join(f"{number(layer[part])}f" for part in ("x", "y", "blur", "spread"))
    return f"            {kind}({lengths}, {kotlin_colour(layer['color'])}),\n"


def shadows_file(tokens):
    parts = [
        f"    val {camel(name)} =\n        listOf(\n"
        + "".join(map(shadow_layer, layers))
        + "        )\n"
        for name, layers in tokens["shadow"].items()
    ]
    return (
        f"{HEADER}\nimport androidx.compose.ui.graphics.Color\n\n"
        "/** The website's shadows, each a list of layers with the top one first. */\n"
        "internal object ParaShadows {\n" + "\n".join(parts) + "}\n"
    )


def scale_file(tokens):
    sizes = [
        f"    val {camel(name)} = TextSize({number(at['size'])}f, {number(at['lineHeight'])}f)\n"
        for name, at in tokens["type"].items()
    ]
    radii = [f"    val {camel(n)} = {number(v)}.dp\n" for n, v in tokens["radius"].items()]
    times = [f"    const val {constant(n)}_MS = {v}\n" for n, v in tokens["duration"].items()]
    eases = [
        f"    val {camel(name)} = CubicBezierEasing({', '.join(f'{number(n)}f' for n in curve)})\n"
        for name, curve in tokens["ease"].items()
        if name in EASES
    ]
    return (
        f"{HEADER}\nimport androidx.compose.animation.core.CubicBezierEasing\n"
        "import androidx.compose.ui.unit.dp\n\n"
        "/** The website's type scale. */\ninternal object ParaTextSizes {\n"
        + "".join(sizes)
        + "}\n\n/** How round its corners are. */\ninternal object ParaRadii {\n"
        + "".join(radii)
        + "}\n\n/** How long its moves take, and how they start and land. */\n"
        + "internal object ParaMotion {\n"
        + "".join(times)
        + "".join(eases)
        + "}\n"
    )


def outputs(para):
    tokens = read_tokens(para)
    written = {
        HERE / "tokens.json": json.dumps(tokens, indent=2) + "\n",
        KOTLIN / "ParaColors.kt": colours_file(tokens),
        KOTLIN / "ParaShadows.kt": shadows_file(tokens),
        KOTLIN / "ParaScale.kt": scale_file(tokens),
    }
    files = {path: text.encode() for path, text in written.items()}
    livvic = para / FOUNDATION / "fonts/livvic"
    for source, name in FONTS.items():
        files[REPO / f"androidApp/src/main/res/font/{name}.ttf"] = (
            livvic / f"{source}.ttf"
        ).read_bytes()
    files[REPO / "androidApp/src/main/assets/licences/livvic-OFL.txt"] = (
        livvic / "OFL.txt"
    ).read_bytes()
    return files


def main():
    is_check = "--check" in sys.argv
    places = [arg for arg in sys.argv[1:] if not arg.startswith("--")]
    if len(places) != 1:
        sys.exit(__doc__)
    stale = []
    for path, wanted in outputs(Path(places[0])).items():
        if path.exists() and path.read_bytes() == wanted:
            continue
        stale.append(str(path.relative_to(REPO)))
        if not is_check:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(wanted)
    if is_check and stale:
        names = "\n  ".join(stale)
        sys.exit(f"Out of date with Para:\n  {names}\nRun design-tokens/generate.py on a checkout.")
    print("Up to date." if not stale else "Wrote " + ", ".join(stale))


if __name__ == "__main__":
    main()
