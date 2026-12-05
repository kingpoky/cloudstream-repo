package com.kingpoky.indostream

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/** Engine dasar tema "dramastream"/themesia (Oploverz, LayarAsia). */
open class DsTheme : MainAPI() {
    override var lang = "id"
    override val hasMainPage = true
    override val hasDownloadSupport = true
    override val hasChromecastSupport = true

    protected open val homePath = "/page/%d/"

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val doc = app.get(mainUrl + request.data.format(page)).document
        val items = doc.select("article.bs").mapNotNull { toResult(it) }
        return newHomePageResponse(request.name, items)
    }

    protected open fun toResult(el: Element): SearchResponse? {
        val a = el.selectFirst("a.tip[href]") ?: return null
        val title = el.selectFirst("[itemprop=headline]")?.text()?.let { stripSub(it) } ?: return null
        return newAnimeSearchResponse(title, a.attr("href"), TvType.Anime) {
            posterUrl = el.selectFirst("div.limit img")?.let { imgUrl(it) }
        }
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val doc = app.get("$mainUrl/?s=$query").document
        return doc.select("article.bs").mapNotNull { toResult(it) }
    }

    protected open fun typeFor(txt: String): TvType = TvType.Anime

    override suspend fun load(url: String): LoadResponse {
        val doc = app.get(url).document
        val title = doc.selectFirst("h1.entry-title")?.text()?.let { stripSub(it) } ?: ""
        val poster = doc.selectFirst("div.thumb > img")?.let { imgUrl(it) }
            ?: doc.selectFirst("meta[property=og:image]")?.attr("content")
        val tags = doc.select("div.genxed > a[rel=tag]").map { it.text() }
        val info = doc.select("div.info-content div.spe").text()
        val showStatus = when {
            info.contains("Ongoing", true) -> ShowStatus.Ongoing
            info.contains("Completed", true) -> ShowStatus.Completed
            else -> ShowStatus.Completed
        }
        val year = Regex("""\b(19|20)\d{2}\b""").find(info)?.value?.toIntOrNull()
        val plot = doc.select("div.entry-content > p").text().ifBlank { null }
        val typeText = doc.selectFirst("span.epx")?.text() ?: ""
        val tvType = typeFor(typeText.ifBlank { title })

        val episodes = doc.select("div.eplister > ul > li").mapNotNull { li ->
            val a = li.selectFirst("a[href]") ?: return@mapNotNull null
            val num = li.selectFirst("div.epl-num")?.text()?.trim()?.toIntOrNull()
                ?: Regex("""(\d+)""").find(li.text())?.groupValues?.get(1)?.toIntOrNull()
            newEpisode(a.attr("href")) { episode = num }
        }.reversed()

        return if (episodes.size > 1) {
            newAnimeLoadResponse(title, url, tvType) {
                posterUrl = poster
                this.year = year
                addEpisodes(DubStatus.Subbed, episodes)
                this.plot = plot
                this.tags = tags
                this.showStatus = showStatus
            }
        } else {
            newMovieLoadResponse(title, url, tvType, url) {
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
        val sources = mutableSetOf<String>()
        doc.select("div.mobius select.mirror > option[value]").forEach { opt ->
            val value = opt.attr("value")
            if (value.isBlank()) return@forEach
            val decoded = base64Decode(value)
            val parsed = Jsoup.parse(decoded)
            parsed.select("iframe[src]").attr("src").ifBlank { null }?.let { sources.add(fixUrl(it)) }
            parsed.select("meta[itemprop=embedUrl]").attr("content").ifBlank { null }
                ?.let { sources.add(fixUrl(it)) }
        }
        doc.select("div.mobius iframe[src]").forEach { sources.add(fixUrl(it.attr("src"))) }
        doc.select("div.soraurlx a[href]").forEach { sources.add(fixUrl(it.attr("href"))) }

        sources.filterNot { url -> url.contains("blogger.com") && false }
            .forEach { loadExtractor(it, "$mainUrl/", subtitleCallback, callback) }
        return true
    }
}
