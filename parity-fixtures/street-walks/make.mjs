// Asks the website's own street-walk.ts for walks over its own four test tiles, and writes the tiles
// and the answers to parity-fixtures/street-walks.json. The website has no file of these cases.
//
//     git clone --depth 1 https://github.com/ParaOrg/Para /tmp/para
//     cd /tmp/para
//     git fetch --depth 1 origin <the commit in ../README.md> && git checkout FETCH_HEAD
//     node --experimental-strip-types --import ./scripts/node/ts-resolve.mjs \
//       <this repository>/parity-fixtures/street-walks/make.mjs
import { readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { gunzipSync } from 'node:zlib';

const para = pathToFileURL(`${process.cwd()}/`);
const { streetWalk } = await import(new URL('src/features/routes/geo/street-walk.ts', para));
const { walkWaysAround } = await import(new URL('src/features/routes/map/walk-ways-around.ts', para));
const { haversine } = await import(new URL('src/shared/utils/geo.ts', para));

const folder = new URL('tests/unit/fixtures/street-walk/', para);
const tiles = readdirSync(folder)
  .sort()
  .map((name) => JSON.parse(gunzipSync(readFileSync(new URL(name, folder))).toString()));

/** A point of a tile's grid in degrees, as MapLibre gives it. */
const lngLat = (tile, px, py) => {
  const n = 2 ** tile.z;
  const y = Math.PI - (2 * Math.PI * (tile.y + py / tile.extent)) / n;
  return [
    ((tile.x + px / tile.extent) / n) * 360 - 180,
    (Math.atan(Math.sinh(y)) * 180) / Math.PI,
  ];
};
const features = tiles.flatMap((tile) =>
  tile.features.map((feature) => ({
    _z: tile.z,
    _x: tile.x,
    _y: tile.y,
    properties: feature.p,
    geometry: {
      type: 'MultiLineString',
      coordinates: feature.g.map((line) => {
        const points = [];
        for (let k = 0; k < line.length; k += 2) points.push(lngLat(tile, line[k], line[k + 1]));
        return points;
      }),
    },
  })),
);

/** All the website asks of its map. */
const map = { querySourceFeatures: () => features };

// The website's own seven (its street-walk-test.mjs), then walks up to 400 m from points spread over
// the tiles, so that some find no street, or none that joins the two.
const named = [
  ['Quiapo Church to Quezon Boulevard', [120.9837, 14.5987], [120.98463, 14.6009]],
  ['Quiapo Church to Rizal Avenue, by Carriedo', [120.9837, 14.5987], [120.98142, 14.59955]],
  ['Liwasang Bonifacio to Villegas', [120.9805, 14.5947], [120.98188, 14.59255]],
  ['inside UST to España', [120.989, 14.6098], [120.98951, 14.60679]],
  ['Dapitan to Lacson', [120.991, 14.6125], [120.99182, 14.61084]],
  ['Port Area to Bonifacio Drive', [120.9705, 14.5875], [120.97166, 14.58968]],
  ['across EDSA at Cubao', [121.05, 14.62], [121.053, 14.6196]],
];
// Spread the same way each time it runs.
let seed = 20270102;
const random = () => {
  seed = (seed * 1103515245 + 12345) % 2147483648;
  return seed / 2147483648;
};
const spread = Array.from({ length: 80 }, (_, k) => {
  const tile = tiles[k % tiles.length];
  const start = lngLat(tile, random() * tile.extent, random() * tile.extent);
  const turn = random() * 2 * Math.PI;
  const metres = 20 + random() * 380;
  const end = [
    start[0] + (metres * Math.sin(turn)) / 107_600,
    start[1] + (metres * Math.cos(turn)) / 111_195,
  ];
  return [`spread ${k + 1}`, start, end];
});

/** No more digits than the walk is compared to, about a millimetre. */
const short = (number) => Number(number.toFixed(8));
const walks = [...named, ...spread].map(([id, start, end]) => {
  const ways = walkWaysAround(map, start, end);
  const walk = streetWalk(start, end, ways);
  return {
    id,
    start,
    end,
    crowM: short(haversine(start, end)),
    metres: short(walk.metres),
    straightBecause: walk.straightBecause,
    line: walk.coordinates.map((point) => point.map(short)),
  };
});

const lines = (items) => items.map((item) => JSON.stringify(item)).join(',\n');
writeFileSync(
  fileURLToPath(new URL('../street-walks.json', import.meta.url)),
  `{"attribution":"© OpenStreetMap contributors, © OpenMapTiles","tiles":[\n${lines(tiles)}\n],"walks":[\n${lines(walks)}\n]}\n`,
);
const why = Object.groupBy(walks, (walk) => walk.straightBecause ?? 'along the streets');
console.log(Object.entries(why).map(([reason, of]) => `${reason}: ${of.length}`).join(', '));
