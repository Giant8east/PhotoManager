package com.giant8east.photomanager.lan.server

import com.giant8east.photomanager.lan.protocol.DeviceInfoDto
import com.giant8east.photomanager.lan.protocol.LanAlbumDto
import com.giant8east.photomanager.lan.protocol.LanAlbumListDto
import com.giant8east.photomanager.lan.protocol.LanGroupListDto
import com.giant8east.photomanager.lan.protocol.LanPhotoDto
import com.giant8east.photomanager.lan.protocol.LanTagDto
import com.giant8east.photomanager.lan.protocol.TOKEN_HEADER
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanTagAndCompatibilityTest {

    @Test
    fun lanAlbumDto_deserializesLegacyJsonWithoutDisplayTitleOrTags() {
        val json = Json { ignoreUnknownKeys = true }
        val legacyJson = """
            {
              "id": 42,
              "name": "3858318-[Author] Legacy Title",
              "photoCount": 12,
              "sizeBytes": 1024,
              "groupId": null,
              "coverUrl": "/v1/albums/42/cover",
              "modifiedAt": "2026-12-20T00:00:00Z"
            }
        """.trimIndent()
        val dto = json.decodeFromString<LanAlbumDto>(legacyJson)
        assertEquals(42L, dto.id)
        assertEquals("", dto.displayTitle)
        assertTrue(dto.tags.isEmpty())
    }

    @Test
    fun tagsSuggestRoute_requiresAuthAndForwardsParameters() = testApplication {
        val tokens = LanTokenStore()
        val validToken = tokens.issue("guest-1")
        var capturedQuery = ""
        var capturedNamespace: String? = "unset"
        var capturedLimit = -1

        val fakeSource = object : ShareDataSource {
            override suspend fun albums(request: AlbumListRequest): LanAlbumListDto =
                error("not used")

            override suspend fun groups(): LanGroupListDto =
                error("not used")

            override suspend fun photos(albumId: Long): List<LanPhotoDto> =
                error("not used")

            override suspend fun tagSuggestions(
                query: String,
                namespace: String?,
                limit: Int
            ): List<LanTagDto> {
                capturedQuery = query
                capturedNamespace = namespace
                capturedLimit = limit
                return listOf(LanTagDto(namespace = "author", value = "TifaArt", albumCount = 14))
            }

            override suspend fun mediaFile(photoId: Long): MediaFile? = null
            override suspend fun albumCoverFile(albumId: Long): File? = null
            override suspend fun mediaPreviewBytes(photoId: Long): ByteArray? = null
        }

        val whitelist = object : WhitelistStore {
            override fun observeTrusted(): Flow<List<LanTrustedDevice>> = emptyFlow()
            override suspend fun contains(deviceId: String): Boolean = false
            override suspend fun add(deviceId: String, name: String) = Unit
            override suspend fun touch(deviceId: String, name: String, now: Long) = Unit
            override suspend fun remove(deviceId: String) = Unit
        }
        val pairing = LanPairing(tokens = tokens, whitelist = whitelist)

        application {
            lanModule(
                tokens = tokens,
                pairing = pairing,
                deviceInfo = { DeviceInfoDto("host-1", "Host", "1.0") },
                dataSource = fakeSource
            )
        }

        val unauthorized = client.get("/v1/tags/suggest?q=tif")
        assertEquals(HttpStatusCode.Unauthorized, unauthorized.status)

        val response = client.get("/v1/tags/suggest?q=tif&ns=author&limit=200") {
            header(TOKEN_HEADER, validToken)
        }
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("tif", capturedQuery)
        assertEquals("author", capturedNamespace)
        assertEquals(100, capturedLimit)

        val items = Json.decodeFromString<List<LanTagDto>>(response.bodyAsText())
        assertEquals(listOf(LanTagDto("author", "TifaArt", 14)), items)
    }
}
