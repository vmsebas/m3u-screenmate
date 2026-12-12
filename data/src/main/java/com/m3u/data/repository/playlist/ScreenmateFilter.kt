package com.m3u.data.repository.playlist

/**
 * Filtro de Screenmate (Tesla) para proveedores Xtream.
 *
 * Directo:
 *  - Solo categorías de España ("ES - ") y Portugal ("PT - ").
 *  - Sin versiones 4K/UHD (el Snapdragon 680 no las reproduce).
 *  - Una sola versión de cada canal: la más ligera (SD > normal > HD > FHD).
 *  - Categorías principales a la vista (TDT, fútbol/deportes, DAZN, motor y Portugal básico);
 *    todo lo demás se junta en una sola carpeta "OTROS".
 *
 * Películas y series: solo "ESPAÑA" / "PORTUGAL".
 *
 * Nunca se guardan aquí datos del proveedor: servidor, usuario y contraseña van en la app.
 */
internal object ScreenmateFilter {
    const val DEFAULT_USER_AGENT = "ExoPlayerLib/2.19.1"
    const val OTHERS = "OTROS"
    /** Segunda versión de cada canal principal, por si la primera falla. */
    const val BACKUP = "RESERVA"

    private val LIVE_PREFIXES = listOf("ES -", "ES-", "PT -", "PT-")
    private val VOD_PREFIXES = listOf("ESPAÑA", "ESPANA", "PORTUGAL", "ES -", "PT -")

    /** Pestañas que quedan a la vista, en este orden. Todo lo demás va a OTROS. */
    private val MAIN_CATEGORIES = listOf(
        "España",
        "Portugal",
        "Portugal Notícias",
        "Portugal Desportos",
        "Fútbol",
        "Fórmula 1",
        "MotoGP",
    )

    private val QUALITY_TOKENS = Regex("""\b(FHD|UHD|HDR|HD|SD|4K|HEVC|H265|1080P?|720P?)\b""", RegexOption.IGNORE_CASE)
    private val COUNTRY_TAG = Regex("""^\s*\|[A-Z]{2}\|\s*""")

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
        // 4K/UHD/HDR: el chip no los reproduce. "En pruebas": emisiones inestables del proveedor.
        return !Regex("""\b(4K|UHD|HDR)\b|EN PRUEBAS""").containsMatchIn(n)
    }

    /** Título limpio para la pantalla: "|ES| La 1 FHD" -> "La 1 FHD". */
    fun cleanTitle(name: String?): String = name.orEmpty().replace(COUNTRY_TAG, "").trim()

    /** Orden de las pestañas: primero las principales en este orden, luego RESERVA y al final OTROS. */
    fun categoryOrder(category: String): Int {
        val upper = category.uppercase()
        if (category == BACKUP) return 1000
        if (category == OTHERS) return 1001
        val i = MAIN_CATEGORIES.indexOfFirst { it.uppercase() == upper }
        return if (i >= 0) i else 999
    }

    /** Canales de la TDT que se quedan a la vista (nacionales y la Gallega). El resto de la TDT va a OTROS. */
    private val TDT_NATIONAL = setOf(
        "LA1", "LA2", "ANTENA3", "CUATRO", "TELECINCO", "LASEXTA", "24HORAS",
        "CLAN", "TELEDEPORTE", "NEOX", "NOVA", "MEGA", "A3SERIES", "FDF", "ENERGY",
        "DIVINITY", "BEMAD", "TEN", "TRECE", "DMAX", "PARAMOUNTCHANNEL",
        "GALICIATV", "GALICIATV2", "TVG",
    )

    /** Guías mal enlazadas por el proveedor: id del canal -> id que sí existe en su guía. */
    private val EPG_FIXES = mapOf(
        "TVG - TV Galicia" to "TVG",
    )

    fun fixEpgId(epgChannelId: String?): String? = epgChannelId?.let { EPG_FIXES[it.trim()] ?: it }

    /**
     * Pestaña en la que se guarda cada canal de directo:
     *  - España: TDT nacional y la Gallega.
     *  - Portugal / Portugal Notícias / Portugal Desportos.
     *  - Fórmula 1: los canales DAZN F1 (sin cámaras a bordo ni audios de F1TV).
     *  - MotoGP: los canales DAZN MotoGP en directo (sin repeticiones).
     *  - Fútbol: todo el fútbol español e internacional junto (sin repeticiones).
 *  - Todo lo demás (DAZN eventos, niños, música...): OTROS.
     */
    fun liveCategory(original: String?, channelName: String? = null): String {
        val upper = original?.trim()?.uppercase().orEmpty()
        val name = channelName?.uppercase().orEmpty()
        val base = baseName(channelName)
        return when {
            upper.startsWith("ES - TDT") && base in TDT_NATIONAL -> "España"
            upper.startsWith("PT - GENERALISTAS") -> "Portugal"
            upper.startsWith("PT - NOTÍCIAS") || upper.startsWith("PT - NOTICIAS") -> "Portugal Notícias"
            upper.startsWith("PT - DESPORTOS") -> "Portugal Desportos"
            upper.startsWith("ES - FORMULA 1") && "DAZN F1" in name -> "Fórmula 1"
            upper.startsWith("ES") && !upper.contains("REPLAY") && !upper.contains("REPECTICION") &&
                Regex("""FUTBOL|LALIGA|LIGA DE CAMPEONES|SEGUNDA FEDERACION|DAZN (SERIE A|BUNDESLIGA|PREMIER|LIGUE)""").containsMatchIn(upper) -> "Fútbol"
            upper.startsWith("ES") && !upper.contains("REPLAY") && Regex("""MOTO\s?GP""").containsMatchIn(name) -> "MotoGP"
            else -> OTHERS
        }
    }

    /** Nombre del canal sin país ni calidad: "|ES| La 1 FHD" -> "LA 1". */
    fun baseName(name: String?): String = name.orEmpty()
        .replace(COUNTRY_TAG, "")
        .replace(QUALITY_TOKENS, "")
        .replace(Regex("""[\s\-]+"""), "")
        .uppercase()

    /** Cuanto menor, más ligera: SD < normal < HD < FHD < HDR. */
    fun weight(name: String?): Int {
        val n = name.orEmpty().uppercase()
        return when {
            Regex("""\bHEVC\b|\bH265\b""").containsMatchIn(n) -> 5 // HEVC: más pesado para el chip, solo como reserva
            Regex("""\bSD\b""").containsMatchIn(n) -> 0
            Regex("""\bHDR\b""").containsMatchIn(n) -> 4
            Regex("""\bFHD\b|\b1080P?\b""").containsMatchIn(n) -> 3
            Regex("""\bHD\b|\b720P?\b""").containsMatchIn(n) -> 2
            else -> 1
        }
    }
}
