package com.kingpoky.indostream

import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import org.json.JSONObject
import java.net.URI

/**
 * Mesin `api/v1/media` (sametv.online, icefile.biz.id) — mirror Samehadaku.
 *
 * KENAPA EXTRACTOR SENDIRI: halaman embed memuat JSON inline
 * `var C={"sources":[{"url":"/api/v1/media/<id>/<ts>/encoded/1/1920x1080/index.m3u8",...}]}`
 * dan TIDAK ADA satu pun nama host ini di extractor bawaan APK (0 hit di 8
 * dex, diukur 08/12/2026). Tanpa registrasi ini loadExtractor() melewati
 * mirror-nya DIAM-DIAM -> HP hanya menyisakan blogger/mega.
 *
 * GERBANG: tidak ada. Diuji 08/12/2026: m3u8 dibalas 200 + playlist utuh
 * (7365 B) tanpa Referer, dengan Referer embed, dan dengan okhttp; ffprobe
 * `h264 1920x1080 1420s`. Jangan menambahkan header yang tidak dipakai aslinya.
 *
 * Sumber `audio/file.m4a` sengaja dibuang: ffprobe membacanya sebagai
 * "tidak ada stream video".
 */
open class SametvExtractor : ExtractorApi() {
    override var name = "Sametv"
    override var mainUrl = "https://sametv.online"
    override val requiresReferer = false

    private val payload = Regex("""var C=(\{.*?\});""", RegexOption.DOT_MATCHES_ALL)

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val page = app.get(url, referer = referer, timeout = 30).text
        val json = payload.find(page)?.groupValues?.get(1) ?: return
        val sources = JSONObject(json).optJSONArray("sources") ?: return
        // Origin diambil dari URL embed, bukan mainUrl: satu mesin melayani
        // beberapa domain whitelabel dan path media harus tetap di host asalnya.
        val origin = runCatching { URI(url).let { "${it.scheme}://${it.host}" } }.getOrNull() ?: mainUrl

        val picked = ArrayList<Media>()
        for (i in 0 until sources.length()) {
            val o = sources.optJSONObject(i) ?: continue
            val rel = o.optString("url").replace("\\/", "/")
            if (rel.isBlank() || rel.contains("/audio/")) continue
            val abs = if (rel.startsWith("http")) rel else origin + rel
            val hls = o.optString("kind") == "hls" || abs.contains(".m3u8")
            val height = Regex("""\d{3,4}""").findAll(o.optString("res"))
                .lastOrNull()?.value?.toIntOrNull() ?: 0
            picked.add(Media(abs, hls, height))
        }

        picked.distinctBy { it.url }
            .sortedWith(compareBy({ if (it.hls) 0 else 1 }, { -it.height }))
            .forEach { m ->
                callback.invoke(
                    newExtractorLink(
                        source = name,
                        name = name,
                        url = m.url,
                        type = if (m.hls) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
                    ) {
                        this.referer = "$origin/"
                        this.quality = if (m.height > 0) m.height else Qualities.Unknown.value
                    }
                )
            }
    }

    private data class Media(val url: String, val hls: Boolean, val height: Int)
}

/** icefile.biz.id = mesin yang sama, domain berbeda (mainUrl dicocokkan per prefix). */
class IcefileExtractor : SametvExtractor() {
    override var name = "Icefile"
    override var mainUrl = "https://icefile.biz.id"
}
