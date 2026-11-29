package com.example.sync

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.browser.BrowserTab
import com.example.data.local.AppDatabase
import com.example.data.local.ExportedAudioEntity
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.SavedArticleEntity
import com.example.data.repository.AppSettingsRepository
import com.example.data.repository.WebDavConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

data class WebDavItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val contentLength: Long = 0,
    val lastModified: String = ""
)

data class WebDavTestResult(
    val isSuccess: Boolean,
    val statusCode: Int = 0,
    val responseTimeMs: Long = 0,
    val message: String
)

data class WebDavSyncState(
    val isSyncing: Boolean = false,
    val progress: Float = 0f,
    val currentFileName: String = "",
    val totalFiles: Int = 0,
    val completedFiles: Int = 0,
    val lastSyncMessage: String? = null,
    val lastTestResult: WebDavTestResult? = null
)

class WebDavSyncManager(private val context: Context) {
    private val tag = "WebDavSyncManager"
    private val database = AppDatabase.getInstance(context)
    private val audioDao = database.exportedAudioDao()
    private val historyDao = database.playbackHistoryDao()
    private val savedArticleDao = database.savedArticleDao()
    private val webHistoryDao = database.webHistoryDao()
    private val settingsRepository = AppSettingsRepository.getInstance(context)

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val _syncState = MutableStateFlow(WebDavSyncState())
    val syncState: StateFlow<WebDavSyncState> = _syncState.asStateFlow()

    fun getLocalSubdirectory(subDirName: String): File {
        val baseDir = try {
            val custom = settingsRepository.localAudioDirectory.value
            if (custom.isNotBlank() && File(custom).exists() && File(custom).canWrite()) {
                File(custom)
            } else {
                File(context.filesDir, "tts_data")
            }
        } catch (_: Exception) {
            File(context.filesDir, "tts_data")
        }
        val target = File(baseDir, subDirName.trim().lowercase())
        if (!target.exists()) {
            target.mkdirs()
        }
        return target
    }

    private fun getAuthHeader(config: WebDavConfig): String? {
        if (config.username.isBlank() && config.password.isBlank()) return null
        val credentials = "${config.username}:${config.password}"
        val encoded = Base64.encodeToString(credentials.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return "Basic $encoded"
    }

    private fun getCombinedRemotePath(config: WebDavConfig, subDirectory: String, fileName: String = ""): String {
        val rootPath = config.remoteDirectory.trim().trim('/')
        val sub = subDirectory.trim().trim('/')
        val parts = mutableListOf<String>()
        if (rootPath.isNotEmpty()) parts.add(rootPath)
        if (sub.isNotEmpty()) parts.add(sub)
        if (fileName.isNotEmpty()) parts.add(fileName)
        return parts.joinToString("/")
    }

    fun normalizeUrl(baseUrl: String, remoteDir: String, fileName: String = ""): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val dirSegments = remoteDir.trim().trim('/').split('/').filter { it.isNotEmpty() }
        val encodedDir = dirSegments.joinToString("/") { segment ->
            try {
                URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
            } catch (_: Exception) {
                segment
            }
        }
        val encodedFileName = if (fileName.isNotEmpty()) {
            try {
                URLEncoder.encode(fileName, "UTF-8").replace("+", "%20")
            } catch (_: Exception) {
                fileName
            }
        } else ""

        return buildString {
            append(cleanBase)
            if (encodedDir.isNotEmpty()) {
                append("/").append(encodedDir)
            }
            if (encodedFileName.isNotEmpty()) {
                append("/").append(encodedFileName)
            }
        }
    }

