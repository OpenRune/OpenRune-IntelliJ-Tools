package io.blurite.rscm.core

import java.io.BufferedInputStream
import java.io.DataInputStream
import java.nio.file.Files
import java.nio.file.Path

/**
 * Parses OpenRune's binary gameval `.dat` format: a sequence of named tables, each holding
 * length-prefixed `key=value` entries. Mirrors `AlterConstantProvider.decodeGameValDat` in the IDE
 * plugin so the standalone compiler validation recognizes the same keys the IDE does.
 */
object RscmGamevalDatParser {
    fun parse(file: Path): Map<String, Set<String>> {
        try {
            DataInputStream(BufferedInputStream(Files.newInputStream(file))).use { input ->
                val tables = linkedMapOf<String, MutableSet<String>>()
                var buffer = ByteArray(256)
                val tableCount = input.readInt()

                repeat(tableCount) {
                    val nameLength = input.readUnsignedShort()
                    if (nameLength > buffer.size) buffer = ByteArray(nameLength)
                    input.readFully(buffer, 0, nameLength)
                    val tableName = String(buffer, 0, nameLength, Charsets.UTF_8)

                    val itemCount = input.readInt()
                    val keys = tables.getOrPut(tableName) { linkedSetOf() }

                    repeat(itemCount) {
                        val itemLength = input.readUnsignedShort()
                        if (itemLength > buffer.size) buffer = ByteArray(itemLength)
                        input.readFully(buffer, 0, itemLength)
                        val entry = String(buffer, 0, itemLength, Charsets.UTF_8)

                        val separator = entry.indexOf('=')
                        val key = if (separator > 0) entry.substring(0, separator) else entry
                        if (key.isNotEmpty()) keys.add(key)
                    }
                }
                return tables
            }
        } catch (exception: RscmMappingException) {
            throw exception
        } catch (exception: Exception) {
            throw RscmMappingException("Unable to read RSCM gameval dat file '$file'", exception)
        }
    }
}
