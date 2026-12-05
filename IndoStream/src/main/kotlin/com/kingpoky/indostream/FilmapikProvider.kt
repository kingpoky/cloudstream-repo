package com.kingpoky.indostream

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import org.jsoup.nodes.Element

class FilmapikProvider : MainAPI() {
    override var mainUrl = "https://filmapik.college"
    override var name = "Filmapik"
    override var lang = "id"
    override val hasMainPage = true
    override val hasDownloadSupport = true
    override val supportedTypes = setOf(TvType.Movie, TvType.TvSeries)

    override val mainPage = mainPageOf(
        "/page/%d/" to "Film Terbaru",
        "/tvshows/page/%d/" to "Serial TV",
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val doc = app.get(mainUrl + request.data.format(page)).document
        return newHomePageResponse(request.name, doc.select("article.card").mapNotNull { toResult(it) })
    }

    private fun toResult(el: Element): SearchResponse? {
        val a = el.selectFirst("a[href*=/nonton-]") ?: return null
        val title = el.selectFirst("h3")?.text()?.let { stripSub(it) }
            ?: el.selectFirst("img[alt]")?.attr("alt")?.let { stripSub(it) } ?: return null
        return newMovieSearchResponse(title, a.attr("href"), TvType.Movie) {
            posterUrl = el.selectFirst("img")?.let { imgUrl(it) }
        }
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val doc = app.get("$mainUrl/?s=$query").document
        return doc.select("article.card").mapNotNull { toResult(it) }
    }

    override suspend fun load(url: String): LoadResponse {
        val doc = app.get(url).document
        val title = doc.selectFirst("h1")?.text()?.let { stripSub(it) }
            ?: doc.selectFirst("meta[property=og:title]")?.attr("content")?.let { stripSub(it) } ?: ""
        val poster = doc.selectFirst("meta[property=og:image]")?.attr("content")
            ?: doc.selectFirst("img[src*=cdndrive]")?.let { imgUrl(it) }
        val plot = doc.selectFirst("div.famv-truncated-text")?.text()
            ?: doc.selectFirst("meta[name=description]")?.attr("content")
        val year = Regex("""\((19|20)\d{2}\)""").find(title)?.value?.trim('(', ')')?.toIntOrNull()
            ?: Regex("""\b(19|20)\d{2}\b""").find(url)?.value?.toIntOrNull()
        val tags = doc.select("a[href*=/genre/]").map { it.text() }.distinct()

        val episodes = doc.select("a[href*=/episode-], a[href*=-episode-]").mapNotNull { a ->
            val href = a.attr("href")
            val num = Regex("""episode-(\d+)""").find(href)?.groupValues?.get(1)?.toIntOrNull()
            if (href.isBlank()) null else newEpisode(href) { episode = num }
        }.distinctBy { it.data }.sortedBy { it.episode }

        return if (episodes.size > 1) {
            newTvSeriesLoadResponse(title, url, TvType.TvSeries, episodes) {
                posterUrl = poster
                this.year = year
                this.plot = plot
                this.tags = tags
            }
        } else {
            newMovieLoadResponse(title, url, TvType.Movie, "$url/play/") {
                posterUrl = poster
                this.year = year
                this.plot = plot
                this.tags = tags
            }
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val playUrl = if (data.contains("/play")) data else "$data/play/"
        val doc = app.get(playUrl).document
        doc.select("#player-select option[value], a.player-option[data-url]").forEach { el ->
            val v = el.attr("value").ifBlank { el.attr("data-url") }
            if (v.startsWith("http")) loadExtractor(v, mainUrl, subtitleCallback, callback)
        }
        doc.select("iframe[src]").forEach {
            val src = it.attr("src")
            if (src.startsWith("http")) loadExtractor(src, mainUrl, subtitleCallback, callback)
        }
        return true
    }
}
