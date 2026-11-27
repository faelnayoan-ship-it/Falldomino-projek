package com.example.core

import android.content.Context
import com.example.R
import com.example.data.repository.AiStudioRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.WorkspaceAdminRepo
import com.example.data.repository.WorkspaceChatRepo
import com.example.data.repository.WorkspaceVaultRepo
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(
            appContext.getString(R.string.firestore_database_id)
        )
    }

    val authRepo: AuthRepository by lazy { AuthRepository(firestore) }
    val chatRepo: WorkspaceChatRepo by lazy { WorkspaceChatRepo(firestore) }
    val vaultRepo: WorkspaceVaultRepo by lazy { WorkspaceVaultRepo(firestore) }
    val adminRepo: WorkspaceAdminRepo by lazy { WorkspaceAdminRepo(firestore) }
    val aiRepo: AiStudioRepository by lazy { AiStudioRepository() }
    val ttsPlayer: GeminiTtsPlayer by lazy { GeminiTtsPlayer(appContext) }
}
