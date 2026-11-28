package com.mofang.tv.data

data class TvSite(val key: String, val name: String, val api: String, val categories: List<TvCategory> = emptyList())
data class TvCategory(val id: String, val name: String)
data class Movie(
    val id: String, val name: String, val poster: String = "", val remark: String = "",
    val year: String = "", val director: String = "", val actor: String = "",
    val description: String = "", val playFrom: String = "", val playUrl: String = ""
)
data class Episode(val name: String, val url: String)
