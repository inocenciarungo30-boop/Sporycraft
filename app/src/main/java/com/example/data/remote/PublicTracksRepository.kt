package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.model.PublishedTrack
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

class PublicTracksRepository(context: Context) {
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
            ?: throw IllegalStateException("Faça login com o Google para publicar músicas para o público.")
    }

    private fun requireDb(): FirebaseFirestore {
        return db ?: throw IllegalStateException("Serviço de publicação na nuvem indisponível.")
    }

    fun observePublicTracks(): Flow<List<PublishedTrack>> = flow {
        val firestore = db
        if (firestore == null) {
            emit(emptyList())
            return@flow
        }
        val path = COLLECTION_PUBLIC_TRACKS
        emitAll(
            firestore.collection(path)
                .whereEqualTo("visibility", "public")
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PublishedTrack::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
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

    suspend fun publishTrack(
        title: String,
        artistName: String,
        album: String,
        genre: String,
        description: String,
        audioUrl: String,
        coverUrl: String,
        durationMs: Long
    ): Result<String> {
        var docPath = COLLECTION_PUBLIC_TRACKS
        return try {
            val uid = requireUserId()
            val firestore = requireDb()
            val cleanTitle = title.trim().take(200)
            val cleanArtist = artistName.trim().take(150)
            val cleanAlbum = album.trim().take(150)
            val cleanGenre = genre.trim().ifBlank { "Pop" }.take(60)
            val cleanDesc = description.trim().take(400)
            val cleanAudioUrl = audioUrl.trim().take(1000)
            val cleanCoverUrl = coverUrl.trim().take(600)

            require(cleanTitle.isNotBlank()) { "Informe o título da música." }
            require(cleanArtist.isNotBlank()) { "Informe o nome artístico." }
            require(cleanAudioUrl.matches(Regex("^https?://.*", RegexOption.IGNORE_CASE))) {
                "Informe uma URL HTTPS válida do arquivo de áudio (MP3, M4A, WAV ou OGG)."
            }
            require(cleanCoverUrl.isEmpty() || cleanCoverUrl.matches(Regex("^https?://.*", RegexOption.IGNORE_CASE))) {
                "A URL da capa deve começar com https:// ou ficar em branco."
            }

            val publisherName = auth?.currentUser?.displayName?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.take(80)
                ?: cleanArtist.take(80)

            val docRef = firestore.collection(COLLECTION_PUBLIC_TRACKS).document()
            docPath = docRef.path

            val payload = mapOf(
                "publisherId" to uid,
                "publisherName" to publisherName,
                "title" to cleanTitle,
                "artistName" to cleanArtist,
                "album" to cleanAlbum,
                "genre" to cleanGenre,
                "description" to cleanDesc,
                "audioUrl" to cleanAudioUrl,
                "coverUrl" to cleanCoverUrl,
                "durationMs" to durationMs.coerceIn(0L, 86_400_000L),
                "visibility" to "public",
                "playsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePublishedTrack(
        trackId: String,
        title: String,
        artistName: String,
        album: String,
        genre: String,
        description: String,
        audioUrl: String,
        coverUrl: String,
        durationMs: Long
    ): Result<Unit> {
        var docPath = "$COLLECTION_PUBLIC_TRACKS/$trackId"
        return try {
            requireUserId()
            require(trackId.isNotBlank()) { "ID da faixa inválido." }
            val firestore = requireDb()
            val cleanTitle = title.trim().take(200)
            val cleanArtist = artistName.trim().take(150)
            val cleanAlbum = album.trim().take(150)
            val cleanGenre = genre.trim().ifBlank { "Pop" }.take(60)
            val cleanDesc = description.trim().take(400)
            val cleanAudioUrl = audioUrl.trim().take(1000)
            val cleanCoverUrl = coverUrl.trim().take(600)

            require(cleanTitle.isNotBlank()) { "Informe o título da música." }
            require(cleanArtist.isNotBlank()) { "Informe o nome artístico." }
            require(cleanAudioUrl.matches(Regex("^https?://.*", RegexOption.IGNORE_CASE))) {
                "Informe uma URL HTTPS válida do arquivo de áudio."
            }
            require(cleanCoverUrl.isEmpty() || cleanCoverUrl.matches(Regex("^https?://.*", RegexOption.IGNORE_CASE))) {
                "A URL da capa deve começar com https:// ou ficar em branco."
            }

            val docRef = firestore.collection(COLLECTION_PUBLIC_TRACKS).document(trackId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "artistName" to cleanArtist,
                    "album" to cleanAlbum,
                    "genre" to cleanGenre,
                    "description" to cleanDesc,
                    "audioUrl" to cleanAudioUrl,
                    "coverUrl" to cleanCoverUrl,
                    "durationMs" to durationMs.coerceIn(0L, 86_400_000L),
                    "visibility" to "public",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePublishedTrack(trackId: String): Result<Unit> {
        var docPath = "$COLLECTION_PUBLIC_TRACKS/$trackId"
        return try {
            requireUserId()
            require(trackId.isNotBlank()) { "ID da faixa inválido." }
            val firestore = requireDb()
            val docRef = firestore.collection(COLLECTION_PUBLIC_TRACKS).document(trackId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementPlaysCount(trackId: String): Result<Unit> {
        val currentUser = auth?.currentUser ?: return Result.success(Unit)
        val firestore = db ?: return Result.success(Unit)
        if (currentUser.uid.isBlank() || trackId.isBlank()) return Result.success(Unit)
        val docPath = "$COLLECTION_PUBLIC_TRACKS/$trackId"
        return try {
            firestore.collection(COLLECTION_PUBLIC_TRACKS)
                .document(trackId)
                .update(
                    mapOf(
                        "playsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_PUBLIC_TRACKS = "public_tracks"
    }
}
