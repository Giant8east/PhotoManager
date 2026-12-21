/** 本地与远端共用的搜索下拉建议列表：搜索记录在前（纯文本，长按删除），Tag 补全在后（单行语法 + 相册数），高度随剩余空间自适应并带滚动条。 */
package com.giant8east.photomanager.pages.common

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.giant8east.photomanager.data.search.SearchQueryParser
import com.giant8east.photomanager.ui.theme.appColors

/** 搜索下拉框混合条目：搜索历史在前，Tag 自动补全在后（对齐 EhViewer `SearchBar`）。 */
sealed interface SearchSuggestion {
    data class History(val query: String) : SearchSuggestion
    data class Tag(
        val namespace: String,
        val value: String,
        val albumCount: Int
    ) : SearchSuggestion
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchSuggestionsDropdown(
    suggestions: List<SearchSuggestion>,
    onHistoryClick: (String) -> Unit,
    onHistoryLongClick: (String) -> Unit,
    onTagClick: (SearchSuggestion.Tag) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val dividerColor = MaterialTheme.colorScheme.outlineVariant
    val listState = rememberLazyListState()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp),
        color = appColors.cardBackground,
        tonalElevation = 0.dp,
        shadowElevation = 2.dp
    ) {
        Column(Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = dividerColor)
            // 对齐 EhViewer widget_search_bar.xml：不写死 maxHeight，由外层容器与键盘可用高度自然约束
            AppLazyColumnScrollbar(state = listState) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(
                        items = suggestions,
                        key = { _, item ->
                            when (item) {
                                is SearchSuggestion.History -> "h:${item.query}"
                                is SearchSuggestion.Tag -> "t:${item.namespace}:${item.value}"
                            }
                        }
                    ) { index, item ->
                        if (index > 0) {
                            HorizontalDivider(thickness = 1.dp, color = dividerColor)
                        }
                        when (item) {
                            is SearchSuggestion.History -> Text(
                                text = item.query,
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = { onHistoryClick(item.query) },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onHistoryLongClick(item.query)
                                        }
                                    )
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            )

                            is SearchSuggestion.Tag -> Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onTagClick(item) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = SearchQueryParser.formatTagToken(item.namespace, item.value),
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (item.albumCount > 0) {
                                    Text(
                                        text = item.albumCount.toString(),
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
