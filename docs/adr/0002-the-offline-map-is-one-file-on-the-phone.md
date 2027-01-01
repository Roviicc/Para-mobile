---
status: accepted
date: 2027-01-01
---

# The offline map is one file on the phone, and viewed tiles are kept beside it

The owner approved the offline plan on 2027-01-01: tiles the commuter has viewed are kept by themselves, up to 100 MB, and the whole of Metro Manila (about 80 MB) can be downloaded as one file.

## What was tried

MapLibre Android 13.9 was given Para's map as a PMTiles file in the app's own folder (`pmtiles://file://…`), on an emulator in airplane mode with the library's own store emptied. The file was made from the 3,921 tiles the server gives for the published build: 79.1 MB.

- **It draws the map from the file alone.** Streets, water and place names, with no network.
- **The letters must be on the phone too.** While a letter file is missing, the library holds back the whole tile, streets included, and not only the words. So the download keeps the style's letters and markers beside the tiles, and an empty file for each range of letters it leaves out.

## Decision

- **The download is the PMTiles file**, read in place. It is never unpacked.
- **Not MapLibre's offline regions.** They ask for a region tile by tile: about 3,900 requests, where the tiles server allows 600 a minute to an address that a mobile network shares among many phones. They would also hold every tile a second time.
- **Viewed tiles stay in MapLibre's own store**, `mbgl-offline.db` in the app's files folder, with its size set to 100 MB in place of 50. It drops the longest unseen first.

## What follows

- **A new monthly build of the tiles changes their addresses.** Viewed tiles are kept under the old ones, so once the phone has the new style, a place has to be seen again with a signal. The daily check leaves the style alone for this reason. The downloaded file has no such gap: it is used until the next one is whole and checked.
- The download needs an address for the whole file, which the tiles server does not have yet.
