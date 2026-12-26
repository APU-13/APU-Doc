package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import com.example.data.model.ChecklistEntry
import com.example.data.model.DeskItem
import com.example.data.model.OpenTab
import com.example.data.model.PdfAnnotation
import com.example.data.model.SavedSignature
import kotlinx.coroutines.flow.Flow

@Dao
interface DeskDao {
    // Desk items
    @Query("SELECT * FROM desk_items ORDER BY pinned DESC, updatedAt DESC")
    fun observeAllItems(): Flow<List<DeskItem>>

    @Query("SELECT * FROM desk_items WHERE id = :id")
    fun observeItem(id: Long): Flow<DeskItem?>

    @Query("SELECT * FROM desk_items WHERE id = :id")
    suspend fun getItemById(id: Long): DeskItem?

    @Query("SELECT * FROM desk_items WHERE type = 'PDF' ORDER BY updatedAt DESC")
    fun observePdfItems(): Flow<List<DeskItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: DeskItem): Long

    @Update
    suspend fun updateItem(item: DeskItem)

    @Query("DELETE FROM desk_items WHERE id = :id")
    suspend fun deleteItemById(id: Long)

    @Query("UPDATE desk_items SET pinned = :pinned, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE desk_items SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameItem(id: Long, title: String, updatedAt: Long = System.currentTimeMillis())

    // Open tabs
    @Query("SELECT * FROM open_tabs ORDER BY sortOrder ASC, lastOpenedAt DESC")
    fun observeOpenTabs(): Flow<List<OpenTab>>

    @Query("SELECT * FROM open_tabs WHERE itemId = :itemId LIMIT 1")
    suspend fun getTabForItem(itemId: Long): OpenTab?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTab(tab: OpenTab): Long

    @Update
    suspend fun updateTab(tab: OpenTab)

    @Query("DELETE FROM open_tabs WHERE itemId = :itemId")
    suspend fun closeTabByItemId(itemId: Long)

    @Query("DELETE FROM open_tabs")
    suspend fun clearAllTabs()

    // Checklist entries
    @Query("SELECT * FROM checklist_entries ORDER BY sortOrder ASC, id ASC")
    fun observeAllChecklistEntries(): Flow<List<ChecklistEntry>>

    @Query("SELECT * FROM checklist_entries WHERE itemId = :itemId ORDER BY sortOrder ASC, id ASC")
    fun observeChecklistEntries(itemId: Long): Flow<List<ChecklistEntry>>

    @Query("SELECT * FROM checklist_entries WHERE itemId = :itemId ORDER BY sortOrder ASC, id ASC")
    suspend fun getChecklistEntries(itemId: Long): List<ChecklistEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChecklistEntry(entry: ChecklistEntry): Long

    @Update
    suspend fun updateChecklistEntry(entry: ChecklistEntry)

    @Query("DELETE FROM checklist_entries WHERE id = :id")
    suspend fun deleteChecklistEntry(id: Long)

    @Query("DELETE FROM checklist_entries WHERE itemId = :itemId AND isChecked = 1")
    suspend fun deleteCompletedEntries(itemId: Long)

    // PDF annotations
    @Query("SELECT * FROM pdf_annotations WHERE itemId = :itemId ORDER BY pageIndex ASC, createdAt ASC")
    fun observeAnnotations(itemId: Long): Flow<List<PdfAnnotation>>

    @Query("SELECT * FROM pdf_annotations WHERE itemId = :itemId ORDER BY pageIndex ASC, createdAt ASC")
    suspend fun getAnnotations(itemId: Long): List<PdfAnnotation>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnotation(annotation: PdfAnnotation): Long

    @Update
    suspend fun updateAnnotation(annotation: PdfAnnotation)

    @Query("DELETE FROM pdf_annotations WHERE id = :id")
    suspend fun deleteAnnotationById(id: Long)

    @Query("DELETE FROM pdf_annotations WHERE itemId = :itemId AND pageIndex = :pageIndex")
    suspend fun clearAnnotationsOnPage(itemId: Long, pageIndex: Int)

    // Saved signatures
    @Query("SELECT * FROM saved_signatures ORDER BY createdAt DESC")
    fun observeSignatures(): Flow<List<SavedSignature>>

    @Query("SELECT * FROM saved_signatures WHERE id = :id LIMIT 1")
    suspend fun getSignatureById(id: Long): SavedSignature?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSignature(signature: SavedSignature): Long

    @Query("DELETE FROM saved_signatures WHERE id = :id")
    suspend fun deleteSignatureById(id: Long)
}

@Database(
    entities = [
        DeskItem::class,
        OpenTab::class,
        PdfAnnotation::class,
        SavedSignature::class,
        ChecklistEntry::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun deskDao(): DeskDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "apu_docdesk.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
