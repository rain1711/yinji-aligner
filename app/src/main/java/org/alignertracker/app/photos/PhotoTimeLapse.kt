package org.alignertracker.app.photos

import android.util.Base64
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.alignertracker.app.domain.PhotoMetadata

/** Self-contained offline HTML time-lapse: accessible controls, no remote resources or upload. */
object PhotoTimeLapse {
    fun export(
        photos: List<PhotoMetadata>,
        store: PhotoStore,
        zone: ZoneId,
        locale: Locale = Locale.getDefault(),
    ): String {
        require(photos.size in 2..100) { "Choose between 2 and 100 photos for a time-lapse." }
        var encodedSize = 0L
        val frames =
            photos.sortedWith(compareBy({ it.capturedAt }, { it.id })).map { photo ->
                val bytes = store.file(requireNotNull(photo.ownedFileName)).readBytes()
                encodedSize += ((bytes.size.toLong() + 2) / 3) * 4 + 128
                require(encodedSize <= 16L * 1024 * 1024) {
                    "Time-lapse is larger than 16 MiB. Select fewer photos."
                }
                require(PhotoStore.sha256(bytes) == photo.sha256) {
                    "A photo is missing or damaged."
                }
                val date =
                    DateTimeFormatter.ISO_LOCAL_DATE.format(
                        Instant.ofEpochMilli(photo.capturedAt).atZone(zone)
                    )
                "{src:'data:image/jpeg;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}',date:'$date'}"
            }
        require(frames.sumOf { it.length.toLong() } <= 16L * 1024 * 1024) {
            "Time-lapse is larger than 16 MiB. Select fewer photos."
        }
        val zh = locale.language.equals("zh", ignoreCase = true)
        val langAttr = if (zh) "zh-Hans" else "en"
        val title = if (zh) "隐迹 · 微笑进度延时动画" else "Yinji · Progress photo time-lapse"
        val heading = if (zh) "隐迹 · 矫正进度延时对比" else "Progress photo time-lapse"
        val subtitle =
            if (zh) "个人矫正变化照片，无任何医疗诊断分析。本文件仅包含你的本地照片，可完全离线播放。"
            else
                "Personal photographs, without diagnostic analysis. This file contains private images and works offline."
        val altPrefix = if (zh) "矫正进度照片 " else "Progress photograph "
        val playText = if (zh) "播放" else "Play"
        val pauseText = if (zh) "暂停" else "Pause"
        val frameLabel = if (zh) "进度" else "Frame"
        return """<!doctype html><html lang="$langAttr"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; style-src 'unsafe-inline'; script-src 'unsafe-inline'"><title>$title</title><style>body{font:1.05rem/1.5 -apple-system,BlinkMacSystemFont,'PingFang SC',system-ui,sans-serif;max-width:56rem;margin:auto;padding:1.25rem;background:#0D151E;color:#F0F6FC}h1{font-size:1.5rem;margin-bottom:.35rem}p{color:#94A3B8}img{width:100%;max-height:68vh;object-fit:contain;border-radius:16px;background:#15202B}button{min-height:48px;padding:0 1.4rem;border:none;border-radius:999px;background:#38BDF8;color:#082F49;font-weight:600;cursor:pointer;margin:.5rem .5rem .5rem 0}input{min-height:48px;width:62%;vertical-align:middle;accent-color:#38BDF8}#date{color:#E2E8F0;font-weight:500}</style><h1>$heading</h1><p>$subtitle</p><img id="frame" alt="$altPrefix"><p id="date" aria-live="polite"></p><button id="play">$playText</button><label>$frameLabel <input id="position" type="range" min="0" max="${frames.lastIndex}" value="0"></label><script>const frames=[${frames.joinToString(",")}];let timer=null;const image=document.getElementById('frame'),date=document.getElementById('date'),position=document.getElementById('position'),play=document.getElementById('play');function show(){const f=frames[Number(position.value)];image.src=f.src;image.alt='$altPrefix'+f.date;date.textContent=f.date+' · '+(Number(position.value)+1)+' / '+frames.length;}position.oninput=show;play.onclick=()=>{if(timer){clearInterval(timer);timer=null;play.textContent='$playText';}else{play.textContent='$pauseText';timer=setInterval(()=>{position.value=(Number(position.value)+1)%frames.length;show();},1000);}};show();</script></html>"""
    }
}
