package id.branchworld.game.platform.storage

/**
 * The save layout every platform shares, over any [BlobStorage]:
 * - `island-v3.json` is the original single slot, with `island-v2.json` and `island-v1.json` read as fallbacks;
 * - `worlds/<name>` holds each named file (island histories and the profile), with names checked against
 *   [SAVE_FILE_NAME].
 */
class KeyedWorldSaveStore(private val storage: BlobStorage) : WorldSaveStore {
    override suspend fun read(maxBytes: Int): ByteArray? =
        (listOf(SLOT_KEY) + LEGACY_SLOT_KEYS).firstNotNullOfOrNull { storage.read(it, maxBytes)?.within(maxBytes) }

    override suspend fun write(bytes: ByteArray, replace: Boolean): Boolean = storage.write(SLOT_KEY, bytes, replace)

    override suspend fun readFile(name: String, maxBytes: Int): ByteArray? =
        storage.read(fileKey(name), maxBytes)?.within(maxBytes)

    override suspend fun writeFile(name: String, bytes: ByteArray): Boolean =
        storage.write(fileKey(name), bytes, replace = true)

    override suspend fun createFile(name: String, bytes: ByteArray): Boolean =
        storage.write(fileKey(name), bytes, replace = false)

    private fun fileKey(name: String): String {
        require(SAVE_FILE_NAME.matches(name)) { "Not a save file name: $name" }
        return WORLDS_FOLDER + name
    }

    private fun ByteArray.within(maxBytes: Int) = also { if (size > maxBytes) throw SaveFileTooLarge() }

    companion object {
        const val SLOT_KEY = "island-v3.json"
        val LEGACY_SLOT_KEYS = listOf("island-v2.json", "island-v1.json")
        const val WORLDS_FOLDER = "worlds/"
    }
}
