package com.example.browser

import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

data class ExtractedArticle(
    val title: String,
    val siteName: String,
    val url: String,
    val cleanText: String,
    val paragraphs: List<String> = emptyList(),
    val imageUrl: String = ""
)

object ArticleExtractor {
    private const val TAG = "ArticleExtractor"
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    /**
     * Extracts article from a remote URL over HTTP/HTTPS
     */
    suspend fun extractFromUrl(url: String): Result<ExtractedArticle> = withContext(Dispatchers.IO) {
        try {
            val formattedUrl = when {
                url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true) -> url
                else -> "https://$url"
            }

            val request = Request.Builder()
                .url(formattedUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
                .build()

            val response = httpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception("Error HTTP ${response.code} al cargar la página"))
            }

            val html = response.body?.string() ?: ""
            if (html.isBlank()) {
                return@withContext Result.failure(Exception("La página no contiene contenido"))
            }

            val article = parseHtmlContent(html, formattedUrl)
            Result.success(article)
        } catch (e: Exception) {
            Log.e(TAG, "Error extracting article from URL: $url", e)
            Result.failure(e)
        }
    }

    /**
     * Parses raw HTML string and extracts clean title, site name, and readable paragraphs.
     */
    fun parseHtmlContent(rawHtml: String, pageUrl: String): ExtractedArticle {
        val host = try {
            Uri.parse(pageUrl).host?.removePrefix("www.") ?: "Web"
        } catch (e: Exception) {
            "Web"
        }

        // 1. Extract Site Name
        val siteNameMatch = Regex("""<meta\s+property=["']og:site_name["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(rawHtml)
            ?: Regex("""<meta\s+name=["']application-name["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(rawHtml)
        val siteName = siteNameMatch?.groupValues?.get(1)?.trim() ?: host

        // 2. Extract Title
        val ogTitleMatch = Regex("""<meta\s+property=["']og:title["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(rawHtml)
            ?: Regex("""<meta\s+name=["']twitter:title["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(rawHtml)
        val h1Match = Regex("""<h1[^>]*>(.*?)</h1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(rawHtml)
        val titleTagMatch = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(rawHtml)

        val rawTitle = ogTitleMatch?.groupValues?.get(1)
            ?: h1Match?.groupValues?.get(1)
            ?: titleTagMatch?.groupValues?.get(1)
            ?: "Artículo de $siteName"

        val cleanTitle = cleanHtmlTags(rawTitle).trim()
            .replace(Regex("""\s*[-|–—]\s*${Pattern.quote(siteName)}.*$""", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { "Artículo de $siteName" }

        // 3. Remove non-content blocks: scripts, styles, header, nav, footer, aside, ads, comments
        var cleanHtml = rawHtml
            .replace(Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex("""<script\b[^<]*(?:(?!<\/script>)<[^<]*)*<\/script>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<style\b[^<]*(?:(?!<\/style>)<[^<]*)*<\/style>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<noscript\b[^<]*(?:(?!<\/noscript>)<[^<]*)*<\/noscript>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<svg\b[^<]*(?:(?!<\/svg>)<[^<]*)*<\/svg>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<nav\b[^<]*(?:(?!<\/nav>)<[^<]*)*<\/nav>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<header\b[^<]*(?:(?!<\/header>)<[^<]*)*<\/header>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<footer\b[^<]*(?:(?!<\/footer>)<[^<]*)*<\/footer>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<aside\b[^<]*(?:(?!<\/aside>)<[^<]*)*<\/aside>""", RegexOption.IGNORE_CASE), "")

        // 4. Try isolating <article> or <main> if present
        val articleMatch = Regex("""<article\b[^>]*>(.*?)</article>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(cleanHtml)
            ?: Regex("""<main\b[^>]*>(.*?)</main>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(cleanHtml)
            ?: Regex("""<div[^>]*(?:class|id)=["'][^"']*(?:post-content|entry-content|article-body|story-body|main-content)[^"']*["'][^>]*>(.*?)</div>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(cleanHtml)

        val targetHtml = articleMatch?.groupValues?.get(1) ?: cleanHtml

        // 5. Extract Article Main Image
        val ogImageMatch = Regex("""<meta\s+property=["']og:image["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(rawHtml)
            ?: Regex("""<meta\s+content=["']([^"']+)["']\s+property=["']og:image["']""", RegexOption.IGNORE_CASE).find(rawHtml)
            ?: Regex("""<meta\s+name=["']twitter:image["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(rawHtml)
            ?: Regex("""<meta\s+content=["']([^"']+)["']\s+name=["']twitter:image["']""", RegexOption.IGNORE_CASE).find(rawHtml)
            ?: Regex("""<meta\s+property=["']twitter:image:src["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(rawHtml)
            ?: Regex("""<link\s+rel=["']image_src["']\s+href=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(rawHtml)

        var rawImageUrl = ogImageMatch?.groupValues?.get(1)?.trim() ?: ""

        if (rawImageUrl.isBlank()) {
            val imgMatch = Regex("""<img\b[^>]*\bsrc=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(targetHtml)
                ?: Regex("""<img\b[^>]*\bsrc=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(cleanHtml)
            rawImageUrl = imgMatch?.groupValues?.get(1)?.trim() ?: ""
        }

        val finalImageUrl = if (rawImageUrl.isNotBlank()) {
            resolveUrl(rawImageUrl, pageUrl)
        } else ""

        // 6. Extract Paragraphs & Headings
        val paragraphRegex = Regex("""<(?:p|h[1-6]|li|blockquote)[^>]*>(.*?)</(?:p|h[1-6]|li|blockquote)>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val paragraphs = mutableListOf<String>()

        paragraphRegex.findAll(targetHtml).forEach { match ->
            val text = cleanHtmlTags(match.groupValues[1]).trim()
            if (text.length >= 25 && !isIgnoredText(text)) {
                paragraphs.add(text)
            }
        }

        val fullText = if (paragraphs.isNotEmpty()) {
            paragraphs.joinToString("\n\n")
        } else {
            val fallback = cleanHtmlTags(targetHtml).lines()
                .map { it.trim() }
                .filter { it.length >= 30 && !isIgnoredText(it) }
            paragraphs.addAll(fallback)
            fallback.joinToString("\n\n")
        }

        return ExtractedArticle(
            title = cleanTitle,
            siteName = siteName,
            url = pageUrl,
            cleanText = fullText.ifBlank { cleanTitle },
            paragraphs = if (paragraphs.isNotEmpty()) paragraphs else listOf(cleanTitle),
            imageUrl = finalImageUrl
        )
    }

    fun resolveUrl(candidate: String, baseUrl: String): String {
        val trimmed = candidate.trim()
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            return trimmed
        }
        if (trimmed.startsWith("//")) {
            return "https:$trimmed"
        }
        return try {
            val baseUri = Uri.parse(baseUrl)
            val scheme = baseUri.scheme ?: "https"
            val host = baseUri.host ?: ""
            if (trimmed.startsWith("/")) {
                "$scheme://$host$trimmed"
            } else {
                val basePath = baseUri.path?.substringBeforeLast('/', "") ?: ""
                "$scheme://$host$basePath/$trimmed"
            }
        } catch (_: Exception) {
            trimmed
        }
    }

    suspend fun extractOgImageFromUrl(url: String): String? = withContext(Dispatchers.IO) {
        try {
            val formattedUrl = if (url.startsWith("http://", true) || url.startsWith("https://", true)) url else "https://$url"
            val request = Request.Builder()
                .url(formattedUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
                .build()
            val response = httpClient.newCall(request).execute()
            if (!response.isSuccessful) return@withContext null
            val html = response.body?.string() ?: return@withContext null
            val ogMatch = Regex("""<meta\s+property=["']og:image["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
                ?: Regex("""<meta\s+content=["']([^"']+)["']\s+property=["']og:image["']""", RegexOption.IGNORE_CASE).find(html)
                ?: Regex("""<meta\s+name=["']twitter:image["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
                ?: Regex("""<meta\s+content=["']([^"']+)["']\s+name=["']twitter:image["']""", RegexOption.IGNORE_CASE).find(html)
                ?: Regex("""<img\b[^>]*\bsrc=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
            val img = ogMatch?.groupValues?.get(1)?.trim() ?: return@withContext null
            if (img.isNotBlank()) resolveUrl(img, formattedUrl) else null
        } catch (_: Exception) {
            null
        }
    }

    private fun isIgnoredText(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("cookie") ||
                lower.contains("politica de privacidad") ||
                lower.contains("todos los derechos reservados") ||
                lower.contains("suscríbete") ||
                lower.contains("iniciar sesión") ||
                lower.contains("newsletter") ||
                lower.contains("compartir en facebook") ||
                lower.contains("compartir en twitter") ||
                lower.contains("advertisement")
    }

    fun cleanHtmlTags(html: String): String {
        return html
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<p\b[^>]*>""", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("""<[^>]+>"""), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace(Regex("""[ \t]+"""), " ")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
    }

    /**
     * JavaScript helper injected into WebView for Readability mode and paragraph clicking
     */
    fun getWebViewReaderScript(): String {
        return """
            (function() {
                if (window.__ttsReaderInitialized) return;
                window.__ttsReaderInitialized = true;
                window.__ttsParagraphReadingEnabled = true;

                window.__setParagraphReadingEnabled = function(enabled) {
                    window.__ttsParagraphReadingEnabled = !!enabled;
                };

                // Style for paragraph click indicator and selection (yellowish background)
                const style = document.createElement('style');
                style.id = '__tts_reader_style';
                style.innerHTML = `
                    .__tts_highlight_p {
                        background-color: rgba(255, 235, 59, 0.4) !important;
                        outline: 2px solid #FBC02D !important;
                        border-radius: 4px !important;
                        transition: all 0.2s ease !important;
                    }
                    p, article p, section p, .entry-content p, li, blockquote, h1, h2, h3, h4, h5, h6 {
                        cursor: pointer !important;
                    }
                `;
                document.head.appendChild(style);

                let currentHighlighted = null;
                let lastTapTime = 0;
                let lastTargetElem = null;
                let singleClickTimer = null;

                window.__highlightParagraph = function(index) {
                    const paras = Array.from(document.querySelectorAll('p, article p, section p, li, blockquote, h1, h2, h3, h4, h5, h6'))
                        .filter(p => (p.innerText || p.textContent || '').trim().length > 5);
                    if (currentHighlighted) {
                        currentHighlighted.classList.remove('__tts_highlight_p');
                    }
                    if (index >= 0 && index < paras.length) {
                        currentHighlighted = paras[index];
                        currentHighlighted.classList.add('__tts_highlight_p');
                        currentHighlighted.scrollIntoView({ behavior: 'smooth', block: 'center' });
                    }
                };

                function processParagraphAction(p, isDoubleClick) {
                    const rawText = (p.innerText || p.textContent || '').trim();
                    if (rawText.length <= 2) return;

                    if (currentHighlighted) {
                        currentHighlighted.classList.remove('__tts_highlight_p');
                    }
                    currentHighlighted = p;
                    currentHighlighted.classList.add('__tts_highlight_p');

                    const paras = Array.from(document.querySelectorAll('p, article p, section p, li, blockquote, h1, h2, h3, h4, h5, h6'))
                        .filter(el => (el.innerText || el.textContent || '').trim().length > 2);
                    let index = paras.indexOf(p);
                    if (index < 0) index = 0;

                    if (window.AndroidTTS) {
                        try {
                            if (isDoubleClick) {
                                if (typeof window.AndroidTTS.onParagraphDoubleClicked === 'function') {
                                    window.AndroidTTS.onParagraphDoubleClicked(index, rawText);
                                } else if (typeof window.AndroidTTS.onParagraphClicked === 'function') {
                                    window.AndroidTTS.onParagraphClicked(index, rawText);
                                }
                            } else {
                                if (typeof window.AndroidTTS.onParagraphSelected === 'function') {
                                    window.AndroidTTS.onParagraphSelected(index, rawText);
                                }
                            }
                        } catch (err) {
                            console.error('TTS invoke error', err);
                        }
                    }
                }

                // Explicit double-click listener
                document.addEventListener('dblclick', function(e) {
                    const p = e.target.closest('p, article p, section p, li, blockquote, h1, h2, h3, h4, h5, h6');
                    if (p) {
                        if (singleClickTimer) {
                            clearTimeout(singleClickTimer);
                            singleClickTimer = null;
                        }
                        processParagraphAction(p, true);
                    }
                }, true);

                // Click listener with double-click detection (< 1000ms)
                document.addEventListener('click', function(e) {
                    const p = e.target.closest('p, article p, section p, li, blockquote, h1, h2, h3, h4, h5, h6');
                    if (!p) return;

                    const now = Date.now();
                    const isDouble = (lastTargetElem === p && (now - lastTapTime) < 1000);
                    lastTapTime = now;
                    lastTargetElem = p;

                    if (isDouble) {
                        if (singleClickTimer) {
                            clearTimeout(singleClickTimer);
                            singleClickTimer = null;
                        }
                        processParagraphAction(p, true);
                    } else {
                        if (singleClickTimer) {
                            clearTimeout(singleClickTimer);
                        }
                        singleClickTimer = setTimeout(function() {
                            processParagraphAction(p, false);
                            singleClickTimer = null;
                        }, 350);
                    }
                }, true);

                window.__extractFullPageArticle = function() {
                    const title = document.querySelector('h1')?.innerText || document.title || 'Artículo Web';
                    const paras = Array.from(document.querySelectorAll('p'))
                        .map(p => p.innerText.trim())
                        .filter(t => t.length > 25);
                    const fullText = paras.join('\n\n');
                    return JSON.stringify({
                        title: title.trim(),
                        fullText: fullText,
                        paragraphs: paras
                    });
                };
            })();
        """.trimIndent()
    }
}
