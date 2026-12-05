package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.FavoritePlayerEntity
import com.example.data.local.FavoriteTeamEntity
import com.example.data.local.FavoriteYouthClubEntity
import com.example.data.local.SavedNewsEntity
import com.example.data.model.AlertScope
import com.example.data.model.AppSettings
import com.example.data.model.NewsArticle
import com.example.data.model.TacticalLineup
import com.example.data.model.TacticalPlayerNode
import com.example.data.model.ThemeMode
import com.example.data.model.TransferItem
import com.example.data.model.TransferStatus
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Aficionado",
    val handle: String = "@fgfootball",
    val defaultLeagueId: String = "esp.1",
    val themeMode: String = ThemeMode.DARK.name,
    val alertScope: String = AlertScope.FAVORITES.name,
    val avatarUri: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudFavoriteTeam(
    @DocumentId val id: String = "",
    val name: String = "",
    val shortName: String = "",
    val logo: String = "",
    val leagueId: String = "esp.1",
    val rfefClub: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudFavoritePlayer(
    @DocumentId val id: String = "",
    val name: String = "",
    val detail: String = "",
    val leagueId: String = "esp.1",
    val photoUrl: String = "",
    val rfefPlayer: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSavedNews(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val dateIso: String = "",
    val imageUrl: String = "",
    val articleUrl: String = "",
    val byline: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudYouthClub(
    @DocumentId val id: String = "",
    val name: String = "",
    val categoryTitle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudLineup(
    @DocumentId val id: String = "",
    val name: String = "",
    val formation: String = "",
    val side: String = "",
    val teamName: String = "",
    val players: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudRumour(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val statusName: String = TransferStatus.RUMOUR.name,
    val source: String = "Comunidad FGFootBall",
    val dateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireAuthorizedUser(expectedUid: String): String {
        val uid = auth.currentUser?.uid
            ?: error("Debes iniciar sesión con Google para sincronizar datos.")
        check(uid == expectedUid) { "El usuario autenticado cambió; operación cancelada." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeUserSettings(userId: String): Flow<AppSettings?> =
        userDoc(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) return@map null
                val doc = snapshot.toObject(
                    CloudUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@map null
                AppSettings(
                    themeMode = ThemeMode.entries.firstOrNull { it.name == doc.themeMode } ?: ThemeMode.DARK,
                    defaultLeagueId = doc.defaultLeagueId.ifBlank { "esp.1" },
                    alertScope = AlertScope.entries.firstOrNull { it.name == doc.alertScope } ?: AlertScope.FAVORITES,
                    userName = doc.displayName.ifBlank { "Aficionado" },
                    userHandle = doc.handle.ifBlank { "@fgfootball" },
                    avatarUri = doc.avatarUri.orEmpty()
                )
            }

    fun observeFavoriteTeams(userId: String): Flow<List<FavoriteTeamEntity>> =
        userDoc(userId).collection("favoriteTeams")
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudFavoriteTeam::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .map {
                        FavoriteTeamEntity(
                            id = it.id,
                            name = it.name,
                            shortName = it.shortName,
                            logo = it.logo,
                            leagueId = it.leagueId,
                            isRfef = it.rfefClub,
                            addedAt = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
            }

    fun observeFavoritePlayers(userId: String): Flow<List<FavoritePlayerEntity>> =
        userDoc(userId).collection("favoritePlayers")
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudFavoritePlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .map {
                        FavoritePlayerEntity(
                            id = it.id,
                            name = it.name,
                            detail = it.detail,
                            leagueId = it.leagueId,
                            photoUrl = it.photoUrl,
                            isRfef = it.rfefPlayer,
                            addedAt = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
            }

    fun observeSavedNews(userId: String): Flow<List<SavedNewsEntity>> =
        userDoc(userId).collection("savedNews")
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudSavedNews::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .map {
                        SavedNewsEntity(
                            id = it.id,
                            title = it.title,
                            description = it.description,
                            dateIso = it.dateIso,
                            imageUrl = it.imageUrl,
                            articleUrl = it.articleUrl,
                            byline = it.byline,
                            savedAt = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
            }

    fun observeYouthClubs(userId: String): Flow<List<FavoriteYouthClubEntity>> =
        userDoc(userId).collection("youthClubs")
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudYouthClub::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .map {
                        FavoriteYouthClubEntity(
                            name = it.name,
                            categoryTitle = it.categoryTitle,
                            addedAt = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
            }

    fun observeLineups(userId: String): Flow<List<TacticalLineup>> =
        userDoc(userId).collection("lineups")
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudLineup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .map { doc ->
                        val nodes = doc.players.map { m ->
                            TacticalPlayerNode(
                                id = m["id"] as? String ?: "",
                                label = m["label"] as? String ?: "",
                                number = m["number"] as? String ?: "",
                                xFraction = (m["xFraction"] as? Number)?.toFloat() ?: 0.5f,
                                yFraction = (m["yFraction"] as? Number)?.toFloat() ?: 0.5f
                            )
                        }
                        TacticalLineup(
                            id = doc.id.hashCode().toLong(),
                            cloudDocId = doc.id,
                            name = doc.name,
                            formation = doc.formation,
                            side = doc.side,
                            teamName = doc.teamName,
                            players = nodes,
                            createdAt = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
            }

    fun observeRumours(userId: String): Flow<List<TransferItem>> =
        userDoc(userId).collection("rumours")
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudRumour::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .map { r ->
                        TransferItem(
                            id = "cloud-${r.id}",
                            title = r.title,
                            description = r.description,
                            status = TransferStatus.entries.firstOrNull { it.name == r.statusName } ?: TransferStatus.RUMOUR,
                            dateIso = r.dateIso,
                            source = r.source,
                            isUserSubmitted = true
                        )
                    }
            }

    suspend fun ensureUserProfile(user: FirebaseUser, fallbackSettings: AppSettings): Result<Unit> =
        try {
            val uid = requireAuthorizedUser(user.uid)
            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            val candidateAvatar = fallbackSettings.avatarUri
                .ifBlank { user.photoUrl?.toString().orEmpty() }
                .trim()
                .takeIf { it.isNotBlank() && !it.startsWith("content://") && it.length <= 24576 }
                .orEmpty()
            if (!snap.exists()) {
                val googleName = user.displayName?.take(60).orEmpty().ifBlank { fallbackSettings.userName }
                val emailPrefix = user.email?.substringBefore("@")?.take(38).orEmpty()
                val handle = if (emailPrefix.isNotBlank()) "@$emailPrefix" else fallbackSettings.userHandle
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to googleName.take(60).ifBlank { "Aficionado" },
                    "handle" to handle.take(40).ifBlank { "@fgfootball" },
                    "defaultLeagueId" to fallbackSettings.defaultLeagueId.take(40).ifBlank { "esp.1" },
                    "themeMode" to fallbackSettings.themeMode.name,
                    "alertScope" to fallbackSettings.alertScope.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (candidateAvatar.isNotBlank()) {
                    payload["avatarUri"] = candidateAvatar
                }
                docRef.set(payload).await()
            } else if (snap.getString("avatarUri").isNullOrBlank() && candidateAvatar.startsWith("data:image/")) {
                docRef.update(
                    mapOf(
                        "avatarUri" to candidateAvatar,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${user.uid}")
            Result.failure(e)
        }

    suspend fun updateProfileFields(
        userId: String,
        updates: Map<String, Any>,
        fallbackSettings: AppSettings = AppSettings()
    ): Result<Unit> =
        try {
            val uid = requireAuthorizedUser(userId)
            val safeUpdates = updates.toMutableMap()
            val rawAvatar = safeUpdates["avatarUri"] as? String
            if (rawAvatar != null) {
                val cleanAvatar = rawAvatar.trim()
                if (cleanAvatar.startsWith("content://") || cleanAvatar.length > 24576) {
                    safeUpdates.remove("avatarUri")
                } else {
                    safeUpdates["avatarUri"] = cleanAvatar
                }
            }
            safeUpdates["updatedAt"] = FieldValue.serverTimestamp()
            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val fbUser = auth.currentUser
                val googleName = fbUser?.displayName?.take(60).orEmpty().ifBlank { fallbackSettings.userName }
                val emailPrefix = fbUser?.email?.substringBefore("@")?.take(38).orEmpty()
                val handle = if (emailPrefix.isNotBlank()) "@$emailPrefix" else fallbackSettings.userHandle
                val createPayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to googleName.take(60).ifBlank { "Aficionado" },
                    "handle" to handle.take(40).ifBlank { "@fgfootball" },
                    "defaultLeagueId" to fallbackSettings.defaultLeagueId.take(40).ifBlank { "esp.1" },
                    "themeMode" to fallbackSettings.themeMode.name,
                    "alertScope" to fallbackSettings.alertScope.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                createPayload.putAll(safeUpdates)
                docRef.set(createPayload).await()
            } else {
                docRef.update(safeUpdates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
            Result.failure(e)
        }

    suspend fun setFavoriteTeam(
        userId: String,
        id: String,
        name: String,
        shortName: String,
        logo: String,
        leagueId: String,
        isRfef: Boolean,
        follow: Boolean
    ): Result<Unit> {
        val docId = sanitizeId(id)
        val path = "users/$userId/favoriteTeams/$docId"
        return try {
            val uid = requireAuthorizedUser(userId)
            val ref = userDoc(uid).collection("favoriteTeams").document(docId)
            if (!follow) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "name" to name.take(100).ifBlank { "Club" },
                        "shortName" to shortName.take(60).ifBlank { name.take(60) }.ifBlank { "Club" },
                        "logo" to logo.take(500),
                        "leagueId" to leagueId.take(40).ifBlank { "esp.1" },
                        "rfefClub" to isRfef,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (follow) OperationType.CREATE else OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun setFavoritePlayer(
        userId: String,
        id: String,
        name: String,
        detail: String,
        leagueId: String,
        photoUrl: String,
        isRfef: Boolean,
        follow: Boolean
    ): Result<Unit> {
        val docId = sanitizeId(id)
        val path = "users/$userId/favoritePlayers/$docId"
        return try {
            val uid = requireAuthorizedUser(userId)
            val ref = userDoc(uid).collection("favoritePlayers").document(docId)
            if (!follow) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "name" to name.take(100).ifBlank { "Jugador" },
                        "detail" to detail.take(120),
                        "leagueId" to leagueId.take(40).ifBlank { "esp.1" },
                        "photoUrl" to photoUrl.take(600),
                        "rfefPlayer" to isRfef,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (follow) OperationType.CREATE else OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun setSavedNews(
        userId: String,
        article: NewsArticle,
        save: Boolean
    ): Result<Unit> {
        val docId = sanitizeId(article.id)
        val path = "users/$userId/savedNews/$docId"
        return try {
            val uid = requireAuthorizedUser(userId)
            val ref = userDoc(uid).collection("savedNews").document(docId)
            if (!save) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "title" to article.title.take(300).ifBlank { "Noticia" },
                        "description" to article.description.take(1500),
                        "dateIso" to article.dateIso.take(60),
                        "imageUrl" to article.imageUrl.take(600),
                        "articleUrl" to article.articleUrl.take(600),
                        "byline" to article.byline.take(120),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (save) OperationType.CREATE else OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun setYouthClub(
        userId: String,
        name: String,
        categoryTitle: String,
        follow: Boolean
    ): Result<Unit> {
        val docId = sanitizeId(name)
        val path = "users/$userId/youthClubs/$docId"
        return try {
            val uid = requireAuthorizedUser(userId)
            val ref = userDoc(uid).collection("youthClubs").document(docId)
            if (!follow) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "name" to name.take(120).ifBlank { "Club Base" },
                        "categoryTitle" to categoryTitle.take(120).ifBlank { "RFCyLF" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (follow) OperationType.CREATE else OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveLineup(userId: String, lineup: TacticalLineup): Result<Unit> {
        val docId = sanitizeId(lineup.cloudDocId.ifBlank { "lineup_${System.currentTimeMillis()}" })
        val path = "users/$userId/lineups/$docId"
        return try {
            val uid = requireAuthorizedUser(userId)
            val playerMaps = lineup.players.take(25).map { p ->
                mapOf(
                    "id" to p.id,
                    "label" to p.label,
                    "number" to p.number,
                    "xFraction" to p.xFraction.toDouble(),
                    "yFraction" to p.yFraction.toDouble()
                )
            }
            userDoc(uid).collection("lineups").document(docId).set(
                mapOf(
                    "name" to lineup.name.take(100).ifBlank { "Pizarra táctica" },
                    "formation" to lineup.formation.take(20).ifBlank { "4-3-3" },
                    "side" to lineup.side.take(30).ifBlank { "Local" },
                    "teamName" to lineup.teamName.take(100),
                    "players" to playerMaps,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLineup(userId: String, docId: String): Result<Unit> {
        val safeId = sanitizeId(docId)
        val path = "users/$userId/lineups/$safeId"
        return try {
            val uid = requireAuthorizedUser(userId)
            userDoc(uid).collection("lineups").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addRumour(
        userId: String,
        title: String,
        description: String,
        status: TransferStatus,
        dateIso: String
    ): Result<Unit> {
        val docId = "rumour_${System.currentTimeMillis()}"
        val path = "users/$userId/rumours/$docId"
        return try {
            val uid = requireAuthorizedUser(userId)
            userDoc(uid).collection("rumours").document(docId).set(
                mapOf(
                    "title" to title.trim().take(200),
                    "description" to description.trim().take(1500),
                    "statusName" to status.name,
                    "source" to "Comunidad FGFootBall",
                    "dateIso" to dateIso.take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRumour(userId: String, id: String): Result<Unit> {
        val docId = sanitizeId(id.removePrefix("cloud-"))
        val path = "users/$userId/rumours/$docId"
        return try {
            val uid = requireAuthorizedUser(userId)
            userDoc(uid).collection("rumours").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        fun sanitizeId(raw: String): String {
            val cleaned = raw.trim()
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .take(120)
            return if (cleaned.isNotBlank()) cleaned else "doc_${raw.hashCode().toUInt()}"
        }
    }
}
