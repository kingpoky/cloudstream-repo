package com.kingpoky.indostream

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*

class OploverzProvider : DsTheme() {
    override var mainUrl = "https://oploverz.ch"
    override var name = "Oploverz"
    override val supportedTypes = setOf(TvType.Anime, TvType.AnimeMovie, TvType.OVA)

    override val mainPage = mainPageOf(
        "/page/%d/" to "Rilisan Terbaru",
        "/anime/page/%d/" to "Daftar Anime",
    )

    override fun typeFor(txt: String): TvType = when {
        txt.contains("Movie", true) -> TvType.AnimeMovie
        txt.contains("OVA", true) || txt.contains("Special", true) -> TvType.OVA
        else -> TvType.Anime
    }
}
