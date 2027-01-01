package ph.para.shared.data

import io.ktor.http.encodeURLPathPart

/**
 * Where the published map and the basemap are served.
 *
 * The addresses are promised by Para's `docs/published-map-contract.md`. Nothing else in the apps
 * writes one by hand.
 */
public object PublishedMapAddresses {
    private const val SITE = "https://para.ph"
    private const val TILES = "https://tiles.para.ph"

    /** The shape of the index this build reads. */
    public const val INDEX_SCHEMA: Int = 6

    /** Every direction, hotspot and link. */
    public const val INDEX_URL: String = "$SITE/data/index.v$INDEX_SCHEMA.json"

    /** What a ride costs. */
    public const val FARES_URL: String = "$SITE/data/fares.v1.json"

    /** The big places the map names before its streets show. */
    public const val LANDMARKS_URL: String = "$SITE/data/map-landmarks.v1.json"

    /** One direction's full line. */
    public fun lineUrl(directionId: String): String =
        "$SITE/data/lines/${directionId.encodeURLPathPart()}.json"

    /** What the offline map is now: its file, how large that is, and its checksum. */
    public const val OFFLINE_MAP_URL: String = "$TILES/offline/v1/metro-manila.json"

    /** The offline map itself, by the name its description gives. */
    public fun offlineMapFileUrl(file: String): String =
        "$TILES/offline/v1/${file.encodeURLPathPart()}"

    /** One signboard's picture, by the file name a direction gives it. */
    public fun signboardUrl(name: String): String =
        "$SITE/data/signboards/${name.encodeURLPathPart()}"

    /** A basemap style, which names its own tiles, sprite and glyphs. */
    public fun styleUrl(style: BasemapStyle): String = "$TILES/styles/${style.fileName}"
}

/** The basemap styles Para's tiles server carries. */
public enum class BasemapStyle(
    internal val fileName: String,
) {
    Liberty("liberty"),
    Positron("positron"),
    Fiord("fiord"),
}
