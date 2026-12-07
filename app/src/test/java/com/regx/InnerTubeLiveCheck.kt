package com.regx

import com.regx.source.youtube.InnerTube
import com.regx.source.youtube.InnerTubeParser
import com.regx.source.youtube.YouTubeParsing
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.Locale

/**
 * Checks the InnerTube parser against the real YouTube Music, signed out (home, a public
 * playlist, an album). Skipped unless REGX_LIVE=1. Signed-in pages use the same renderers.
 */
class InnerTubeLiveCheck {
    @Test fun homePlaylistAndAlbum() = runBlocking {
        assumeTrue(System.getenv("REGX_LIVE") == "1")
        val it = InnerTube(OkHttpClient(), { null }, Locale.US)
        println("client version ${InnerTube.CLIENT_VERSION}")

        val home = it.home()
        home.forEach { s -> println("shelf '${s.title}': ${s.items.size} — " + s.items.take(3).joinToString { i -> "${i.kind}:${i.title}/${i.artist}" }) }
        assertTrue("home shelves", home.isNotEmpty())

        val songs = home.flatMap { it.items }.mapNotNull { it.toTrack() }
        println("home songs: ${songs.size}, e.g. " + songs.take(3).joinToString { "${it.title} — ${it.artist} ${it.artworkUri}" })
        assertTrue("home has songs", songs.isNotEmpty())

        val lists = home.flatMap { it.items }.mapNotNull { it.toAlbum() }
        println("home albums/playlists: " + lists.take(5).joinToString { "${it.title} — ${it.artist} ${it.id}" })

        // A public YouTube Music playlist and an album page.
        val playlistUrl = lists.firstOrNull { it.id.contains("list=") }?.id
        if (playlistUrl != null) {
            val p = it.playlist(YouTubeParsing.playlistId(playlistUrl)!!, max = 150)
            println("playlist '${p.album.title}' by ${p.album.artist}: ${p.tracks.size} tracks, first=${p.tracks.firstOrNull()?.let { t -> "${t.title} — ${t.artist} ${t.durationMs / 1000}s" }} art=${p.album.artworkUri}")
            assertTrue("playlist tracks", p.tracks.isNotEmpty())
        }
        val search = it.call("search", kotlinx.serialization.json.buildJsonObject { put("query", kotlinx.serialization.json.JsonPrimitive("daft punk discovery")) }, auth = false)
        val album = InnerTubeParser.items(search).firstOrNull { i -> i.kind == InnerTubeParser.Kind.ALBUM && i.browseId != null }
        println("album item: $album")
        if (album != null) {
            val a = it.playlist(album.browseId!!)
            println("album '${a.album.title}' by ${a.album.artist} (${a.album.year}): ${a.tracks.size} tracks, first=${a.tracks.firstOrNull()?.let { t -> "${t.title} — ${t.artist} ${t.durationMs / 1000}s ${t.albumId}" }}")
            assertTrue("album tracks", a.tracks.isNotEmpty())
        }
        val big = it.playlist("RDCLAK5uy_kmPRjHDECIcuVwnKsx2Ng7fyNgFKWNJFs", max = 300)
        println("big playlist '${big.album.title}': ${big.tracks.size}")
    }

    @Test fun artistPage() = runBlocking {
        assumeTrue(System.getenv("REGX_LIVE") == "1")
        val it = InnerTube(OkHttpClient(), { null }, Locale.US)
        for (name in listOf("Daft Punk", "Lena Chamamyan", "Daft Punk - Topic")) {
            val id = it.findArtist(name)
            println("artist '$name' -> $id")
            assertNotNull(id)
            val page = it.artist(id!!)
            println("  ${page.name} art=${page.thumbnail != null} desc=${page.description?.take(40)}")
            page.shelves.forEach { s -> println("  shelf '${s.title}': ${s.items.size} — " + s.items.take(3).joinToString { i -> "${i.kind}:${i.title}" }) }
            assertTrue(page.shelves.any { s -> s.items.any { i -> i.videoId != null } })
        }
    }
}
