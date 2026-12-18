package io.blurite.rscm.core

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.nameWithoutExtension

class RscmMappingIndex private constructor(
    private val keysByPrefix: Map<String, Set<String>>,
) {
    val prefixes: Set<String>
        get() = keysByPrefix.keys

    fun unresolvedReference(literal: String): RscmReference? {
        val separator = literal.indexOf('.')
        if (separator <= 0 || separator == literal.lastIndex) return null

        val prefix = literal.substring(0, separator)
        val keys = keysByPrefix[prefix] ?: return null
        val key = literal.substring(separator + 1)
        if (key in keys) return null

        return RscmReference(literal, prefix, key)
    }

    fun contains(reference: RscmReference): Boolean =
        reference.key in keysByPrefix.getOrElse(reference.prefix) { emptySet() }

    companion object {
        /**
         * Loads `.rscm` files plus OpenRune's `.dat`/`gamevals.toml` gameval formats from [directory], so
         * compile-time validation recognizes the same keys the IDE plugin does, not just plain `.rscm` files.
         */
        fun load(directory: Path): RscmMappingIndex {
            if (!Files.isDirectory(directory)) {
                throw RscmMappingException("RSCM mappings directory does not exist or is not a directory: '$directory'")
            }

            val mappings = linkedMapOf<String, MutableSet<String>>()
            fun merge(source: Map<String, Set<String>>) {
                for ((prefix, keys) in source) {
                    mappings.getOrPut(prefix) { linkedSetOf() }.addAll(keys)
                }
            }

            try {
                Files.list(directory).use { paths ->
                    paths
                        .filter { Files.isRegularFile(it) }
                        .sorted()
                        .forEach { file ->
                            when {
                                file.extension.equals("rscm", ignoreCase = true) ->
                                    mappings.getOrPut(file.nameWithoutExtension) { linkedSetOf() }.addAll(RscmMappingParser.parse(file))
                                file.extension.equals("dat", ignoreCase = true) ->
                                    merge(RscmGamevalDatParser.parse(file))
                            }
                        }
                }
                merge(RscmGamevalTomlParser.parseDirectory(directory))
            } catch (exception: RscmMappingException) {
                throw exception
            } catch (exception: Exception) {
                throw RscmMappingException("Unable to enumerate RSCM mappings directory '$directory'", exception)
            }

            return RscmMappingIndex(mappings)
        }
    }
}
