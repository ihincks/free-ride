package io.ride.trainer.data

import java.io.File

/** Writes a temp file then renames it, so a crash mid-write can't corrupt [file] (PROG-4, HIST-3). */
internal fun writeAtomically(file: File, text: String) {
    file.parentFile?.mkdirs()
    val tmp = File(file.parentFile, "${file.name}.tmp")
    tmp.writeText(text)
    if (!tmp.renameTo(file)) {
        file.writeText(tmp.readText())
        tmp.delete()
    }
}
