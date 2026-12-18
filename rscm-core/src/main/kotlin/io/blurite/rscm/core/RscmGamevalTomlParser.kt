package io.blurite.rscm.core

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * Parses OpenRune's `gamevals.toml` format: `[gamevals.prefix]` sections holding flat `key = value`
 * lines. No nested tables or arrays are used, so a hand-rolled line scan is enough; mirrors
 * `AlterConstantProvider.parseGameValsToml`/`sectionPrefix` in the IDE plugin so the standalone
 * compiler validation recognizes the same keys the IDE does.
 */
object RscmGamevalTomlParser {
    private const val GAMEVALS_TOML = "gamevals.toml"
    private const val SECTION_PREFIX = "[gamevals."

    /**
     * Finds every `gamevals.toml` file anywhere under [root] and merges their keys by prefix.
     */
    fun parseDirectory(root: Path): Map<String, Set<String>> {
        val tables = linkedMapOf<String, MutableSet<String>>()
        try {
            Files.walk(root).use { paths ->
                paths
                    .filter { Files.isRegularFile(it) && it.fileName.toString() == GAMEVALS_TOML }
                    .forEach { file -> parseFile(file, tables) }
            }
        } catch (exception: RscmMappingException) {
            throw exception
        } catch (exception: Exception) {
            throw RscmMappingException("Unable to enumerate gamevals.toml files under '$root'", exception)
        }
        return tables
    }

    private fun parseFile(file: Path, tables: MutableMap<String, MutableSet<String>>) {
        try {
            var keys: MutableSet<String>? = null
            Files.newBufferedReader(file, StandardCharsets.UTF_8).use { reader ->
                reader.forEachLine { rawLine ->
                    val line = rawLine.trim()
                    if (line.isEmpty() || line[0] == '#') return@forEachLine

                    if (line[0] == '[') {
                        keys = sectionPrefix(line)?.let { prefix -> tables.getOrPut(prefix) { linkedSetOf() } }
                        return@forEachLine
                    }

                    val current = keys ?: return@forEachLine
                    val separator = line.indexOf('=')
                    if (separator <= 0) return@forEachLine
                    val key = line.substring(0, separator).trim()
                    if (key.isNotEmpty()) current.add(key)
                }
            }
        } catch (exception: Exception) {
            throw RscmMappingException("Unable to read RSCM gameval toml file '$file'", exception)
        }
    }

    private fun sectionPrefix(line: String): String? {
        if (!line.startsWith(SECTION_PREFIX) || !line.endsWith("]")) return null
        val prefix = line.substring(SECTION_PREFIX.length, line.length - 1)
        if (prefix.isEmpty() || prefix.indexOf(']') >= 0) return null
        return prefix
    }
}
