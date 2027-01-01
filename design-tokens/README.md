# Design tokens

The website's colours, type, spacing, corners, shadows and motion, copied from [Para's stylesheets](https://github.com/ParaOrg/Para/tree/main/src/design-system/foundation), which stay the one source. Nothing here is edited by hand.

| File | What it is |
| --- | --- |
| `tokens.json` | The tokens with their values worked out. For any platform, the iPhone app included |
| `generate.py` | Writes `tokens.json`, the Android app's copy in `androidApp/…/design/`, and the font files |
| `icons.py` | Writes the website's icons as Android's drawables. Run it by hand with a checkout of Para |
| `map/export.mjs` | Copies how the website draws its basemap. Run it by hand with the website running |

To take a change from the website, with a checkout of Para that has had `npm ci`:

```sh
python3 design-tokens/generate.py ../Para
```

The **Design tokens** workflow fails when this copy is out of date. It runs each morning, and on a pull request that touches the copy. GitHub turns the morning run off after 60 days with no activity in the repository.

Left out: the dark colours, which no page of the website uses yet, the two gradients, the two hairline widths and the tooltip's delay. Spacing is one number, 4, so Kotlin writes it as `dp`.

Livvic is under the SIL Open Font License, whose text the app carries in `assets/licences/`.
