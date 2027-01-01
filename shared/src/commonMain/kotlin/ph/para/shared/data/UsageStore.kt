package ph.para.shared.data

/** Where the usage counts are kept. Each app gives its own, outside the phone's backup. */
public interface UsageStore {
    /** What was last written, or null when nothing was. */
    public suspend fun read(): String?

    /** Keeps this in place of what was before. A write cut short must leave that. */
    public suspend fun write(text: String)
}
