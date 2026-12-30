package com.github.musicyou.viewmodels

import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import com.github.innertube.Innertube
import com.github.innertube.utils.plus

class ItemsPageViewModel<T : Innertube.Item> : ViewModel() {
    var itemsMap: MutableMap<String, Innertube.ItemsPage<T>?> = mutableStateMapOf()

    fun setItems(
        tag: String,
        items: Innertube.ItemsPage<T>?
    ) {
        itemsMap[tag] = mergeItems(itemsMap[tag], items)
    }
}

/**
 * Merges a freshly loaded page into the page already shown for a tag.
 *
 * The previous implementation computed `itemsMap[tag].plus(items!!)` without assigning the
 * result, so continuation pages were dropped (and a null page crashed instead of keeping the
 * existing items).
 */
internal fun <T : Innertube.Item> mergeItems(
    existing: Innertube.ItemsPage<T>?,
    items: Innertube.ItemsPage<T>?
): Innertube.ItemsPage<T>? = when {
    existing == null -> items
    items == null -> existing
    else -> existing + items
}