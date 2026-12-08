package com.oneplus13rgroup.oneplusupdater.flasher.data

import com.oneplus13rgroup.oneplusupdater.R
import com.oneplus13rgroup.oneplusupdater.flasher.Str
import android.content.Context
import java.io.File
import java.io.IOException
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.tukaani.xz.XZInputStream

/** Extracts repo.tar.xz from the APK (the part of Flasher_Builder needed to build) into app storage. */
object RepoBundle {
    @Synchronized
    fun ensure(ctx: Context): File {
        val dest = File(ctx.filesDir, "repo")
        val stamp = File(ctx.filesDir, "repo.stamp")
        // Re-extracted after every app update.
        val expected = ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime.toString()
        if (dest.isDirectory && stamp.isFile && stamp.readText() == expected) return dest

        stamp.delete()
        dest.deleteRecursively()
        try {
            val root = dest.apply { mkdirs() }.canonicalFile
            val buf = ByteArray(1 shl 16)
            TarArchiveInputStream(XZInputStream(ctx.assets.open("repo.tar.xz").buffered())).use { zin ->
                var e = zin.nextEntry
                while (e != null) {
                    val out = File(root, e.name).canonicalFile
                    if (!out.path.startsWith(root.path + File.separator)) throw IOException(Str.get(R.string.err_bad_path, e.name))
                    if (e.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        out.outputStream().use { fos ->
                            while (true) {
                                val n = zin.read(buf)
                                if (n < 0) break
                                fos.write(buf, 0, n)
                            }
                        }
                    }
                    e = zin.nextEntry
                }
            }
            stamp.writeText(expected)
        } catch (t: Throwable) {
            dest.deleteRecursively()
            throw t
        }
        return dest
    }
}
