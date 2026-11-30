package fr.positiveactu.app.data.network

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode

/**
 * Conversion HTML → texte lisible, sans dépendance Android (testable sur JVM).
 *
 * Deux usages :
 *  - [cleanHtml] : nettoyer le HTML fourni par un flux RSS (content:encoded / description) ;
 *  - [extractArticleText] : extraire le corps d'une page d'article en sélectionnant
 *    le conteneur principal propre à chaque source ([NewsSource.contentSelectors]).
 */
object HtmlTextExtractor {

    private const val MIN_ARTICLE_CHARS = 200

    /** Sélecteurs génériques utilisés si aucun sélecteur spécifique ne donne de résultat. */
    private val GENERIC_SELECTORS = listOf(
        "[itemprop=articleBody]",
        ".entry-content",
        ".post-content",
        ".article-content",
        ".article-body",
        "article",
        "main"
    )

    /** Éléments parasites retirés du conteneur avant extraction. */
    private val NOISE_SELECTORS = listOf(
        "script", "style", "noscript", "iframe", "form", "button", "input",
        "select", "textarea", "svg", "video", "audio", "canvas",
        "nav", "header", "footer", "aside", "figure", "figcaption",
        ".ads", "[class*=advert]", "[id*=advert]",
        "[class*=share]", "[class*=sharedaddy]", "[class*=addtoany]",
        ".td-a-rec", ".a2a_kit", "[class*=newsletter]", "[class*=related]",
        "[class*=breadcrumb]", "[class*=cookie]", "[class*=comments]",
        "[class*=read-more]", "[class*=readmore]"
    ).joinToString(",")

    private val FEED_FOOTER = Regex(
        "(?im)^\\s*(?:the post|l['’]article|cet article).*(?:appeared first on|est apparu en premier sur|a été publié en premier sur).*$"
    )

    private val TRUNCATION_MARKER = Regex("\\s*\\[(?:\\.\\.\\.|…|&#8230;)]\\s*$")

    /**
     * Nettoie le HTML d'un flux RSS : conserve les paragraphes, retire les pieds
     * de flux ajoutés par les CMS et les marqueurs de troncature.
     */
    fun cleanHtml(html: String): String {
        if (html.isBlank()) return ""
        val body = try {
            Jsoup.parseBodyFragment(html).body()
        } catch (e: Exception) {
            return stripFeedBoilerplate(html)
        }
        return stripFeedBoilerplate(toPlainText(body))
    }

    /**
     * Extrait le texte du corps d'une page d'article.
     * [sourceSelectors] sont essayés avant les sélecteurs génériques.
     * Retourne `null` si aucun conteneur crédible n'est trouvé.
     */
    fun extractArticleText(html: String, sourceSelectors: List<String> = emptyList()): String? {
        if (html.isBlank()) return null

        val document = try {
            Jsoup.parse(html)
        } catch (e: Exception) {
            return null
        }
        document.select("script,style,noscript").remove()

        val selectors = (sourceSelectors + GENERIC_SELECTORS).distinct()
        val container = selectors.asSequence()
            .mapNotNull { selector -> runCatching { document.selectFirst(selector) }.getOrNull() }
            .firstOrNull { it.text().length >= MIN_ARTICLE_CHARS }
            ?: return null

        val text = toPlainText(container)
        return text.takeIf { it.length >= MIN_ARTICLE_CHARS }
    }

    /** Convertit un élément HTML en texte, un paragraphe par bloc. */
    fun toPlainText(root: Element): String {
        root.select(NOISE_SELECTORS).remove()

        root.select("br").forEach { it.after(TextNode("\n")) }
        root.select("hr").forEach { it.after(TextNode("\n\n")) }
        root.select("li").forEach { it.prependText("• ") }
        root.select("p,h1,h2,h3,h4,h5,h6,li,blockquote,tr,div,section,article")
            .forEach { it.appendText("\n\n") }

        return normalizeText(root.wholeText())
    }

    private fun stripFeedBoilerplate(text: String): String {
        return text
            .replace(FEED_FOOTER, "")
            // Un marqueur de troncature devient une ellipse, pour que l'extrait
            // ne semble pas se terminer au milieu d'une phrase.
            .replace(TRUNCATION_MARKER, " …")
            .replace(Regex("\\s+…"), " …")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun normalizeText(raw: String): String {
        return raw
            .replace('\u00A0', ' ')
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lines().joinToString("\n") { it.trim() }
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }
}
