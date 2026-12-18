package io.blurite.rscm.language.provider

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiManager
import io.blurite.rscm.core.RscmMappingParser
import io.blurite.rscm.language.RSCMUtil
import io.blurite.rscm.language.psi.RSCMFile
import io.blurite.rscm.language.psi.RSCMProperty
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.util.concurrent.ConcurrentHashMap

/**
 * Provider that loads properties from .rscm files.
 * This wraps the existing file-based loading mechanism.
 *
 * @author Auto-generated
 */
class FileRSCMProvider(private val project: Project) : RSCMProvider {

    /**
     * Key existence checks are queried per string literal on every highlighting pass, so they go through
     * rscm-core's plain-text [RscmMappingParser] instead of building/holding the PSI tree [getAllProperties]
     * and [getProperties] need for navigation. Cached by [Path] and mtime so a hot file isn't re-read and
     * re-parsed on every call.
     */
    private val keysByPath = ConcurrentHashMap<Path, Pair<FileTime, Set<String>>>()

    override fun getAllProperties(prefix: String): List<RSCMProperty> {
        val rscmFile = findRscmFile(prefix) ?: return emptyList()
        return RSCMUtil.findProperties(rscmFile)
    }

    override fun getProperties(prefix: String, key: String): List<RSCMProperty> {
        val rscmFile = findRscmFile(prefix) ?: return emptyList()
        return RSCMUtil.findProperties(rscmFile, key)
    }

    override fun supportsPrefix(prefix: String): Boolean {
        // Check file system directly to avoid circular dependency with RSCMUtil.isValidPrefix()
        return RSCMUtil.isValidPrefixFromFileSystem(project, prefix)
    }

    override fun containsKey(prefix: String, key: String): Boolean = rawKeys(prefix)?.contains(key) == true

    override fun getValue(prefix: String, key: String): String? {
        val rscmFile = findRscmFile(prefix) ?: return null
        return RSCMUtil.findProperties(rscmFile, key).firstOrNull()?.value
    }

    override fun getKeys(prefix: String): Collection<String> = rawKeys(prefix) ?: emptyList()

    /**
     * Keys parsed straight from the mapping file's text, without touching PSI or the VFS.
     */
    private fun rawKeys(prefix: String): Set<String>? {
        if (!supportsPrefix(prefix)) return null
        val path = RSCMUtil.constructPath(project, prefix) ?: return null
        val modified = try {
            Files.getLastModifiedTime(path)
        } catch (_: java.io.IOException) {
            return null
        }

        val cached = keysByPath[path]
        if (cached != null && cached.first == modified) return cached.second

        val keys = try {
            RscmMappingParser.parse(path)
        } catch (_: io.blurite.rscm.core.RscmMappingException) {
            // Deleted/unreadable between the mtime check above and the read; treat as empty rather than crash.
            return null
        }
        keysByPath[path] = modified to keys
        return keys
    }

    private fun findRscmFile(prefix: String): RSCMFile? {
        if (!supportsPrefix(prefix)) return null
        val path = RSCMUtil.constructPath(project, prefix) ?: return null
        // findFileByNioPath avoids forcing a VFS refresh on every resolve/annotate call
        val vf = VirtualFileManager.getInstance().findFileByNioPath(path) ?: return null
        return PsiManager.getInstance(project).findFile(vf) as? RSCMFile
    }
}
