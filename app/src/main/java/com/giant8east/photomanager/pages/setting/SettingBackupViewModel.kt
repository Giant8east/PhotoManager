/** 设置页元数据备份 ViewModel：协调 JSON 备份导出与恢复并提示结果。 */
package com.giant8east.photomanager.pages.setting

import android.content.Context
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.giant8east.photomanager.R
import com.giant8east.photomanager.data.backup.MetadataBackupData
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@HiltViewModel
class SettingBackupViewModel @Inject constructor(
    private val backupData: MetadataBackupData,
    @ApplicationContext private val context: Context
) : ViewModel() {
    var isWorking by mutableStateOf(false)
        private set

    fun exportBackup(uri: Uri) {
        if (isWorking) return
        isWorking = true
        viewModelScope.launch {
            try {
                val result = backupData.exportToUri(uri)
                val message = context.getString(
                    R.string.setting_backup_export_success,
                    result.groupCount,
                    result.albumCount
                )
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Failed to export metadata backup", error)
                val message = context.getString(
                    R.string.setting_backup_export_failed,
                    error.message ?: ""
                )
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            } finally {
                isWorking = false
            }
        }
    }

    fun importBackup(uri: Uri) {
        if (isWorking) return
        isWorking = true
        viewModelScope.launch {
            try {
                val result = backupData.importFromUri(uri)
                val message = context.getString(
                    R.string.setting_backup_import_success,
                    result.restoredAlbums,
                    result.createdGroups,
                    result.skippedAlbums
                )
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Failed to import metadata backup", error)
                val message = context.getString(
                    R.string.setting_backup_import_failed,
                    error.message ?: ""
                )
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            } finally {
                isWorking = false
            }
        }
    }

    private companion object {
        const val TAG = "SettingBackupViewModel"
    }
}
