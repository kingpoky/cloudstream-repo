package com.kingpoky.indostream

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import org.jsoup.nodes.Element

fun stripSub(text: String): String =
    text.replace(Regex("(?i)\\s*(sub indo|subtitle indonesia)\\s*"), "").trim()

fun imgUrl(el: Element): String? {
    var url = el.attr("data-src").ifEmpty { el.attr("src") }
    if (url.isEmpty()) {
        val srcset = el.attr("srcset")
        if (srcset.isNotEmpty())
            url = srcset.split(",").firstOrNull()?.trim()?.split(" ")?.firstOrNull() ?: ""
    }
    return url.ifEmpty { null }?.let { httpsify(it) }
}

fun statusOf(text: String): ShowStatus = when {
    text.contains("Ongoing", true) || text.contains("Airing", true) -> ShowStatus.Ongoing
    text.contains("Completed", true) || text.contains("Finished", true) -> ShowStatus.Completed
    else -> ShowStatus.Completed
}

fun typeOf(text: String): TvType = when {
    text.contains("OVA", true) || text.contains("Special", true) -> TvType.OVA
    text.contains("Movie", true) || text.contains("Film", true) -> TvType.Movie
    text.contains("TV", true) || text.contains("Series", true) -> TvType.TvSeries
    else -> TvType.Anime
}
