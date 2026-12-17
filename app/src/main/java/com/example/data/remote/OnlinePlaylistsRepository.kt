package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.model.AudioTrack
import com.example.model.PublicPlaylist
import com.example.model.PublicPlaylistTrack
import com.example.model.UserPlaylist
import com.example.model.sanitizeFirestoreId
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OnlinePlaylistsRepository(context: Context) {
    private val appContext = context.applicationContext

    private val db: FirebaseFirestore? by lazy {
        runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            val databaseId = appContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(databaseId)
        }.getOrNull()
    }

    private val auth: FirebaseAuth? by lazy {
        runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            FirebaseAuth.getInstance()
        }.getOrNull()
    }

    private fun requireUserId(): String {
        return auth?.currentUser?.uid
            ?: throw IllegalStateException("Faça login com o Google para sincronizar ou publicar playlists online.")
    }

    private fun requireDb(): FirebaseFirestore {
        return db ?: throw IllegalStateException("Serviço de playlists online indisponível.")
    }

    fun observePublicPlaylists(): Flow<List<PublicPlaylist>> = flow {
        val firestore = db
        if (firestore == null) {
            emit(emptyList())
            return@flow
        }
        val path = COLLECTION_PUBLIC_PLAYLISTS
        emitAll(
            firestore.collection(path)
                .whereEqualTo("visibility", "public")
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PublicPlaylist::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchPublicPlaylistTracks(playlistId: String): Result<List<AudioTrack>> {
        val path = "$COLLECTION_PUBLIC_PLAYLISTS/$playlistId/$SUBCOLLECTION_TRACKS"
        return try {
            val firestore = requireDb()
            val snapshot = firestore.collection(COLLECTION_PUBLIC_PLAYLISTS)
                .document(playlistId)
                .collection(SUBCOLLECTION_TRACKS)
                .whereEqualTo("visibility", "public")
                .get()
                .await()
            val tracks = snapshot.toObjects(
                PublicPlaylistTrack::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
                .sortedBy { it.position }
                .map { it.toAudioTrack() }
            Result.success(tracks)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun publishPlaylistOnline(
        localPlaylist: UserPlaylist,
        tracks: List<AudioTrack>,
        genre: String = "Mix"
    ): Result<String> {
        var currentPath = COLLECTION_PUBLIC_PLAYLISTS
        return try {
            val uid = requireUserId()
            val firestore = requireDb()
            val cleanName = localPlaylist.name.trim().take(80)
            require(cleanName.isNotBlank()) { "O nome da playlist não pode ficar vazio." }

            val remoteTracks = tracks.filter { it.audioUrl.startsWith("http", ignoreCase = true) }
            require(remoteTracks.isNotEmpty()) {
                "Adicione pelo menos 1 faixa online (não apenas arquivo local) para publicar a playlist."
            }

            val docId = localPlaylist.cloudId.takeIf { it.isNotBlank() }
                ?: sanitizeFirestoreId("pl_${uid.take(8)}_${localPlaylist.id}")
            val playlistRef = firestore.collection(COLLECTION_PUBLIC_PLAYLISTS).document(docId)
            currentPath = playlistRef.path

            val ownerName = auth?.currentUser?.displayName?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.take(80)
                ?: "Criador Spotycraft"

            val coverUrl = localPlaylist.coverUrl
                .takeIf { it.startsWith("http", ignoreCase = true) }
                ?: remoteTracks.firstOrNull { it.artworkUrl.startsWith("http", ignoreCase = true) }?.artworkUrl.orEmpty()

            val existingSnap = playlistRef.get().await()
            if (existingSnap.exists()) {
                playlistRef.update(
                    mapOf(
                        "name" to cleanName,
                        "description" to localPlaylist.description.trim().take(250),
                        "coverUrl" to coverUrl.take(600),
                        "genre" to genre.trim().ifBlank { "Mix" }.take(60),
                        "trackCount" to remoteTracks.size.toLong(),
                        "visibility" to "public",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                playlistRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "ownerName" to ownerName,
                        "name" to cleanName,
                        "description" to localPlaylist.description.trim().take(250),
                        "coverUrl" to coverUrl.take(600),
                        "genre" to genre.trim().ifBlank { "Mix" }.take(60),
                        "trackCount" to remoteTracks.size.toLong(),
                        "visibility" to "public",
                        "likesCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Also sync personal copy under /users/{uid}/playlists/{docId}
            val userPlaylistRef = firestore.collection("users")
                .document(uid)
                .collection("playlists")
                .document(docId)
            val userSnap = userPlaylistRef.get().await()
            if (userSnap.exists()) {
                userPlaylistRef.update(
                    mapOf(
                        "name" to cleanName,
                        "description" to localPlaylist.description.trim().take(250),
                        "coverUrl" to coverUrl.take(600),
                        "trackCount" to remoteTracks.size.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userPlaylistRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "description" to localPlaylist.description.trim().take(250),
                        "coverUrl" to coverUrl.take(600),
                        "trackCount" to remoteTracks.size.toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            remoteTracks.forEachIndexed { idx, track ->
                val trackDocId = sanitizeFirestoreId(track.id)
                val pubTrackRef = playlistRef.collection(SUBCOLLECTION_TRACKS).document(trackDocId)
                currentPath = pubTrackRef.path
                pubTrackRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "playlistId" to docId,
                        "visibility" to "public",
                        "trackId" to track.id.take(128),
                        "title" to track.title.trim().take(200).ifBlank { "Sem título" },
                        "artist" to track.artist.trim().take(150).ifBlank { "Artista" },
                        "album" to track.album.trim().take(150),
                        "artworkUrl" to track.artworkUrl.trim().take(600),
                        "audioUrl" to track.audioUrl.trim().take(1000),
                        "durationMs" to track.durationMs.coerceIn(0L, 86_400_000L),
                        "sourceType" to track.sourceType.name,
                        "genre" to track.genre.trim().take(80),
                        "position" to idx.toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun likePublicPlaylist(playlistId: String): Result<Unit> {
        val currentUser = auth?.currentUser ?: return Result.success(Unit)
        val firestore = db ?: return Result.success(Unit)
        if (currentUser.uid.isBlank() || playlistId.isBlank()) return Result.success(Unit)
        val path = "$COLLECTION_PUBLIC_PLAYLISTS/$playlistId"
        return try {
            firestore.collection(COLLECTION_PUBLIC_PLAYLISTS)
                .document(playlistId)
                .update(
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePublicPlaylist(playlistId: String): Result<Unit> {
        val path = "$COLLECTION_PUBLIC_PLAYLISTS/$playlistId"
        return try {
            requireUserId()
            val firestore = requireDb()
            firestore.collection(COLLECTION_PUBLIC_PLAYLISTS)
                .document(playlistId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_PUBLIC_PLAYLISTS = "public_playlists"
        const val SUBCOLLECTION_TRACKS = "tracks"
    }
}