    suspend fun testConnection(config: WebDavConfig): WebDavTestResult = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        try {
            if (config.serverUrl.isBlank()) {
                val res = WebDavTestResult(false, 0, 0, "URL del servidor no configurada")
                _syncState.value = _syncState.value.copy(lastTestResult = res)
                return@withContext res
            }

            val targetUrl = normalizeUrl(config.serverUrl, config.remoteDirectory)
            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .method("PROPFIND", null)
                .header("Depth", "0")

            getAuthHeader(config)?.let {
                reqBuilder.header("Authorization", it)
            }

            var response: Response = client.newCall(reqBuilder.build()).execute()
            val elapsed = System.currentTimeMillis() - startTime

            if (response.code == 405 || response.code == 501) {
                val fallbackReq = Request.Builder()
                    .url(config.serverUrl)
                    .get()
                getAuthHeader(config)?.let { fallbackReq.header("Authorization", it) }
                response = client.newCall(fallbackReq.build()).execute()
            }

            val isSuccess = response.isSuccessful || response.code == 207
            val msg = if (isSuccess) {
                "Conexión exitosa WebDAV (${response.code} en ${elapsed}ms)"
            } else if (response.code == 401) {
                "Error 401: Usuario o contraseña incorrectos"
            } else if (response.code == 404) {
                "El servidor respondió (404). El directorio remoto puede crearse al sincronizar."
            } else {
                "Servidor respondió con código ${response.code} (${response.message})"
            }

            val result = WebDavTestResult(
                isSuccess = isSuccess || response.code == 404,
                statusCode = response.code,
                responseTimeMs = elapsed,
                message = msg
            )
            _syncState.value = _syncState.value.copy(lastTestResult = result)
            result
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - startTime
            val result = WebDavTestResult(
                isSuccess = false,
                statusCode = -1,
                responseTimeMs = elapsed,
                message = "Error de red: ${e.localizedMessage ?: "No se pudo conectar"}"
            )
            _syncState.value = _syncState.value.copy(lastTestResult = result)
            result
        }
    }

    suspend fun ensureRemotePathHierarchy(config: WebDavConfig, subDirectory: String): Boolean = withContext(Dispatchers.IO) {
        val rootPath = config.remoteDirectory.trim().trim('/')
        val sub = subDirectory.trim().trim('/')
        val fullCombined = if (rootPath.isEmpty()) sub else if (sub.isEmpty()) rootPath else "$rootPath/$sub"
        val segments = fullCombined.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) return@withContext true

        var current = ""
        for (seg in segments) {
            current = if (current.isEmpty()) seg else "$current/$seg"
            val dirUrl = normalizeUrl(config.serverUrl, current)
            try {
                val req = Request.Builder()
                    .url(dirUrl)
                    .method("MKCOL", null)
                getAuthHeader(config)?.let { req.header("Authorization", it) }
                val resp = client.newCall(req.build()).execute()
                resp.close()
            } catch (_: Exception) {}
        }
        true
    }

    suspend fun listRemoteFiles(config: WebDavConfig, subDirectory: String): List<WebDavItem> = withContext(Dispatchers.IO) {
        try {
            if (config.serverUrl.isBlank()) return@withContext emptyList()
            val combinedPath = getCombinedRemotePath(config, subDirectory)
            val targetUrl = normalizeUrl(config.serverUrl, combinedPath)
            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .method("PROPFIND", null)
                .header("Depth", "1")
            getAuthHeader(config)?.let { reqBuilder.header("Authorization", it) }
            val response = client.newCall(reqBuilder.build()).execute()
            if (!response.isSuccessful && response.code != 207) {
                return@withContext emptyList()
            }
            val body = response.body?.string() ?: return@withContext emptyList()
            parseWebDavMultistatusXml(body, config.serverUrl, combinedPath)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseWebDavMultistatusXml(xmlContent: String, baseUrl: String, currentRemotePath: String): List<WebDavItem> {
        val list = mutableListOf<WebDavItem>()
        try {
            val factory = DocumentBuilderFactory.newInstance()
            factory.isNamespaceAware = true
            val builder = factory.newDocumentBuilder()
            val doc = builder.parse(ByteArrayInputStream(xmlContent.toByteArray(Charsets.UTF_8)))
            doc.documentElement.normalize()

            val responses = doc.getElementsByTagNameNS("*", "response")
            val cleanBaseUri = URI(baseUrl.trimEnd('/'))
            val cleanCurrentPath = currentRemotePath.trim('/')

            for (i in 0 until responses.length) {
                val respNode = responses.item(i) as? Element ?: continue
                val hrefNodes = respNode.getElementsByTagNameNS("*", "href")
                if (hrefNodes.length == 0) continue
                val rawHref = hrefNodes.item(0).textContent.trim()

                val itemPath = try {
                    val uri = URI(rawHref)
                    val p = uri.path ?: rawHref
                    val basePath = cleanBaseUri.path?.trimEnd('/') ?: ""
                    if (basePath.isNotEmpty() && p.startsWith(basePath)) {
                        p.removePrefix(basePath)
                    } else {
                        p
                    }
                } catch (_: Exception) {
                    rawHref
                }.trim('/')

                val resourceTypeNodes = respNode.getElementsByTagNameNS("*", "resourcetype")
                var isCollection = false
                if (resourceTypeNodes.length > 0) {
                    val resTypeEl = resourceTypeNodes.item(0) as? Element
                    val collectionNodes = resTypeEl?.getElementsByTagNameNS("*", "collection")
                    if (collectionNodes != null && collectionNodes.length > 0) {
                        isCollection = true
                    }
                }

                val displayNameNodes = respNode.getElementsByTagNameNS("*", "displayname")
                val displayName = if (displayNameNodes.length > 0 && displayNameNodes.item(0).textContent.isNotBlank()) {
                    displayNameNodes.item(0).textContent.trim()
                } else {
                    itemPath.substringAfterLast('/').ifBlank { itemPath }
                }

                if (itemPath.equals(cleanCurrentPath, ignoreCase = true) || itemPath.isEmpty()) {
                    continue
                }

                list.add(
                    WebDavItem(
                        name = displayName.ifBlank { itemPath },
                        path = "/$itemPath",
                        isDirectory = isCollection
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(tag, "Error parseando XML WebDAV", e)
        }
        return list.sortedWith(compareByDescending<WebDavItem> { it.isDirectory }.thenBy { it.name.lowercase() })
    }

    suspend fun syncHistorial(config: WebDavConfig): Result<Int> = withContext(Dispatchers.IO) {
        try {
            if (config.serverUrl.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Servidor WebDAV no configurado"))
            }

            ensureRemotePathHierarchy(config, "historial")
            val remotePath = getCombinedRemotePath(config, "historial")
            val targetUrl = normalizeUrl(config.serverUrl, remotePath, "historial.json")

            val localFolder = getLocalSubdirectory("historial")
            val localJsonFile = File(localFolder, "historial.json")

            val getReqBuilder = Request.Builder()
                .url(targetUrl)
                .get()
            getAuthHeader(config)?.let { getReqBuilder.header("Authorization", it) }

            val response = client.newCall(getReqBuilder.build()).execute()
            val remoteItems = mutableListOf<PlaybackHistoryEntity>()

            if (response.isSuccessful && response.body != null) {
                val bodyStr = response.body!!.string()
                try {
                    val root = JSONObject(bodyStr)
                    val arr = root.optJSONArray("history") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        remoteItems.add(
                            PlaybackHistoryEntity(
                                title = item.optString("title", "Reproducción"),
                                text = item.optString("text", ""),
                                source = item.optString("source", "Lector"),
                                timestamp = item.optLong("timestamp", System.currentTimeMillis()),
                                characterCount = item.optInt("characterCount", 0)
                            )
                        )
                    }
                } catch (_: Exception) {}
            }

            val localHistory = historyDao.getAllHistoryDirect()
            val localTextKeys = localHistory.map { it.text.trim() }.toSet()
            for (remote in remoteItems) {
                if (remote.text.trim().isNotEmpty() && remote.text.trim() !in localTextKeys) {
                    historyDao.insertHistory(remote)
                }
            }

            val mergedHistory = historyDao.getAllHistoryDirect()

            val rootJson = JSONObject()
            rootJson.put("version", 1)
            rootJson.put("updatedAt", System.currentTimeMillis())
            val historyArray = JSONArray()
            for (item in mergedHistory) {
                val obj = JSONObject()
                obj.put("title", item.title)
                obj.put("text", item.text)
                obj.put("source", item.source)
                obj.put("timestamp", item.timestamp)
                obj.put("characterCount", item.characterCount)
                historyArray.put(obj)
            }
            rootJson.put("history", historyArray)

            try {
                localJsonFile.writeText(rootJson.toString(2))
            } catch (_: Exception) {}

            val jsonBody = rootJson.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
            val putReqBuilder = Request.Builder()
                .url(targetUrl)
                .put(jsonBody)
            getAuthHeader(config)?.let { putReqBuilder.header("Authorization", it) }

            val putResponse = client.newCall(putReqBuilder.build()).execute()
            putResponse.close()
            Result.success(mergedHistory.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncListas(config: WebDavConfig): Result<Int> = withContext(Dispatchers.IO) {
        try {
            if (config.serverUrl.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Servidor WebDAV no configurado"))
            }

            ensureRemotePathHierarchy(config, "listas")
            val remotePath = getCombinedRemotePath(config, "listas")
            val targetUrl = normalizeUrl(config.serverUrl, remotePath, "listas.json")
            val fallbackUrl = normalizeUrl(config.serverUrl, remotePath, "articulos.json")

            val localFolder = getLocalSubdirectory("listas")
            val localJsonFile = File(localFolder, "listas.json")

            var getReqBuilder = Request.Builder().url(targetUrl).get()
            getAuthHeader(config)?.let { getReqBuilder.header("Authorization", it) }
            var response = client.newCall(getReqBuilder.build()).execute()

            if (!response.isSuccessful || response.body == null) {
                getReqBuilder = Request.Builder().url(fallbackUrl).get()
                getAuthHeader(config)?.let { getReqBuilder.header("Authorization", it) }
                response = client.newCall(getReqBuilder.build()).execute()
            }

            val remoteArticles = mutableListOf<SavedArticleEntity>()
            if (response.isSuccessful && response.body != null) {
                val bodyStr = response.body!!.string()
                try {
                    val root = JSONObject(bodyStr)
                    val arr = root.optJSONArray("articles") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        remoteArticles.add(
                            SavedArticleEntity(
                                title = item.optString("title", "Artículo"),
                                siteName = item.optString("siteName", "Web"),
                                url = item.optString("url", ""),
                                cleanText = item.optString("cleanText", ""),
                                imageUrl = item.optString("imageUrl", ""),
                                dateAdded = item.optLong("dateAdded", System.currentTimeMillis()),
                                isRead = item.optBoolean("isRead", false)
                            )
                        )
                    }
                } catch (_: Exception) {}
            }

            val localArticles = savedArticleDao.getAllArticlesDirect()
            val localUrls = localArticles.map { it.url.trim() }.filter { it.isNotEmpty() }.toSet()
            val localTitles = localArticles.map { it.title.trim() }.toSet()

            for (remote in remoteArticles) {
                val hasMatch = if (remote.url.isNotBlank()) remote.url.trim() in localUrls else remote.title.trim() in localTitles
                if (!hasMatch) {
                    savedArticleDao.insertArticle(remote)
                }
            }

            val mergedArticles = savedArticleDao.getAllArticlesDirect()

            val rootJson = JSONObject()
            rootJson.put("version", 1)
            rootJson.put("updatedAt", System.currentTimeMillis())
            val articlesArray = JSONArray()
            for (art in mergedArticles) {
                val artObj = JSONObject()
                artObj.put("title", art.title)
                artObj.put("siteName", art.siteName)
                artObj.put("url", art.url)
                artObj.put("cleanText", art.cleanText)
                artObj.put("imageUrl", art.imageUrl)
                artObj.put("dateAdded", art.dateAdded)
                artObj.put("isRead", art.isRead)
                articlesArray.put(artObj)
            }
            rootJson.put("articles", articlesArray)

            try {
                localJsonFile.writeText(rootJson.toString(2))
            } catch (_: Exception) {}

            val jsonBody = rootJson.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
            val putReqBuilder = Request.Builder()
                .url(targetUrl)
                .put(jsonBody)
            getAuthHeader(config)?.let { putReqBuilder.header("Authorization", it) }

            val putResponse = client.newCall(putReqBuilder.build()).execute()
            putResponse.close()
            Result.success(mergedArticles.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadSingleAudioFile(audio: ExportedAudioEntity, config: WebDavConfig): Boolean = withContext(Dispatchers.IO) {
        val file = File(audio.filePath)
        if (!file.exists()) return@withContext false

        try {
            ensureRemotePathHierarchy(config, "audios")
            val remotePath = getCombinedRemotePath(config, "audios")
            val targetUrl = normalizeUrl(config.serverUrl, remotePath, file.name)
            val mimeType = if (audio.format.equals("MP3", ignoreCase = true)) "audio/mpeg" else "audio/wav"
            val requestBody = file.asRequestBody(mimeType.toMediaTypeOrNull())

            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .put(requestBody)

            getAuthHeader(config)?.let { reqBuilder.header("Authorization", it) }

            val response = client.newCall(reqBuilder.build()).execute()
            val success = response.isSuccessful || response.code == 201 || response.code == 204
            response.close()

            if (success) {
                audioDao.updateAudio(
                    audio.copy(
                        isSyncedToWebDav = true,
                        lastSyncedAt = System.currentTimeMillis(),
                        remoteWebDavPath = targetUrl
                    )
                )
            }
            success
        } catch (_: Exception) {
            false
        }
    }

    suspend fun uploadAudioFile(audio: ExportedAudioEntity, config: WebDavConfig): Boolean =
        uploadSingleAudioFile(audio, config)

    suspend fun uploadAudioFile(config: WebDavConfig, file: File, title: String = ""): Result<String> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext Result.failure(java.io.FileNotFoundException("Archivo no encontrado: ${file.absolutePath}"))
        try {
            ensureRemotePathHierarchy(config, "audios")
            val remotePath = getCombinedRemotePath(config, "audios")
            val targetUrl = normalizeUrl(config.serverUrl, remotePath, file.name)
            val ext = file.extension.lowercase()
            val mimeType = when (ext) {
                "mp3" -> "audio/mpeg"
                "wav" -> "audio/wav"
                "m4a" -> "audio/mp4"
                "ogg", "opus" -> "audio/ogg"
                else -> "application/octet-stream"
            }
            val requestBody = file.asRequestBody(mimeType.toMediaTypeOrNull())
            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .put(requestBody)
            getAuthHeader(config)?.let { reqBuilder.header("Authorization", it) }
            val response = client.newCall(reqBuilder.build()).execute()
            val success = response.isSuccessful || response.code == 201 || response.code == 204
            response.close()
            if (success) {
                Result.success(targetUrl)
            } else {
                Result.failure(java.io.IOException("Fallo al subir archivo: HTTP ${response.code}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun listRemoteDirectories(config: WebDavConfig, path: String = ""): Result<List<WebDavItem>> = withContext(Dispatchers.IO) {
        try {
            val items = listRemoteFiles(config, path)
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createRemoteDirectory(config: WebDavConfig, parentPath: String, dirName: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val fullPath = if (parentPath.isBlank()) dirName else "${parentPath.trimEnd('/')}/$dirName"
            val success = ensureRemotePathHierarchy(config, fullPath)
            if (success) Result.success(true) else Result.failure(java.io.IOException("No se pudo crear el directorio remoto $fullPath"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncAudios(config: WebDavConfig): Result<Int> = withContext(Dispatchers.IO) {
        try {
            if (config.serverUrl.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Servidor WebDAV no configurado"))
            }

            ensureRemotePathHierarchy(config, "audios")
            val remotePath = getCombinedRemotePath(config, "audios")
            val localFolder = getLocalSubdirectory("audios")

            val localAudios = audioDao.getAllAudiosDirect()
            var processed = 0

            for (audio in localAudios) {
                val f = File(audio.filePath)
                if (f.exists()) {
                    val ok = uploadSingleAudioFile(audio, config)
                    if (ok) processed++
                }
            }

            val remoteItems = listRemoteFiles(config, "audios")
            val localFileNames = localAudios.map { it.fileName.lowercase() }.toSet()

            for (item in remoteItems) {
                if (item.isDirectory) continue
                val name = item.name
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext in listOf("mp3", "wav", "m4a", "ogg", "opus", "flac")) {
                    if (name.lowercase() !in localFileNames) {
                        val localFile = File(localFolder, name)
                        val fileUrl = normalizeUrl(config.serverUrl, remotePath, name)
                        val getReq = Request.Builder().url(fileUrl).get()
                        getAuthHeader(config)?.let { getReq.header("Authorization", it) }
                        val fileResp = client.newCall(getReq.build()).execute()
                        if (fileResp.isSuccessful && fileResp.body != null) {
                            fileResp.body!!.byteStream().use { input ->
                                FileOutputStream(localFile).use { output ->
                                    input.copyTo(output)
                                }
                            }
                            val newEntity = ExportedAudioEntity(
                                fileName = name,
                                filePath = localFile.absolutePath,
                                fileSizeBytes = localFile.length(),
                                format = ext.uppercase(),
                                title = name.substringBeforeLast('.'),
                                originalText = name.substringBeforeLast('.'),
                                durationMs = 0L,
                                isSyncedToWebDav = true,
                                remoteWebDavPath = fileUrl,
                                lastSyncedAt = System.currentTimeMillis(),
                                createdAt = System.currentTimeMillis()
                            )
                            audioDao.insertAudio(newEntity)
                            processed++
                        }
                        fileResp.close()
                    }
                }
            }

            Result.success(processed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadBrowserTabs(config: WebDavConfig, tabs: List<BrowserTab>, activeIndex: Int): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            if (config.serverUrl.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Servidor WebDAV no configurado"))
            }
            ensureRemotePathHierarchy(config, "navegador")
            val remotePath = getCombinedRemotePath(config, "navegador")
            val targetUrl = normalizeUrl(config.serverUrl, remotePath, "tabs.json")

            val localFolder = getLocalSubdirectory("navegador")
            val localTabsFile = File(localFolder, "tabs.json")

            val rootJson = JSONObject()
            rootJson.put("updatedAt", System.currentTimeMillis())
            rootJson.put("activeIndex", activeIndex)
            val tabsArray = JSONArray()
            for (tab in tabs) {
                val tabObj = JSONObject()
                tabObj.put("id", tab.id)
                tabObj.put("url", tab.url)
                tabObj.put("title", tab.title)
                tabsArray.put(tabObj)
            }
            rootJson.put("tabs", tabsArray)

            try {
                localTabsFile.writeText(rootJson.toString(2))
            } catch (_: Exception) {}

            val jsonBody = rootJson.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
            val putReqBuilder = Request.Builder()
                .url(targetUrl)
                .put(jsonBody)
            getAuthHeader(config)?.let { putReqBuilder.header("Authorization", it) }

            val response = client.newCall(putReqBuilder.build()).execute()
            val success = response.isSuccessful || response.code == 201 || response.code == 204
            response.close()
            Result.success(success)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadBrowserTabs(config: WebDavConfig): Pair<List<BrowserTab>, Int>? = withContext(Dispatchers.IO) {
        try {
            if (config.serverUrl.isBlank()) return@withContext null
            val remotePath = getCombinedRemotePath(config, "navegador")
            val targetUrl = normalizeUrl(config.serverUrl, remotePath, "tabs.json")
            val getReqBuilder = Request.Builder()
                .url(targetUrl)
                .get()
            getAuthHeader(config)?.let { getReqBuilder.header("Authorization", it) }

            val response = client.newCall(getReqBuilder.build()).execute()
            if (response.isSuccessful && response.body != null) {
                val bodyStr = response.body!!.string()
                val root = JSONObject(bodyStr)
                val activeIndex = root.optInt("activeIndex", 0)
                val tabsArr = root.optJSONArray("tabs") ?: JSONArray()
                val list = mutableListOf<BrowserTab>()
                for (i in 0 until tabsArr.length()) {
                    val item = tabsArr.getJSONObject(i)
                    val id = item.optString("id", java.util.UUID.randomUUID().toString())
                    val url = item.optString("url", "")
                    val title = item.optString("title", "Pestaña")
                    if (url.isNotBlank()) {
                        list.add(BrowserTab(id = id, url = url, title = title))
                    }
                }
                if (list.isNotEmpty()) {
                    return@withContext Pair(list, activeIndex.coerceIn(0, list.size - 1))
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun syncBrowserHistory(config: WebDavConfig): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            if (config.serverUrl.isBlank()) return@withContext Result.failure(IllegalStateException("WebDAV no configurado"))
            ensureRemotePathHierarchy(config, "navegador")

            val remotePath = getCombinedRemotePath(config, "navegador")
            val targetUrl = normalizeUrl(config.serverUrl, remotePath, "historial.json")

            // 1. Download existing remote history
            val remoteList = mutableListOf<com.example.data.local.WebHistoryEntity>()
            try {
                val getReqBuilder = Request.Builder().url(targetUrl).get()
                getAuthHeader(config)?.let { getReqBuilder.header("Authorization", it) }
                val response = client.newCall(getReqBuilder.build()).execute()
                if (response.isSuccessful && response.body != null) {
                    val bodyStr = response.body!!.string()
                    val arr = JSONArray(bodyStr)
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val url = obj.optString("url", "")
                        val title = obj.optString("title", "")
                        val time = obj.optLong("visitedAt", System.currentTimeMillis())
                        if (url.isNotBlank()) {
                            remoteList.add(com.example.data.local.WebHistoryEntity(url = url, title = title, visitedAt = time))
                        }
                    }
                }
                response.close()
            } catch (_: Exception) {}

            // 2. Fetch local history
            val localList = webHistoryDao.getRecentWebHistory(500)

            // 3. Merge by URL keeping latest timestamp
            val mergedMap = mutableMapOf<String, com.example.data.local.WebHistoryEntity>()
            for (item in remoteList) {
                mergedMap[item.url] = item
            }
            for (item in localList) {
                val existing = mergedMap[item.url]
                if (existing == null || item.visitedAt > existing.visitedAt) {
                    mergedMap[item.url] = item
                }
            }
            val mergedList = mergedMap.values.sortedByDescending { it.visitedAt }

            // 4. Update local DB with merged items
            webHistoryDao.insertAll(mergedList)

            // 5. Upload merged list to WebDAV /navegador/historial.json
            val jsonArr = JSONArray()
            for (item in mergedList) {
                val obj = JSONObject()
                obj.put("url", item.url)
                obj.put("title", item.title)
                obj.put("visitedAt", item.visitedAt)
                jsonArr.put(obj)
            }
            val jsonBody = jsonArr.toString(2).toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
            val putReqBuilder = Request.Builder().url(targetUrl).put(jsonBody)
            getAuthHeader(config)?.let { putReqBuilder.header("Authorization", it) }
            val putResp = client.newCall(putReqBuilder.build()).execute()
            val success = putResp.isSuccessful || putResp.code == 201 || putResp.code == 204
            putResp.close()
            Result.success(success)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncAllModules(config: WebDavConfig, localTabs: List<BrowserTab> = emptyList(), activeTabIndex: Int = 0): Result<String> = withContext(Dispatchers.IO) {
        if (config.serverUrl.isBlank()) {
            return@withContext Result.failure(IllegalStateException("WebDAV no configurado"))
        }
        _syncState.value = _syncState.value.copy(isSyncing = true, lastSyncMessage = "Sincronizando con WebDAV...")
        try {
            syncHistorial(config)
            syncListas(config)
            syncAudios(config)
            if (localTabs.isNotEmpty()) {
                uploadBrowserTabs(config, localTabs, activeTabIndex)
            } else {
                downloadBrowserTabs(config)
            }
            _syncState.value = _syncState.value.copy(
                isSyncing = false,
                lastSyncMessage = "Sincronización realizada con éxito"
            )
            Result.success("Sincronización realizada con éxito")
        } catch (e: Exception) {
            _syncState.value = _syncState.value.copy(
                isSyncing = false,
                lastSyncMessage = "Error en sincronización: ${e.localizedMessage}"
            )
            Result.failure(e)
        }
    }

    suspend fun syncAllFiles(audios: List<ExportedAudioEntity>, config: WebDavConfig) = withContext(Dispatchers.IO) {
        syncAudios(config)
    }

    companion object {
        @Volatile
        private var INSTANCE: WebDavSyncManager? = null

        fun getInstance(context: Context): WebDavSyncManager {
            return INSTANCE ?: synchronized(this) {
                val instance = WebDavSyncManager(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
