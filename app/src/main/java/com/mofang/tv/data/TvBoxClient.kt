package com.mofang.tv.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

class TvBoxClient {
    fun loadSites(sourceUrl: String): List<TvSite> {
        val root = JSONObject(get(sourceUrl))
        val array = root.optJSONArray("sites") ?: JSONArray()
        val result = mutableListOf<TvSite>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val api = item.optString("api").trim()
            // This first version supports direct HTTP(S) CMS APIs only.
            // Entries such as csp_NewDouBanGuard are Spider/plugin classes, not URLs.
            val isHttpApi = api.startsWith("http://", ignoreCase = true) ||
                api.startsWith("https://", ignoreCase = true)
            if (isHttpApi) {
                result += TvSite(
                    item.optString("key", api),
                    item.optString("name", "影视站点"),
                    api
                )
            }
        }
        return result
    }

    fun loadCategories(site: TvSite): List<TvCategory> {
        val root = JSONObject(get(withQuery(site.api, mapOf("ac" to "list"))))
        val cls = root.optJSONObject("class") ?: root.optJSONObject("data")?.optJSONObject("class")
        val list = cls?.optJSONArray("ty") ?: cls?.optJSONArray("list") ?: JSONArray()
        val result = mutableListOf<TvCategory>()
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i) ?: continue
            val id = item.optString("type_id", item.optString("id"))
            val name = item.optString("type_name", item.optString("name"))
            if (id.isNotBlank() && name.isNotBlank()) result += TvCategory(id, name)
        }
        return result
    }

    fun loadMovies(site: TvSite, categoryId: String = "", page: Int = 1, keyword: String = ""): List<Movie> {
        val params = linkedMapOf("ac" to "list", "pg" to page.toString())
        if (categoryId.isNotBlank()) params["t"] = categoryId
        if (keyword.isNotBlank()) params["wd"] = keyword
        return parseMovies(get(withQuery(site.api, params)))
    }

    fun loadDetail(site: TvSite, id: String): Movie? =
        parseMovies(get(withQuery(site.api, mapOf("ac" to "detail", "ids" to id)))).firstOrNull()

    private fun parseMovies(json: String): List<Movie> {
        val root = JSONObject(json)
        val data = root.optJSONArray("list")
            ?: root.optJSONObject("data")?.optJSONArray("list")
            ?: root.optJSONArray("data") ?: JSONArray()
        val result = mutableListOf<Movie>()
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            result += Movie(
                id = item.optString("vod_id", item.optString("id")),
                name = item.optString("vod_name", item.optString("name", "未知影片")),
                poster = item.optString("vod_pic", item.optString("pic")),
                remark = item.optString("vod_remarks"),
                year = item.optString("vod_year"),
                director = item.optString("vod_director"),
                actor = item.optString("vod_actor"),
                description = item.optString("vod_content"),
                playFrom = item.optString("vod_play_from"),
                playUrl = item.optString("vod_play_url")
            )
        }
        return result
    }

    private fun withQuery(base: String, params: Map<String, String>): String {
        val separator = if (base.contains("?")) "&" else "?"
        val query = params.entries.joinToString("&") {
            URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
        }
        return base + separator + query
    }

    private fun get(address: String): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 12000
        connection.readTimeout = 15000
        connection.setRequestProperty("User-Agent", "MiraPlayTV/0.1 Android")
        return try {
            if (connection.responseCode !in 200..299) error("服务器返回 " + connection.responseCode)
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally { connection.disconnect() }
    }
}
