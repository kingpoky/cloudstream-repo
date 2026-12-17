package com.kingpoky.indostream

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

class SamehadakuProvider : MainAPI() {
    override var mainUrl = "https://v1.samehadaku.si"
    override var name = "Samehadaku"
    override var lang = "id"
    override val hasMainPage = true
    override val hasDownloadSupport = true
    override val supportedTypes = setOf(TvType.Anime, TvType.AnimeMovie, TvType.OVA)

    override val mainPage = mainPageOf(
        "/daftar-anime-2/page/%d/" to "Semua Anime",
        "/anime-terbaru/page/%d/" to "Rilisan Terbaru",
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val doc = app.get(mainUrl + request.data.format(page)).document
        val items = (doc.select("article.animepost").mapNotNull { toResult(it) } +
            doc.select("div.post-show li").mapNotNull { toPostShow(it) })
            .distinctBy { it.url }
        return newHomePageResponse(request.name, items)
    }

    private fun toPostShow(el: Element): SearchResponse? {
        val a = el.selectFirst("div.dtla h2.entry-title a[href]") ?: return null
        return newAnimeSearchResponse(stripSub(a.text()), a.attr("href"), TvType.Anime) {
            posterUrl = el.selectFirst("div.thumb img")?.let { imgUrl(it) }
        }
    }

    private fun toResult(el: Element): SearchResponse? {
        val a = el.selectFirst("div.animposx > a[href]") ?: return null
        val title = el.selectFirst("h2[title]")?.attr("title")?.ifBlank { null }
            ?: a.attr("title").ifBlank { null } ?: return null
        return newAnimeSearchResponse(stripSub(title), a.attr("href"), TvType.Anime) {
            posterUrl = el.selectFirst("img.anmsa")?.let { imgUrl(it) }
        }
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val doc = app.get("$mainUrl/?s=$query").document
        return doc.select("article.animepost").mapNotNull { toResult(it) }
    }

    override suspend fun load(url: String): LoadResponse {
        val doc = app.get(url).document
        val title = doc.selectFirst("h1[itemprop=headline]")?.text()?.let { stripSub(it) } ?: ""
        val poster = doc.selectFirst("meta[property=og:image]")?.attr("content")
        val tags = doc.select("div.genres a[rel=tag]").map { it.text() }
        val plot = doc.selectFirst("div.entry-content > p")?.text()
        val bodyText = doc.body().text()
        val showStatus = when {
            bodyText.contains("Status Ongoing") || bodyText.contains("Ongoing") -> ShowStatus.Ongoing
            else -> ShowStatus.Completed
        }
        val year = Regex("""\b(20\d{2})\b""").find(
            doc.selectFirst("time[itemprop=datePublished]")?.attr("datetime") ?: ""
        )?.groupValues?.get(1)?.toIntOrNull()

        val episodes = doc.select("a[href*=-episode-]").mapNotNull { a ->
            val href = a.attr("href")
            if (!Regex("""-episode-(\d+)""").containsMatchIn(href)) return@mapNotNull null
            val num = Regex("""-episode-(\d+)""").find(href)!!.groupValues[1].toIntOrNull()
            newEpisode(href) { episode = num }
        }.distinctBy { it.data }.sortedBy { it.episode }

        return if (episodes.isNotEmpty()) {
            newAnimeLoadResponse(title, url, TvType.Anime) {
                posterUrl = poster
                this.year = year
                addEpisodes(DubStatus.Subbed, episodes)
                this.plot = plot
                this.tags = tags
                this.showStatus = showStatus
            }
        } else {
            newMovieLoadResponse(title, url, TvType.AnimeMovie, url) {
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
        val doc = app.get(data).document
        doc.select("div.east_player_option[data-embed]").forEach { el ->
            val raw = el.attr("data-embed")
            val src = Jsoup.parse(raw).select("iframe").attr("src")
                .ifBlank { Regex("""src=["']([^"']+)""").find(raw)?.groupValues?.get(1) ?: "" }
            if (src.isNotBlank()) loadExtractor(fixUrl(src), mainUrl, subtitleCallback, callback)
        }
        doc.select("div.east_player > iframe[src]").forEach {
            loadExtractor(fixUrl(it.attr("src")), mainUrl, subtitleCallback, callback)
        }
        return true
    }
}
