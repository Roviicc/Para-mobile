// Copies how the website draws its basemap: the layers it lays over Para's tiles, and the pictures
// those layers name. Run it with the website running, as its own code is what works them out:
//
//     cd ../Para && npx vite --mode production --port 5173
//     node design-tokens/map/export.mjs
//
// The port is one the tiles server answers. Playwright and its browser come from the machine.
import { mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';

const { chromium } = createRequire(import.meta.url)('playwright');
const SITE = 'http://localhost:5173/';
const OUT = fileURLToPath(new URL('../../androidApp/src/main/assets/map/', import.meta.url));
// The website's own sources, but for the landmarks: the app draws the routes and hotspots itself.
const KEPT_SOURCES = new Set([undefined, 'openmaptiles', 'map-landmarks']);

const browser = await chromium.launch();
const page = await browser.newPage();
await page.goto(SITE);
await page.waitForSelector('[data-directions]:not([data-directions="0"])');
// The places' markers and names come with a part of the page that loads after the routes.
await page.waitForTimeout(15_000);

const drawn = await page.evaluate(async () => {
  const host = document.querySelector('[data-dock-host]');
  let fiber = host[Object.keys(host).find((key) => key.startsWith('__reactFiber'))];
  let map = null;
  for (; fiber && !map; fiber = fiber.return) {
    for (let hook = fiber.memoizedState; hook?.next !== undefined; hook = hook.next) {
      if (typeof hook.memoizedState?.getStyle === 'function') map = hook.memoizedState;
    }
  }
  // A picture is drawn when the map first needs it. All those a layer names are drawn here.
  const { layers } = map.getStyle();
  const named = new Set(JSON.stringify(layers).match(/establishment-[a-z-]+[a-z]/g));
  const { addEstablishmentImage } = await import(
    '/src/features/routes/map/establishment-images.ts'
  );
  for (const layer of layers) named.delete(layer.id);
  for (const id of named) addEstablishmentImage(map, id);
  await new Promise((resolve) => setTimeout(resolve, 3000));
  const pictures = {};
  for (const id of map.listImages().filter((name) => name.startsWith('establishment-'))) {
    const { data } = map.style.getImage(id);
    const canvas = document.createElement('canvas');
    [canvas.width, canvas.height] = [data.width, data.height];
    const pixels = new ImageData(new Uint8ClampedArray(data.data), data.width, data.height);
    canvas.getContext('2d').putImageData(pixels, 0, 0);
    pictures[id] = canvas.toDataURL();
  }
  return { layers, pictures, missing: [...named].filter((id) => !map.hasImage(id)) };
});
await browser.close();

if (drawn.missing.length > 0) throw new Error(`No picture for ${drawn.missing.join(', ')}`);

// The website takes NAIA's own name off once the landmarks name it. The app can't count on them, so
// the name stays, and the two keep clear of each other as any two names do.
const NOT_NAIA = JSON.stringify(['!=', ['get', 'iata'], 'MNL']);
// A rail stop within reach of one of Para's stations is left out on the website. Those places are
// the published map's, which changes, so none is written here.
const withoutPlaces = (value) => {
  if (!Array.isArray(value)) return value;
  if (value[0] === 'within') return false;
  return JSON.stringify(value) === NOT_NAIA ? true : value.map(withoutPlaces);
};
const isKept = (layer) =>
  KEPT_SOURCES.has(layer.source) &&
  !layer.id.startsWith('warm-programs') &&
  layer.layout?.visibility !== 'none';
const layers = drawn.layers
  .filter(isKept)
  .map((layer) => (layer.filter ? { ...layer, filter: withoutPlaces(layer.filter) } : layer));

rmSync(OUT, { recursive: true, force: true });
mkdirSync(`${OUT}pictures`, { recursive: true });
writeFileSync(`${OUT}layers.json`, layers.map((layer) => JSON.stringify(layer)).join(',\n').replace(/^/, '[\n') + '\n]\n');
for (const [id, url] of Object.entries(drawn.pictures))
  writeFileSync(`${OUT}pictures/${id}.png`, Buffer.from(url.split(',')[1], 'base64'));
console.log(`${layers.length} layers, ${Object.keys(drawn.pictures).length} pictures`);
