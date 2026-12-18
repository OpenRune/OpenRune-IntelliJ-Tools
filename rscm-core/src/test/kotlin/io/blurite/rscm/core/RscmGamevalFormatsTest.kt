package io.blurite.rscm.core

import java.io.DataOutputStream
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals

class RscmGamevalFormatsTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `decodes dat tables into key sets`() {
        val file = directory.resolve("gamevals.dat")
        Files.newOutputStream(file).use { out ->
            DataOutputStream(out).use { data ->
                data.writeInt(1)
                writeLengthPrefixed(data, "item")
                data.writeInt(2)
                writeLengthPrefixed(data, "abyssal_whip=4151")
                writeLengthPrefixed(data, "dragon_dagger=1215")
            }
        }

        assertEquals(
            mapOf("item" to setOf("abyssal_whip", "dragon_dagger")),
            RscmGamevalDatParser.parse(file),
        )
    }

    @Test
    fun `parses gamevals toml sections and merges across files`() {
        directory.resolve("a").createDirectories()
        directory.resolve("a/gamevals.toml").writeText(
            """
            # comment
            [gamevals.dbrows]
            row_one=1
            """.trimIndent(),
        )
        directory.resolve("b").createDirectories()
        directory.resolve("b/gamevals.toml").writeText(
            """
            [gamevals.dbrows]
            row_two=2
            [gamevals.items]
            item_one=3
            """.trimIndent(),
        )

        assertEquals(
            mapOf(
                "dbrows" to setOf("row_one", "row_two"),
                "items" to setOf("item_one"),
            ),
            RscmGamevalTomlParser.parseDirectory(directory),
        )
    }

    @Test
    fun `mapping index merges rscm, dat and toml sources for the same prefix`() {
        directory.resolve("item.rscm").writeText("abyssal_whip=4151\n")

        val datFile = directory.resolve("extra.dat")
        Files.newOutputStream(datFile).use { out ->
            DataOutputStream(out).use { data ->
                data.writeInt(1)
                writeLengthPrefixed(data, "item")
                data.writeInt(1)
                writeLengthPrefixed(data, "dragon_dagger=1215")
            }
        }

        val index = RscmMappingIndex.load(directory)

        assertEquals(null, index.unresolvedReference("item.abyssal_whip"))
        assertEquals(null, index.unresolvedReference("item.dragon_dagger"))
        assertEquals(
            RscmReference("item.missing", "item", "missing"),
            index.unresolvedReference("item.missing"),
        )
    }

    private fun writeLengthPrefixed(data: DataOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        data.writeShort(bytes.size)
        data.write(bytes)
    }
}
