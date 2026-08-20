package com.example.zenith.data.local.dao

import androidx.room.*
import com.example.zenith.data.local.entity.Category
import kotlinx.coroutines.flow.Flow

// ─────────────────────────────────────────────────────────────────────────────
// CategoryDao — database operations for categories
// ─────────────────────────────────────────────────────────────────────────────

@Dao
interface CategoryDao {

    // Insert — ignore if name already exists (prevents duplicates on re-seed)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategory(category: Category)

    @Delete
    suspend fun deleteCategory(category: Category)

    // All categories — defaults first, then user categories by creation time
    @Query("""
        SELECT * FROM categories 
        ORDER BY isDefault DESC, createdAt ASC
    """)
    fun getAllCategories(): Flow<List<Category>>

    // Check if a name already exists — for duplicate validation
    @Query("SELECT COUNT(*) FROM categories WHERE LOWER(name) = LOWER(:name)")
    suspend fun countByName(name: String): Int

    // Seed check — only seed if table is empty
    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    // Clean up duplicate category names (keeps earliest created entry for each name)
    @Query("""
        DELETE FROM categories 
        WHERE id NOT IN (
            SELECT MIN(id) FROM categories GROUP BY LOWER(name)
        )
    """)
    suspend fun deleteDuplicates()
}