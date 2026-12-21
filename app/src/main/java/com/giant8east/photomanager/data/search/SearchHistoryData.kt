/** 搜索历史持久化：使用本地 JSON DataStore 独立保存本地与远端最近搜索记录，不写入共享宿主也不升级 Room。 */
package com.giant8east.photomanager.data.search

import android.annotation.SuppressLint
import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class SearchHistoryScope {
    LOCAL,
    REMOTE
}

@SuppressLint("UnsafeOptInUsageError")
@Serializable
data class SearchHistoryState(
    val local: List<String> = emptyList(),
    val remote: List<String> = emptyList()
)

/** 纯 Kotlin 历史记录规则，供 DataStore 更新与单元测试复用。 */
object SearchHistoryRules {
    const val MAX_HISTORY = 100

    fun add(history: List<String>, rawQuery: String, maxSize: Int = MAX_HISTORY): List<String> {
        val query = rawQuery.trim()
        if (query.isEmpty()) return history
        val result = ArrayList<String>(minOf(history.size + 1, maxSize))
        result += query
        for (item in history) {
            if (item != query) {
                result += item
                if (result.size >= maxSize) break
            }
        }
        return result
    }

    fun remove(history: List<String>, query: String): List<String> =
        history.filter { it != query }

    /**
     * 空输入时返回全部历史；有输入时按「前缀优先、包含其次」过滤，
     * 并排除与当前输入完全相等（忽略大小写）的项。
     */
    fun filter(history: List<String>, rawInput: String): List<String> {
        val needle = rawInput.trim().lowercase()
        if (needle.isEmpty()) return history
        val prefixMatches = mutableListOf<String>()
        val containsMatches = mutableListOf<String>()
        for (item in history) {
            val lower = item.lowercase()
            if (lower == needle) continue
            when {
                lower.startsWith(needle) -> prefixMatches += item
                lower.contains(needle) -> containsMatches += item
            }
        }
        return prefixMatches + containsMatches
    }
}

private object SearchHistorySerializer : Serializer<SearchHistoryState> {
    override val defaultValue = SearchHistoryState()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override suspend fun readFrom(input: InputStream): SearchHistoryState = try {
        json.decodeFromString<SearchHistoryState>(input.readBytes().toString(Charsets.UTF_8))
    } catch (error: SerializationException) {
        throw CorruptionException("Invalid search history format", error)
    }

    override suspend fun writeTo(t: SearchHistoryState, output: OutputStream) {
        withContext(Dispatchers.IO) {
            output.write(json.encodeToString(t).toByteArray(Charsets.UTF_8))
        }
    }
}

private val Context.searchHistoryStore by dataStore(
    fileName = "search_history.json",
    serializer = SearchHistorySerializer,
    corruptionHandler = ReplaceFileCorruptionHandler { SearchHistoryState() }
)

@Singleton
class SearchHistoryData @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun observeHistory(scope: SearchHistoryScope): Flow<List<String>> =
        context.searchHistoryStore.data.map { state ->
            when (scope) {
                SearchHistoryScope.LOCAL -> state.local
                SearchHistoryScope.REMOTE -> state.remote
            }
        }

    suspend fun addQuery(scope: SearchHistoryScope, rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return
        context.searchHistoryStore.updateData { state ->
            when (scope) {
                SearchHistoryScope.LOCAL -> state.copy(local = SearchHistoryRules.add(state.local, trimmed))
                SearchHistoryScope.REMOTE -> state.copy(remote = SearchHistoryRules.add(state.remote, trimmed))
            }
        }
    }

    suspend fun removeQuery(scope: SearchHistoryScope, query: String) {
        context.searchHistoryStore.updateData { state ->
            when (scope) {
                SearchHistoryScope.LOCAL -> state.copy(local = SearchHistoryRules.remove(state.local, query))
                SearchHistoryScope.REMOTE -> state.copy(remote = SearchHistoryRules.remove(state.remote, query))
            }
        }
    }
}
