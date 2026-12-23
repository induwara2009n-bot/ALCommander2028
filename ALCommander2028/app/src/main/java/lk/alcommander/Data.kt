package lk.alcommander

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity data class Topic(@PrimaryKey(autoGenerate = true) val id: Long = 0,
 val subject: String, val chapter: String, val name: String, val stage: Int = 0)
@Entity data class Session(@PrimaryKey val startedAt: Long,
 val subject: String, val seconds: Long, val day: Long)

@Dao interface AppDao {
 @Query("SELECT * FROM Topic ORDER BY chapter, name") fun topics(): Flow<List<Topic>>
 @Query("SELECT * FROM Session ORDER BY startedAt DESC") fun sessions(): Flow<List<Session>>
 @Upsert suspend fun save(t: Topic)
 @Delete suspend fun delete(t: Topic)
 @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(s: Session)
}
@Database(entities = [Topic::class, Session::class], version = 1, exportSchema = false)
abstract class Db : RoomDatabase() {
 abstract fun dao(): AppDao
 companion object {
  @Volatile private var i: Db? = null
  fun get(c: Context) = i ?: synchronized(this) {
   i ?: Room.databaseBuilder(c.applicationContext, Db::class.java, "commander.db").build().also { i = it }
  }
 }
}
