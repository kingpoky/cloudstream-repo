package com.kingpoky.indostream

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class IndoStreamPlugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(SamehadakuProvider())
        registerMainAPI(OploverzProvider())
        registerMainAPI(LayarAsiaProvider())
        registerMainAPI(FilmapikProvider())
        // Mirror playback Samehadaku (sametv.online / icefile.biz.id) tidak
        // terdaftar di extractor APK; tanpa ini loadExtractor melewatinya diam-diam.
        registerExtractorAPI(SametvExtractor())
        registerExtractorAPI(IcefileExtractor())
    }
}
