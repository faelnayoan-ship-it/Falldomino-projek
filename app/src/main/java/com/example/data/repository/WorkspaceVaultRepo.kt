package com.example.data.repository

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.CodeRepository
import com.example.data.model.RepoFile
import com.example.data.model.RepoFileVersion
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class WorkspaceVaultRepo(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeMyRepositories(uid: String): Flow<List<CodeRepository>> = flow {
        val path = "repositories"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerUid", uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(CodeRepository::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePublicRepositories(uid: String): Flow<List<CodeRepository>> = flow {
        val path = "repositories"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .orderBy("starsCount", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(CodeRepository::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRepoFiles(repoId: String, uid: String): Flow<List<RepoFile>> = flow {
        val path = "repositories/$repoId/files"
        emitAll(
            db.collection("repositories").document(repoId).collection("files")
                .orderBy("path", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(RepoFile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFileVersions(repoId: String, fileId: String, uid: String): Flow<List<RepoFileVersion>> = flow {
        val path = "repositories/$repoId/files/$fileId/versions"
        emitAll(
            db.collection("repositories").document(repoId)
                .collection("files").document(fileId)
                .collection("versions")
                .orderBy("version", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(RepoFileVersion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRepository(
        ownerUsername: String,
        name: String,
        description: String?,
        category: String,
        visibility: String
    ): Result<String> {
        var path = "repositories"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotBlank()) { "Repository name cannot be empty." }
            val slug = cleanName.lowercase()
                .replace(Regex("""[^a-z0-9]+"""), "-")
                .trim('-')
                .ifBlank { "repo-${System.currentTimeMillis() % 10000}" }
                .take(80)
            val ref = db.collection("repositories").document()
            path = ref.path
            val payload = mapOf(
                "ownerUid" to uid,
                "ownerUsername" to ownerUsername.take(40).ifBlank { "developer" },
                "name" to cleanName,
                "slug" to slug,
                "description" to description?.trim()?.take(500),
                "category" to category,
                "visibility" to if (visibility == "public") "public" else "private",
                "starsCount" to 0L,
                "forksCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleVisibility(repo: CodeRepository): Result<Unit> {
        val nextVisibility = if (repo.visibility == "public") "private" else "public"
        val path = "repositories/${repo.id}"
        return try {
            requireUserId()
            val repoRef = db.collection("repositories").document(repo.id)
            repoRef.update(
                mapOf(
                    "visibility" to nextVisibility,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val files = repoRef.collection("files").get().await()
            for (fileDoc in files.documents) {
                fileDoc.reference.update(
                    mapOf("visibility" to nextVisibility, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun generateShareToken(repoId: String): Result<String> {
        val path = "repositories/$repoId"
        return try {
            requireUserId()
            val token = "nx_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("repositories").document(repoId).update(
                mapOf(
                    "shareToken" to token,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addRepoFile(
        repo: CodeRepository,
        filePath: String,
        content: String
    ): Result<String> {
        var path = "repositories/${repo.id}/files"
        return try {
            val uid = requireUserId()
            val cleanPath = filePath.trim().take(200)
            require(cleanPath.isNotBlank()) { "File path cannot be empty." }
            val cleanContent = content.take(64000)
            val fileRef = db.collection("repositories").document(repo.id).collection("files").document()
            path = fileRef.path
            val filePayload = mapOf(
                "ownerUid" to uid,
                "visibility" to repo.visibility,
                "repoId" to repo.id,
                "path" to cleanPath,
                "content" to cleanContent,
                "version" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            fileRef.set(filePayload).await()
            val verRef = fileRef.collection("versions").document()
            verRef.set(
                mapOf(
                    "ownerUid" to uid,
                    "visibility" to repo.visibility,
                    "repoId" to repo.id,
                    "fileId" to fileRef.id,
                    "path" to cleanPath,
                    "content" to cleanContent,
                    "version" to 1L,
                    "commitMessage" to "Initial script creation",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(fileRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveRepoFileRevision(
        file: RepoFile,
        newContent: String,
        commitMessage: String
    ): Result<Unit> {
        val path = "repositories/${file.repoId}/files/${file.id}"
        return try {
            val uid = requireUserId()
            val nextVersion = file.version + 1L
            val cleanContent = newContent.take(64000)
            val fileRef = db.collection("repositories").document(file.repoId)
                .collection("files").document(file.id)
            fileRef.update(
                mapOf(
                    "content" to cleanContent,
                    "version" to nextVersion,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            fileRef.collection("versions").document().set(
                mapOf(
                    "ownerUid" to uid,
                    "visibility" to file.visibility,
                    "repoId" to file.repoId,
                    "fileId" to file.id,
                    "path" to file.path,
                    "content" to cleanContent,
                    "version" to nextVersion,
                    "commitMessage" to commitMessage.trim().ifBlank { "Updated ${file.path}" }.take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun starPublicRepository(repoId: String): Result<Unit> {
        val path = "repositories/$repoId"
        return try {
            requireUserId()
            db.collection("repositories").document(repoId).update(
                mapOf(
                    "starsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun forkPublicRepository(
        sourceRepo: CodeRepository,
        myUsername: String
    ): Result<String> {
        val path = "repositories/${sourceRepo.id}"
        return try {
            val uid = requireUserId()
            val createdId = createRepository(
                ownerUsername = myUsername,
                name = "${sourceRepo.name} Fork",
                description = sourceRepo.description,
                category = sourceRepo.category,
                visibility = "private"
            ).getOrThrow()

            val sourceFiles = db.collection("repositories").document(sourceRepo.id)
                .collection("files").get().await()
                .toObjects(RepoFile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            val forkedRepo = CodeRepository(id = createdId, ownerUid = uid, visibility = "private")
            for (f in sourceFiles) {
                addRepoFile(forkedRepo, f.path, f.content)
            }
            if (sourceRepo.visibility == "public") {
                db.collection("repositories").document(sourceRepo.id).update(
                    mapOf(
                        "forksCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(createdId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRepository(repoId: String): Result<Unit> {
        val path = "repositories/$repoId"
        return try {
            requireUserId()
            val repoRef = db.collection("repositories").document(repoId)
            val files = repoRef.collection("files").get().await()
            for (f in files.documents) f.reference.delete().await()
            repoRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
