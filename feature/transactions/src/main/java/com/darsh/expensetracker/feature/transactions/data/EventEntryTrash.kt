package com.darsh.expensetracker.feature.transactions.data

import com.darsh.expensetracker.feature.splits.domain.EntryTrash
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

/** Deleting an event with its entries (D-45) moves each one to Trash like the entry screen does. */
class EventEntryTrash @Inject constructor(private val entries: EntryRepository) : EntryTrash {
    override suspend fun moveToTrash(ids: List<String>) {
        val now = System.currentTimeMillis()
        ids.forEach { entries.moveToTrash(it, now) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface EventEntryTrashModule {
    @Binds fun entryTrash(trash: EventEntryTrash): EntryTrash
}
