package com.kingpoky.indostream

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*

class LayarAsiaProvider : DsTheme() {
    override var mainUrl = "https://server-1.layar.asia"
    override var name = "LayarAsia"
    override val supportedTypes = setOf(TvType.Movie, TvType.TvSeries)

    override val mainPage = mainPageOf(
        "/page/%d/" to "Rilisan Terbaru",
        "/tvshows/page/%d/" to "TV Shows",
        "/movies/page/%d/" to "Movies",
    )

    override fun typeFor(txt: String): TvType =
        if (txt.contains("Drama", true) || txt.contains("Series", true)) TvType.TvSeries
        else TvType.Movie
}
