package com.example.securenotes.features.backup.domain.model

/**
 * What a restore will change locally.
 *
 * Rules, per note or reminder matched by uuid:
 * - Only in the backup → inserted.
 * - In both, the backup copy edited later → updated. The local copy is newer → kept.
 * - Only on the phone → kept.
 * - Deleted on the phone since the last backup → not brought back; the next
 *   backup deletes it from Drive.
 */
data class RestorePlan(
    val toInsert: List<BackupNote>,
    val toUpdate: List<BackupNote>,
    val keptLocal: Int,
    val remindersToInsert: List<BackupReminder> = emptyList(),
    val remindersToUpdate: List<BackupReminder> = emptyList(),
) {
    val changesCount: Int
        get() = toInsert.size + toUpdate.size + remindersToInsert.size + remindersToUpdate.size

    companion object {
        fun of(
            local: List<BackupNote>,
            backup: List<BackupNote>,
            deletedLocally: Set<String>,
            localReminders: List<BackupReminder> = emptyList(),
            backupReminders: List<BackupReminder> = emptyList(),
        ): RestorePlan {
            val notes = merge(local, backup, deletedLocally, { it.uuid }, { it.lastModified })
            val reminders = merge(localReminders, backupReminders, deletedLocally, { it.uuid }, { it.lastModified })
            return RestorePlan(
                toInsert = notes.toInsert,
                toUpdate = notes.toUpdate,
                keptLocal = notes.keptLocal + reminders.keptLocal,
                remindersToInsert = reminders.toInsert,
                remindersToUpdate = reminders.toUpdate,
            )
        }

        private class Merge<T>(val toInsert: List<T>, val toUpdate: List<T>, val keptLocal: Int)

        private fun <T> merge(
            local: List<T>,
            backup: List<T>,
            deletedLocally: Set<String>,
            uuidOf: (T) -> String,
            lastModifiedOf: (T) -> Long,
        ): Merge<T> {
            val localByUuid = local.associateBy(uuidOf)
            val toInsert = mutableListOf<T>()
            val toUpdate = mutableListOf<T>()
            var keptLocal = 0
            backup.forEach { remote ->
                val mine = localByUuid[uuidOf(remote)]
                when {
                    uuidOf(remote) in deletedLocally -> Unit
                    mine == null -> toInsert += remote
                    lastModifiedOf(remote) > lastModifiedOf(mine) -> toUpdate += remote
                    else -> keptLocal++
                }
            }
            return Merge(toInsert, toUpdate, keptLocal)
        }
    }
}
