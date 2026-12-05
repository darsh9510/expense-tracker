package com.darsh.expensetracker.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.BackupCrypto
import com.darsh.expensetracker.core.database.backup.BackupTooNewException
import com.darsh.expensetracker.core.database.backup.DatabaseBackup
import com.darsh.expensetracker.core.database.backup.OpenedBackup
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Settings › Backup (spec 2.14). Passwords live only in memory while the screen is busy with them. */
@HiltViewModel
class BackupViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backup: DatabaseBackup,
) : ViewModel() {

    sealed interface State {
        data object Idle : State
        data object Working : State
        /** A backup opened with its password, waiting for "Replace my data". */
        data class Confirm(val opened: OpenedBackup) : State
        data class Done(val message: String) : State
        data class Failed(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    init { refreshUndo() }

    private fun refreshUndo() = viewModelScope.launch { _canUndo.value = withContext(Dispatchers.IO) { backup.canUndoRestore() } }

    fun dismiss() { _state.value = State.Idle }

    /** Writes a backup locked with [password] to the file the person picked. */
    fun backUp(uri: Uri, password: CharArray) = run("Backup saved. Keep the password safe: without it the backup can't be opened.") {
        val bytes = backup.create(password)
        password.fill(' ')
        context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }
        null
    }

    /** Opens a backup with its password and shows what's in it. Nothing changes yet. */
    fun open(uri: Uri, password: CharArray) = run(null) {
        val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        val opened = try { backup.open(bytes, password) } finally { password.fill(' ') }
        State.Confirm(opened)
    }

    fun restore(opened: OpenedBackup) = run("Restored. Everything from the backup is back.") {
        backup.restore(opened)
        null
    }

    fun undoRestore() = run("Your data from before the restore is back.") {
        backup.undoRestore()
        null
    }

    /** Runs [work] away from the screen's thread, turning known problems into plain messages. */
    private fun run(doneMessage: String?, work: () -> State?) = viewModelScope.launch {
        _state.value = State.Working
        _state.value = try {
            withContext(Dispatchers.IO) { work() } ?: State.Done(doneMessage.orEmpty())
        } catch (_: BackupCrypto.WrongPasswordException) {
            State.Failed("Wrong password. Nothing was changed.")
        } catch (e: BackupCrypto.NotABackupException) {
            State.Failed(e.message.orEmpty())
        } catch (e: BackupTooNewException) {
            State.Failed("This backup is from a newer version of the app. Update the app first.")
        } catch (e: Exception) {
            State.Failed("Something went wrong and nothing was changed. (${e.javaClass.simpleName})")
        }
        refreshUndo()
    }
}
