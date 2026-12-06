package com.regx.source.archive

import com.regx.model.Album
import com.regx.model.AlbumDetail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** Home "From the Archive" shelves: a collection filter each. */
enum class ArchiveShelf(val label: String, val filter: String) {
    LIVE("Live music", "collection:etree"),
    NETLABELS("Netlabels", "collection:netlabels"),
    RPM78("78 rpm", "collection:78rpm"),
    COMMUNITY("Community audio", "collection:opensource_audio AND subject:music"),
}

class ArchiveApi(private val http: OkHttpClient) {

    suspend fun search(query: String, page: Int = 1, rows: Int = 40): List<Album> {
        if (ArchiveParser.sanitizeQuery(query).isEmpty()) return emptyList()
        return advancedSearch(ArchiveParser.searchQuery(query), page, rows)
    }

    suspend fun shelf(shelf: ArchiveShelf, rows: Int = 20): List<Album> =
        advancedSearch("${shelf.filter} AND mediatype:audio", 1, rows)

    suspend fun item(identifier: String, quality: ArchiveParser.Quality): AlbumDetail {
        val body = get("${ArchiveParser.BASE}/metadata/$identifier")
        return withContext(Dispatchers.Default) { ArchiveParser.parseMetadata(identifier, body, quality) }
    }

    private suspend fun advancedSearch(q: String, page: Int, rows: Int): List<Album> {
        val url = "${ArchiveParser.BASE}/advancedsearch.php".toHttpUrl().newBuilder()
            .addQueryParameter("q", q)
            .apply { listOf("identifier", "title", "creator", "year", "downloads").forEach { addQueryParameter("fl[]", it) } }
            .addQueryParameter("sort[]", "downloads desc")
            .addQueryParameter("rows", rows.toString())
            .addQueryParameter("page", page.toString())
            .addQueryParameter("output", "json")
            .build()
        val body = get(url.toString())
        return withContext(Dispatchers.Default) { ArchiveParser.parseSearch(body) }
    }

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("archive.org answered ${resp.code}")
            resp.body.string()
        }
    }
}
