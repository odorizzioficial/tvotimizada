package com.odorizzioficial.tvotimizada.data

import com.odorizzioficial.tvotimizada.R
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/** APK achado num release do GitHub. */
data class GithubAsset(val name: String, val url: String, val size: Long, val tag: String)

/**
 * Para quem cola o link normal do repositorio (github.com/dono/projeto) em vez
 * do link do .apk: procura sozinho o APK no ultimo release, escolhendo o que
 * serve para o processador da TV.
 */
object GithubApk {

    private val REPO = Regex("""^https?://(?:www\.|m\.)?github\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)(/.*)?$""")
    private val TAG = Regex("""^/releases/tag/([^/?#]+)""")
    private val EXTENSIONS = listOf(".apk", ".apks", ".xapk", ".apkm")
    private val json = Json { ignoreUnknownKeys = true }

    /** Link do GitHub que nao aponta direto para um arquivo de APK? */
    fun isRepoLink(url: String): Boolean {
        val clean = url.substringBefore('?').substringBefore('#').lowercase()
        return REPO.matches(url.substringBefore('?').substringBefore('#')) &&
            EXTENSIONS.none { clean.endsWith(it) } && !clean.contains("/releases/download/")
    }

    /**
     * Acha o APK do release (o da tag do link ou o mais recente que tenha APK).
     * [abis] = processadores aceitos pela TV, do preferido para o menos (ex.: arm64_v8a, armeabi_v7a).
     */
    fun resolve(client: OkHttpClient, url: String, abis: List<String>, nameHint: String? = null): GithubAsset {
        val m = REPO.matchEntire(url.substringBefore('?').substringBefore('#'))
            ?: throw UserMessage(R.string.err_github_no_apk)
        val owner = m.groupValues[1]
        val repo = m.groupValues[2].removeSuffix(".git")
        val tag = TAG.find(m.groupValues[3])?.groupValues?.get(1)

        val releases: List<JsonObject> = if (tag != null) {
            listOf(get(client, "https://api.github.com/repos/$owner/$repo/releases/tags/$tag").jsonObject)
        } else {
            // Primeiro o "latest"; se ele nao tiver APK, os mais recentes (inclui pre-release).
            val latest = runCatching { get(client, "https://api.github.com/repos/$owner/$repo/releases/latest").jsonObject }.getOrNull()
            val recent = runCatching {
                (get(client, "https://api.github.com/repos/$owner/$repo/releases?per_page=10") as JsonArray).map { it.jsonObject }
            }.getOrDefault(emptyList())
            listOfNotNull(latest) + recent
        }

        for (release in releases) {
            val tagName = release["tag_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val assets = release["assets"]?.jsonArray.orEmpty().map { it.jsonObject }.mapNotNull { a ->
                val name = a["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val link = a["browser_download_url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val size = a["size"]?.jsonPrimitive?.longOrNull ?: -1L
                if (EXTENSIONS.none { name.lowercase().endsWith(it) }) null else GithubAsset(name, link, size, tagName)
            }
            // Layout que publica varios APKs: fica so com os do nome indicado (se existirem).
            // "!palavra" = pula os APKs com essa palavra (ex.: o instalador de celular de um projeto).
            val hint = nameHint?.trim().orEmpty()
            val usable = if (hint.startsWith("!")) assets.filterNot { it.name.contains(hint.drop(1), ignoreCase = true) } else assets
            val hinted = hint.takeIf { it.isNotEmpty() && !it.startsWith("!") }?.let { h -> usable.filter { it.name.contains(h, ignoreCase = true) } }
            pick(hinted?.takeIf { it.isNotEmpty() } ?: usable, abis)?.let { return it }
        }
        throw UserMessage(R.string.err_github_no_apk)
    }

    private fun get(client: OkHttpClient, url: String): kotlinx.serialization.json.JsonElement {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "TVOtimizada")
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code == 403 || response.code == 429) throw UserMessage(R.string.err_github_limit)
            if (!response.isSuccessful) throw UserMessage(R.string.err_http, response.code)
            return json.parseToJsonElement(response.body?.string().orEmpty())
        }
    }

    /** Processador indicado no nome do arquivo (null = universal). */
    private fun abiOf(name: String): String? {
        val n = name.lowercase()
        return when {
            listOf("x86_64", "x86-64", "x64").any { it in n } -> "x86_64"
            listOf("arm64", "aarch64", "v8a").any { it in n } -> "arm64_v8a"
            listOf("armeabi-v7a", "armeabi_v7a", "armv7", "arm32", "v7a").any { it in n } -> "armeabi_v7a"
            "x86" in n -> "x86"
            else -> null
        }
    }

    private fun pick(assets: List<GithubAsset>, abis: List<String>): GithubAsset? {
        if (assets.isEmpty()) return null
        val nonDebug = assets.filterNot { "debug" in it.name.lowercase() }.ifEmpty { assets }
        return nonDebug
            .mapNotNull { a ->
                val abi = abiOf(a.name)
                val base = when {
                    abi == null -> 50                                   // universal
                    abis.isEmpty() -> 10                                // TV desconhecida
                    abi == abis.first() -> 60                           // exato do processador
                    abi in abis -> 40                                   // compativel (ex.: 32 bits)
                    else -> return@mapNotNull null                      // outro processador
                }
                a to base + (if (a.name.lowercase().endsWith(".apk")) 5 else 0)
            }
            .maxByOrNull { it.second }
            ?.first
    }
}
