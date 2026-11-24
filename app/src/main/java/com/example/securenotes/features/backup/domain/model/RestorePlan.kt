package com.example.securenotes.features.backup.domain.model

/**
 * What a restore will change locally.
 *
 * Rules, per note matched by uuid:
 * - Only in the backup → [toInsert].
 * - In both, the backup copy edited later → [toUpdate]. The local copy is newer → kept.
 * - Only on the phone → kept.
 * - Deleted on the phone since the last backup → not brought back; the next
 *   backup deletes it from Drive.
 */
data class RestorePlan(
    val toInsert: List<BackupNote>,
    val toUpdate: List<BackupNote>,
    val keptLocal: Int,
) {
    val changesCount: Int get() = toInsert.size + toUpdate.size

    companion object {
        fun of(
            local: List<BackupNote>,
            backup: List<BackupNote>,
            deletedLocally: Set<String>,
        ): RestorePlan {
            val localByUuid = local.associateBy { it.uuid }
            val toInsert = mutableListOf<BackupNote>()
            val toUpdate = mutableListOf<BackupNote>()
            var keptLocal = 0
            backup.forEach { remote ->
                val mine = localByUuid[remote.uuid]
                when {
                    remote.uuid in deletedLocally -> Unit
                    mine == null -> toInsert += remote
                    remote.lastModified > mine.lastModified -> toUpdate += remote
                    else -> keptLocal++
                }
            }
            return RestorePlan(toInsert, toUpdate, keptLocal)
        }
    }
}
