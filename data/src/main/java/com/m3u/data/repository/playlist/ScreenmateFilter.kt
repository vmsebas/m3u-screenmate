package com.m3u.data.repository.playlist

/**
 * Filtro de Screenmate (Tesla): al importar un proveedor Xtream solo se guardan
 * las categorías de España y Portugal. Así la app carga mucho menos y no aparecen
 * los miles de canales de otros países.
 *
 * - Directo: categorías que empiezan por "ES - " o "PT - ".
 * - Películas y series: categorías que empiezan por "ESPAÑA" o "PORTUGAL".
 *
 * Los nombres de canal que llevan "4K" se descartan: el chip del Screenmate
 * (Snapdragon 680) no reproduce 4K. (Excepción: alguno mal etiquetado, que se
 * revisará cuando la app compruebe la calidad real de cada versión.)
 */
internal object ScreenmateFilter {
    private val LIVE_PREFIXES = listOf("ES -", "ES-", "PT -", "PT-")
    private val VOD_PREFIXES = listOf("ESPAÑA", "ESPANA", "PORTUGAL", "ES -", "PT -")

    fun allowLiveCategory(category: String?): Boolean {
        val c = category?.trim()?.uppercase() ?: return false
        return LIVE_PREFIXES.any { c.startsWith(it) }
    }

    fun allowVodCategory(category: String?): Boolean {
        val c = category?.trim()?.uppercase() ?: return false
        return VOD_PREFIXES.any { c.startsWith(it) }
    }

    fun allowChannelName(name: String?): Boolean {
        val n = name?.uppercase() ?: return true
        return !Regex("""\b(4K|UHD)\b""").containsMatchIn(n)
    }
}
