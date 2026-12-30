package com.github.musicyou.viewmodels

import com.github.innertube.Innertube
import com.github.innertube.models.NavigationEndpoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ItemsPageMergeTest {
    private fun song(videoId: String) = Innertube.SongItem(
        info = Innertube.Info(
            name = videoId,
            endpoint = NavigationEndpoint.Endpoint.Watch(videoId = videoId)
        ),
        authors = null,
        album = null,
        durationText = null,
        thumbnail = null
    )

    @Test
    fun `a first page is stored as is`() {
        val page = Innertube.ItemsPage(items = listOf(song("a"), song("b")), continuation = "next")

        val merged = mergeItems<Innertube.SongItem>(existing = null, items = page)

        assertEquals(listOf("a", "b"), merged?.items?.map(Innertube.SongItem::key))
        assertEquals("next", merged?.continuation)
    }

    @Test
    fun `a continuation page is appended instead of being dropped`() {
        val existing = Innertube.ItemsPage(items = listOf(song("a"), song("b")), continuation = "next")
        val page = Innertube.ItemsPage(items = listOf(song("c")), continuation = null)

        val merged = mergeItems(existing = existing, items = page)

        assertEquals(listOf("a", "b", "c"), merged?.items?.map(Innertube.SongItem::key))
        assertNull(merged?.continuation)
    }

    @Test
    fun `duplicate items across pages are removed`() {
        val existing = Innertube.ItemsPage(items = listOf(song("a"), song("b")), continuation = "next")
        val page = Innertube.ItemsPage(items = listOf(song("b"), song("c")), continuation = null)

        val merged = mergeItems(existing = existing, items = page)

        assertEquals(listOf("a", "b", "c"), merged?.items?.map(Innertube.SongItem::key))
    }

    @Test
    fun `a null page never crashes and keeps the existing items`() {
        val existing = Innertube.ItemsPage(items = listOf(song("a")), continuation = "next")

        assertSame(existing, mergeItems<Innertube.SongItem>(existing = existing, items = null))
    }

    @Test
    fun `a null merge result clears the page`() {
        assertNull(mergeItems<Innertube.SongItem>(existing = null, items = null))
    }
}
