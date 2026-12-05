package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorite_teams")
data class FavoriteTeamEntity(
    @PrimaryKey val id: String,
    val name: String,
    val shortName: String,
    val logo: String,
    val leagueId: String,
    val isRfef: Boolean,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorite_players")
data class FavoritePlayerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val detail: String,
    val leagueId: String,
    val photoUrl: String,
    val isRfef: Boolean,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_news")
data class SavedNewsEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val dateIso: String,
    val imageUrl: String,
    val articleUrl: String,
    val byline: String,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorite_youth_clubs")
data class FavoriteYouthClubEntity(
    @PrimaryKey val name: String,
    val categoryTitle: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_rumours")
data class UserRumourEntity(
    @PrimaryKey(autoGenerate = true) val uid: Long = 0,
    val title: String,
    val description: String,
    val statusName: String,
    val source: String,
    val dateIso: String
)

@Entity(tableName = "saved_lineups")
data class SavedLineupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val formation: String,
    val side: String,
    val teamName: String,
    val playersJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "alert_logs")
data class AlertLogEntity(
    @PrimaryKey val id: String,
    val message: String,
    val timestampMs: Long
)

@Dao
interface FavoritesDao {
    @Query("SELECT * FROM favorite_teams ORDER BY addedAt DESC")
    fun observeTeams(): Flow<List<FavoriteTeamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeam(team: FavoriteTeamEntity)

    @Query("DELETE FROM favorite_teams WHERE id = :teamId")
    suspend fun deleteTeam(teamId: String)

    @Query("SELECT * FROM favorite_players ORDER BY addedAt DESC")
    fun observePlayers(): Flow<List<FavoritePlayerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayer(player: FavoritePlayerEntity)

    @Query("DELETE FROM favorite_players WHERE id = :playerId")
    suspend fun deletePlayer(playerId: String)

    @Query("SELECT * FROM saved_news ORDER BY savedAt DESC")
    fun observeSavedNews(): Flow<List<SavedNewsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedNews(news: SavedNewsEntity)

    @Query("DELETE FROM saved_news WHERE id = :newsId")
    suspend fun deleteSavedNews(newsId: String)

    @Query("SELECT * FROM favorite_youth_clubs ORDER BY addedAt DESC")
    fun observeYouthClubs(): Flow<List<FavoriteYouthClubEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertYouthClub(club: FavoriteYouthClubEntity)

    @Query("DELETE FROM favorite_youth_clubs WHERE name = :name")
    suspend fun deleteYouthClub(name: String)

    @Query("SELECT * FROM user_rumours ORDER BY uid DESC")
    fun observeRumours(): Flow<List<UserRumourEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRumour(rumour: UserRumourEntity)

    @Query("DELETE FROM user_rumours WHERE uid = :uid")
    suspend fun deleteRumour(uid: Long)

    @Query("SELECT * FROM saved_lineups ORDER BY createdAt DESC")
    fun observeLineups(): Flow<List<SavedLineupEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLineup(lineup: SavedLineupEntity)

    @Query("DELETE FROM saved_lineups WHERE id = :id")
    suspend fun deleteLineup(id: Long)

    @Query("SELECT * FROM alert_logs ORDER BY timestampMs DESC LIMIT 40")
    fun observeAlerts(): Flow<List<AlertLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AlertLogEntity)

    @Query("DELETE FROM alert_logs")
    suspend fun clearAlerts()
}

@Database(
    entities = [
        FavoriteTeamEntity::class,
        FavoritePlayerEntity::class,
        SavedNewsEntity::class,
        FavoriteYouthClubEntity::class,
        UserRumourEntity::class,
        SavedLineupEntity::class,
        AlertLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoritesDao(): FavoritesDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "fgfootball_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
