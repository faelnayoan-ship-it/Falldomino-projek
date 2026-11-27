package com.example.data.repository

import com.example.core.LuauAnalyzer
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.LuauProject
import com.example.data.model.ProjectFile
import com.example.data.model.StudioSnapshot
import com.example.data.model.UserProfile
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

class WorkspaceChatRepo(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank()) throw IllegalStateException("UID is blank")
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateSettings(
        displayName: String?,
        username: String,
        preferredModel: String,
        theme: String,
        ttsEnabled: Boolean,
        ttsVoice: String,
        ttsSpeed: Double,
        webSearchEnabled: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanUsername = username.trim()
                .replace(Regex("""[^a-zA-Z0-9_\-]"""), "_")
                .take(40)
            require(cleanUsername.length >= 2) { "Username must be at least 2 valid characters." }
            val safeVoice = com.example.data.model.TtsVoiceOption.fromVoiceName(ttsVoice).voiceName
            val safeSpeed = ttsSpeed.coerceIn(0.5, 2.0)
            val payload = mapOf(
                "displayName" to displayName?.trim()?.take(80),
                "username" to cleanUsername,
                "preferredModel" to preferredModel,
                "theme" to if (theme == "light") "light" else "dark",
                "ttsEnabled" to ttsEnabled,
                "ttsVoice" to safeVoice,
                "ttsSpeed" to safeSpeed,
                "webSearchEnabled" to webSearchEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementDailyUsage(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "dailyUsedCount" to FieldValue.increment(1L),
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

    fun observeChats(uid: String): Flow<List<ChatThread>> = flow {
        val path = "users/$uid/chats"
        emitAll(
            db.collection("users").document(uid).collection("chats")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    fun observeMessages(uid: String, chatId: String): Flow<List<ChatMessage>> = flow {
        val path = "users/$uid/chats/$chatId/messages"
        emitAll(
            db.collection("users").document(uid).collection("chats")
                .document(chatId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    suspend fun createChat(
        title: String,
        presetRole: String,
        model: String,
        projectId: String?
    ): Result<String> {
        var path = "users/unauthenticated/chats"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("chats").document()
            path = ref.path
            val payload = mapOf(
                "uid" to uid,
                "title" to title.trim().ifBlank { "New Luau Session" }.take(120),
                "presetRole" to presetRole,
                "projectId" to projectId?.takeIf { it.isNotBlank() }?.take(128),
                "model" to model.take(64),
                "messageCount" to 0L,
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

    suspend fun renameOrUpdateChat(
        chatId: String,
        title: String? = null,
        presetRole: String? = null,
        projectId: String? = null,
        model: String? = null
    ): Result<Unit> {
        var path = "users/unauthenticated/chats/$chatId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("chats").document(chatId)
            path = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (!title.isNullOrBlank()) updates["title"] = title.trim().take(120)
            if (!presetRole.isNullOrBlank()) updates["presetRole"] = presetRole
            if (!projectId.isNullOrBlank()) updates["projectId"] = projectId.take(128)
            if (!model.isNullOrBlank()) updates["model"] = model.take(64)
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChatTopicSummary(
        chatId: String,
        topicSummary: String
    ): Result<Unit> {
        val cleanSummary = topicSummary.trim().take(4000)
        if (cleanSummary.isBlank()) return Result.success(Unit)
        var path = "users/unauthenticated/chats/$chatId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("chats").document(chatId)
            path = ref.path
            ref.update(
                mapOf(
                    "topicSummary" to cleanSummary,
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

    suspend fun deleteChat(chatId: String): Result<Unit> {
        var path = "users/unauthenticated/chats/$chatId"
        return try {
            val uid = requireUserId()
            val chatRef = db.collection("users").document(uid).collection("chats").document(chatId)
            path = chatRef.path
            val msgs = chatRef.collection("messages").get().await()
            for (doc in msgs.documents) {
                doc.reference.delete().await()
            }
            chatRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        chatId: String,
        role: String,
        content: String,
        model: String?
    ): Result<Unit> {
        var path = "users/unauthenticated/chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            val chatRef = db.collection("users").document(uid).collection("chats").document(chatId)
            val msgRef = chatRef.collection("messages").document()
            path = msgRef.path
            val payload = mapOf(
                "uid" to uid,
                "chatId" to chatId,
                "role" to role,
                "content" to content.take(120000).ifBlank { " " },
                "model" to model?.take(64),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            msgRef.set(payload).await()
            chatRef.update(
                mapOf(
                    "messageCount" to FieldValue.increment(1L),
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

    fun observeStudioSnapshots(uid: String): Flow<List<StudioSnapshot>> = flow {
        val path = "users/$uid/studioSnapshots"
        emitAll(
            db.collection("users").document(uid).collection("studioSnapshots")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(StudioSnapshot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    suspend fun saveStudioSnapshot(
        type: String,
        title: String,
        summary: String,
        model: String?,
        tags: List<String> = emptyList()
    ): Result<Unit> {
        var path = "users/unauthenticated/studioSnapshots"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("studioSnapshots").document()
            path = ref.path
            val payload = mapOf(
                "uid" to uid,
                "type" to type,
                "title" to title.trim().ifBlank { "Studio Snapshot" }.take(120),
                "summary" to summary.trim().take(4000),
                "model" to model?.take(64),
                "tags" to tags.take(8).map { it.take(32) },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeProjects(uid: String): Flow<List<LuauProject>> = flow {
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(LuauProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    fun observeProjectFiles(uid: String, projectId: String): Flow<List<ProjectFile>> = flow {
        val path = "users/$uid/projects/$projectId/files"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .document(projectId).collection("files")
                .orderBy("path", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ProjectFile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    suspend fun createProject(name: String, description: String?): Result<String> {
        var path = "users/unauthenticated/projects"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotBlank()) { "Project name cannot be empty." }
            val ref = db.collection("users").document(uid).collection("projects").document()
            path = ref.path
            val payload = mapOf(
                "uid" to uid,
                "name" to cleanName,
                "description" to description?.trim()?.take(500),
                "fileCount" to 0L,
                "symbolCount" to 0L,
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

    suspend fun addProjectFile(projectId: String, filePath: String, content: String): Result<Unit> {
        var path = "users/unauthenticated/projects/$projectId/files"
        return try {
            val uid = requireUserId()
            val cleanPath = filePath.trim().take(200)
            require(cleanPath.isNotBlank()) { "File path cannot be empty." }
            val trimmedContent = content.take(64000)
            val symbols = LuauAnalyzer.extractSymbols(trimmedContent)
            val projRef = db.collection("users").document(uid).collection("projects").document(projectId)
            val fileRef = projRef.collection("files").document()
            path = fileRef.path
            val payload = mapOf(
                "uid" to uid,
                "projectId" to projectId,
                "path" to cleanPath,
                "content" to trimmedContent,
                "symbolsCount" to symbols.size.toLong(),
                "symbols" to symbols,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            fileRef.set(payload).await()
            projRef.update(
                mapOf(
                    "fileCount" to FieldValue.increment(1L),
                    "symbolCount" to FieldValue.increment(symbols.size.toLong()),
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

    suspend fun saveProjectArchitectureSummary(projectId: String, summary: String): Result<Unit> {
        var path = "users/unauthenticated/projects/$projectId"
        return try {
            val uid = requireUserId()
            val projRef = db.collection("users").document(uid).collection("projects").document(projectId)
            path = projRef.path
            projRef.update(
                mapOf(
                    "architectureSummary" to summary.take(12000),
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

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var path = "users/unauthenticated/projects/$projectId"
        return try {
            val uid = requireUserId()
            val projRef = db.collection("users").document(uid).collection("projects").document(projectId)
            path = projRef.path
            val files = projRef.collection("files").get().await()
            for (doc in files.documents) doc.reference.delete().await()
            projRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
