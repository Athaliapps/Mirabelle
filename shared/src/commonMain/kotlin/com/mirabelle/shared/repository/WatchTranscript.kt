package com.mirabelle.shared.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

internal expect suspend fun readWatchTranscript(videoId: String): String?

internal fun watchAddress(id: String): String {
    require(Regex("[a-zA-Z0-9_-]{11}").matches(id))
    return "https://www.youtube.com/watch?v=$id&hl=en&app=desktop"
}

internal suspend fun readTranscriptPanel(
    videoId: String,
    evaluate: suspend (String) -> String?,
): String? {
    val script = transcriptScript.replace("__VIDEO_ID__", videoId)
    var last: String? = null
    repeat(36) {
        delay(500)
        val result = evaluate(script)
        if (result == "blocked") return null
        if (!result.isNullOrEmpty() && result.length <= 1_000_000) {
            if (last == result) return result
            last = result
        }
    }
    return null
}

internal suspend fun optionalTranscript(read: suspend () -> String?): String? =
    try {
        read()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

// Read only the transcript panel for the requested public watch page.
private val transcriptScript =
    """
    (() => {
        if (location.href === 'about:blank') return '';
        if (location.origin !== 'https://www.youtube.com' || location.pathname !== '/watch' ||
            new URL(location.href).searchParams.get('v') !== '__VIDEO_ID__') return 'blocked';
        const expand = document.querySelector('#description-inline-expander #expand');
        if (expand && !expand.hasAttribute('data-mirabelle-expanded')) {
            expand.setAttribute('data-mirabelle-expanded','1');
            expand.click();
        }
        const lines = document.querySelectorAll('macro-markers-panel-item-view-model, ytd-transcript-segment-renderer');
        const events = [];
        for (const row of lines) {
            const time = row.querySelector('.ytwTranscriptSegmentViewModelTimestamp, .segment-timestamp');
            const segment = row.querySelector('.ytAttributedStringHost, .segment-text');
            if (!time || !segment) continue;
            const stamp = time.textContent.trim();
            if (!/^(?:\d+:)?\d{1,2}:\d{2}$/.test(stamp)) continue;
            const tStartMs = stamp.split(':').reduce((n,x) => n*60+Number(x),0)*1000;
            const utf8 = segment.textContent.trim();
            if (!utf8 || utf8.length > 4000) continue;
            events.push({tStartMs, segs:[{utf8}]});
            if (events.length > 2000) return 'blocked';
        }
        if (events.length) return JSON.stringify({events});
        const show=document.querySelector('button[aria-label="Show transcript"]');
        if (show && !show.hasAttribute('data-mirabelle-read')) {
            show.setAttribute('data-mirabelle-read','1');
            show.click();
        }
        return '';
    })()
    """
        .trimIndent()
