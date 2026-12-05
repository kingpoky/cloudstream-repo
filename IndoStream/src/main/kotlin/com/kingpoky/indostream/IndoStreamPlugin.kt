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
    }
}
