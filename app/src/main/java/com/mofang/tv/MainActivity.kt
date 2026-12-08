package com.mofang.tv

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.mofang.tv.data.Episode
import com.mofang.tv.data.Movie
import com.mofang.tv.data.TvBoxClient
import com.mofang.tv.data.TvCategory
import com.mofang.tv.data.TvSite
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private val client = TvBoxClient()
    private val io = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("avboxtv", MODE_PRIVATE) }
    private lateinit var content: LinearLayout
    private lateinit var status: TextView
    private lateinit var grid: RecyclerView
    private lateinit var siteRow: LinearLayout
    private lateinit var categoryRow: LinearLayout
    private val sites = mutableListOf<TvSite>()
    private val movies = mutableListOf<Movie>()
    private lateinit var adapter: MovieAdapter
    private var currentSite: TvSite? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        buildUi()
        val saved = prefs.getString("source_url", "").orEmpty()
        if (saved.isNotBlank()) loadSource(saved) else showWelcome()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(8, 9, 16))
            setPadding(dp(28), dp(20), dp(28), dp(16))
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val brand = TextView(this).apply {
            text = "AVBox"
            textSize = 28f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(actionButton("搜索") { search() })
        header.addView(actionButton("影视源") { sourceDialog() })
        root.addView(header)
        status = TextView(this).apply {
            text = "选择影视源，开始探索"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, dp(10), 0, dp(12))
        }
        root.addView(status)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(content) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        adapter = MovieAdapter(movies) { showDetail(it) }
    }

    private fun showWelcome() {
        content.removeAllViews()
        val message = TextView(this).apply {
            text = "欢迎使用 AVBox TV\n\n添加你自己的 TVBox JSON 接口，即可浏览影视内容。\n点击右上角「影视源」添加接口地址。"
            textSize = 22f
            setTextColor(Color.WHITE)
            setPadding(dp(20), dp(35), dp(20), dp(30))
        }
        content.addView(message)
        content.addView(actionButton("添加影视源") { sourceDialog() }, LinearLayout.LayoutParams(dp(220), dp(58)))
    }

    private fun sourceDialog() {
        val input = EditText(this).apply {
            setText(prefs.getString("source_url", ""))
            hint = "输入 TVBox JSON 接口 URL"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setSingleLine(true)
        }
        AlertDialog.Builder(this).setTitle("添加影视源")
            .setMessage("请输入你有权使用的 TVBox JSON 配置地址")
            .setView(input)
            .setPositiveButton("保存并加载") { _, _ ->
                val url = input.text.toString().trim()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    prefs.edit().putString("source_url", url).apply()
                    loadSource(url)
                } else toast("请输入有效的 http/https 地址")
            }.setNegativeButton("取消", null).show()
    }

    private fun loadSource(url: String) {
        status.text = "正在读取影视源…"
        io.execute {
            try {
                val loaded = client.loadSites(url)
                runOnUiThread {
                    sites.clear()
                    sites.addAll(loaded)
                    if (sites.isEmpty()) {
                        status.text = "没有找到可用站点，请检查 JSON 配置"
                    } else {
                        showSites()
                        selectSite(sites.first())
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "读取失败：" + (e.message ?: "请检查网络和接口地址")
                    toast(status.text.toString())
                }
            }
        }
    }

    private fun showSites() {
        content.removeAllViews()

        // Keep the source selector visible and independent from category navigation.
        siteRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        sites.forEach { site ->
            siteRow.addView(actionButton(site.name) { selectSite(site) },
                LinearLayout.LayoutParams(-2, dp(52)).apply {
                    rightMargin = dp(8)
                })
        }
        val siteScroll = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = false
            addView(siteRow)
        }
        content.addView(siteScroll, LinearLayout.LayoutParams(-1, dp(62)))

        // Categories have their own row; loading them must never replace source buttons.
        categoryRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val categoryScroll = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(categoryRow)
        }
        content.addView(categoryScroll, LinearLayout.LayoutParams(-1, dp(58)))

        grid = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@MainActivity, 5)
            isFocusable = true
            isFocusableInTouchMode = true
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            setHasFixedSize(true)
        }
        content.addView(grid, LinearLayout.LayoutParams(-1, dp(540)))
        grid.adapter = adapter
    }

    private fun selectSite(site: TvSite) {
        currentSite = site
        status.text = "正在加载：" + site.name
        io.execute {
            try {
                val categories = client.loadCategories(site)
                val list = client.loadMovies(site)
                runOnUiThread {
                    currentSite = site.copy(categories = categories)
                    showCategories(categories)
                    showMovies(list)
                    status.text = site.name + " · " + list.size + " 部影片"
                    grid.post {
                        if (movies.isNotEmpty()) grid.findViewHolderForAdapterPosition(0)?.itemView?.requestFocus()
                        else categoryRow.getChildAt(0)?.requestFocus()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "站点加载失败：" + e.message }
            }
        }
    }

    private fun showCategories(categories: List<TvCategory>) {
        if (!::categoryRow.isInitialized) return
        categoryRow.removeAllViews()
        categoryRow.addView(actionButton("推荐") { loadCategory("") })
        categories.forEach { category ->
            categoryRow.addView(actionButton(category.name) { loadCategory(category.id) })
        }
    }

    private fun loadCategory(id: String) {
        val site = currentSite ?: return
        status.text = "正在加载分类…"
        io.execute {
            try {
                val result = client.loadMovies(site, categoryId = id)
                runOnUiThread { showMovies(result); status.text = "找到 " + result.size + " 部影片" }
            } catch (e: Exception) {
                runOnUiThread { status.text = "分类加载失败：" + e.message }
            }
        }
    }

    private fun showMovies(list: List<Movie>) {
        movies.clear()
        movies.addAll(list)
        adapter.notifyDataSetChanged()
    }

    private fun search() {
        val input = EditText(this).apply {
            hint = "输入影片名称"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        AlertDialog.Builder(this).setTitle("搜索影片").setView(input)
            .setPositiveButton("搜索") { _, _ ->
                val word = input.text.toString().trim()
                val site = currentSite ?: return@setPositiveButton
                if (word.isNotBlank()) {
                    status.text = "搜索中：" + word
                    io.execute {
                        try {
                            val result = client.loadMovies(site, keyword = word)
                            runOnUiThread { showMovies(result); status.text = "搜索结果：" + result.size + " 部" }
                        } catch (e: Exception) {
                            runOnUiThread { status.text = "搜索失败：" + e.message }
                        }
                    }
                }
            }.setNegativeButton("取消", null).show()
    }

    private fun showDetail(movie: Movie) {
        val site = currentSite ?: return
        status.text = "正在读取影片详情…"
        io.execute {
            try {
                val detail = client.loadDetail(site, movie.id) ?: movie
                val groups = detail.playUrl.split("\$\$\$")
                val sources = detail.playFrom.split("\$\$\$")
                val episodes = mutableListOf<Episode>()
                groups.forEachIndexed { index, group ->
                    val sourceName = sources.getOrNull(index) ?: ("线路 " + (index + 1))
                    group.split("#").forEach { item ->
                        val parts = item.split("$", limit = 2)
                        if (parts.size == 2 && parts[1].isNotBlank()) {
                            episodes.add(Episode(sourceName + " · " + parts[0], parts[1]))
                        }
                    }
                }
                runOnUiThread {
                    val detailText = detail.name + (if (detail.year.isNotBlank()) " · " + detail.year else "") +
                        "\n\n" + detail.description.ifBlank { "暂无简介" }
                    if (episodes.isEmpty()) {
                        AlertDialog.Builder(this).setTitle(detail.name).setMessage(detailText)
                            .setPositiveButton("确定", null).show()
                    } else {
                        AlertDialog.Builder(this).setTitle(detail.name).setMessage(detailText)
                            .setItems(episodes.map { it.name }.toTypedArray()) { _, which -> play(episodes[which]) }
                            .setNegativeButton("关闭", null).show()
                    }
                    status.text = "影片详情：" + detail.name
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "详情读取失败：" + e.message }
            }
        }
    }

    private fun play(episode: Episode) {
        startActivity(Intent(this, PlayerActivity::class.java).apply {
            putExtra("url", episode.url)
            putExtra("title", episode.name)
        })
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 15f
        setTextColor(Color.WHITE)
        isFocusable = true
        isFocusableInTouchMode = true
        setPadding(dp(10), 0, dp(10), 0)
        background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(Color.rgb(37, 39, 58))
        }
        setOnFocusChangeListener { view, focused ->
            view.background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(if (focused) Color.rgb(0, 145, 255) else Color.rgb(37, 39, 58))
            }
            view.scaleX = if (focused) 1.04f else 1f
            view.scaleY = if (focused) 1.04f else 1f
        }
        setOnClickListener { action() }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        io.shutdown()
        super.onDestroy()
    }

    private class MovieAdapter(
        private val items: List<Movie>,
        private val onClick: (Movie) -> Unit
    ) : RecyclerView.Adapter<MovieAdapter.Holder>() {
        class Holder(val label: TextView) : RecyclerView.ViewHolder(label)
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = TextView(parent.context).apply {
                setTextColor(Color.WHITE)
                textSize = 16f
                gravity = Gravity.CENTER
                setPadding(10, 12, 10, 12)
                isFocusable = true
                isFocusableInTouchMode = true
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = (parent.resources.displayMetrics.density * 8).toInt().toFloat()
                    setColor(Color.rgb(25, 27, 42))
                }
                setOnFocusChangeListener { view, focused ->
                    view.background = android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius = (parent.resources.displayMetrics.density * 8).toInt().toFloat()
                        setColor(if (focused) Color.rgb(0, 145, 255) else Color.rgb(25, 27, 42))
                    }
                    view.scaleX = if (focused) 1.04f else 1f
                    view.scaleY = if (focused) 1.04f else 1f
                }
                layoutParams = ViewGroup.MarginLayoutParams(-1, 150).apply { setMargins(6, 6, 6, 6) }
            }
            return Holder(view)
        }
        override fun onBindViewHolder(holder: Holder, position: Int) {
            val movie = items[position]
            holder.label.text = movie.name + if (movie.remark.isNotBlank()) "\n" + movie.remark else ""
            holder.label.setOnClickListener { onClick(movie) }
        }
        override fun getItemCount() = items.size
    }
}
