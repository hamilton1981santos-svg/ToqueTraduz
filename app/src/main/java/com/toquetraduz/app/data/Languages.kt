package com.toquetraduz.app.data

object Languages {
    val AUTO = LanguageOption(
        code = "auto",
        namePt = "Detectar idioma",
        nativeName = "Auto",
        flag = "🌐",
        ttsTag = "en-US"
    )

    val ALL: List<LanguageOption> = listOf(
        LanguageOption("pt", "Português", "Português", "🇧🇷", "pt-BR", "pt"),
        LanguageOption("en", "Inglês", "English", "🇺🇸", "en-US", "en"),
        LanguageOption("es", "Espanhol", "Español", "🇪🇸", "es-ES", "es"),
        LanguageOption("fr", "Francês", "Français", "🇫🇷", "fr-FR", "fr"),
        LanguageOption("de", "Alemão", "Deutsch", "🇩🇪", "de-DE", "de"),
        LanguageOption("it", "Italiano", "Italiano", "🇮🇹", "it-IT", "it"),
        LanguageOption("ja", "Japonês", "日本語", "🇯🇵", "ja-JP", "ja"),
        LanguageOption("ko", "Coreano", "한국어", "🇰🇷", "ko-KR", "ko"),
        LanguageOption("zh-CN", "Chinês (Simplificado)", "简体中文", "🇨🇳", "zh-CN", "zh"),
        LanguageOption("zh-TW", "Chinês (Tradicional)", "繁體中文", "🇹🇼", "zh-TW", "zh"),
        LanguageOption("ru", "Russo", "Русский", "🇷🇺", "ru-RU", "ru"),
        LanguageOption("ar", "Árabe", "العربية", "🇸🇦", "ar-SA", "ar"),
        LanguageOption("hi", "Hindi", "हिन्दी", "🇮🇳", "hi-IN", "hi"),
        LanguageOption("nl", "Holandês", "Nederlands", "🇳🇱", "nl-NL", "nl"),
        LanguageOption("pl", "Polonês", "Polski", "🇵🇱", "pl-PL", "pl"),
        LanguageOption("sv", "Sueco", "Svenska", "🇸🇪", "sv-SE", "sv"),
        LanguageOption("no", "Norueguês", "Norsk", "🇳🇴", "nb-NO", "no"),
        LanguageOption("da", "Dinamarquês", "Dansk", "🇩🇰", "da-DK", "da"),
        LanguageOption("fi", "Finlandês", "Suomi", "🇫🇮", "fi-FI", "fi"),
        LanguageOption("tr", "Turco", "Türkçe", "🇹🇷", "tr-TR", "tr"),
        LanguageOption("uk", "Ucraniano", "Українська", "🇺🇦", "uk-UA", "uk"),
        LanguageOption("el", "Grego", "Ελληνικά", "🇬🇷", "el-GR", "el"),
        LanguageOption("he", "Hebraico", "עברית", "🇮🇱", "he-IL", "he"),
        LanguageOption("cs", "Tcheco", "Čeština", "🇨🇿", "cs-CZ", "cs"),
        LanguageOption("ro", "Romeno", "Română", "🇷🇴", "ro-RO", "ro"),
        LanguageOption("hu", "Húngaro", "Magyar", "🇭🇺", "hu-HU", "hu"),
        LanguageOption("vi", "Vietnamita", "Tiếng Việt", "🇻🇳", "vi-VN", "vi"),
        LanguageOption("th", "Tailandês", "ไทย", "🇹🇭", "th-TH", "th"),
        LanguageOption("id", "Indonésio", "Bahasa Indonesia", "🇮🇩", "id-ID", "id"),
        LanguageOption("ms", "Malaio", "Bahasa Melayu", "🇲🇾", "ms-MY", "ms"),
        LanguageOption("tl", "Filipino (Tagalog)", "Tagalog", "🇵🇭", "fil-PH", "tl"),
        LanguageOption("ca", "Catalão", "Català", "🇪🇸", "ca-ES", "ca"),
        LanguageOption("hr", "Croata", "Hrvatski", "🇭🇷", "hr-HR", "hr"),
        LanguageOption("sk", "Eslovaco", "Slovenčina", "🇸🇰", "sk-SK", "sk"),
        LanguageOption("bg", "Búlgaro", "Български", "🇧🇬", "bg-BG", "bg"),
        LanguageOption("sl", "Esloveno", "Slovenščina", "🇸🇮", "sl-SI", "sl"),
        LanguageOption("sr", "Sérvio", "Српски", "🇷🇸", "sr-RS", null),
        LanguageOption("fa", "Persa", "فارسی", "🇮🇷", "fa-IR", "fa"),
        LanguageOption("ur", "Urdu", "اردو", "🇵🇰", "ur-PK", "ur"),
        LanguageOption("bn", "Bengali", "বাংলা", "🇧🇩", "bn-IN", "bn"),
        LanguageOption("ta", "Tâmil", "தமிழ்", "🇮🇳", "ta-IN", "ta"),
        LanguageOption("te", "Telugu", "తెలుగు", "🇮🇳", "te-IN", "te"),
        LanguageOption("mr", "Marata", "मराठी", "🇮🇳", "mr-IN", "mr"),
        LanguageOption("gu", "Guzerate", "ગુજરાતી", "🇮🇳", "gu-IN", "gu"),
        LanguageOption("sw", "Suaíli", "Kiswahili", "🇰🇪", "sw-KE", "sw"),
        LanguageOption("af", "Africâner", "Afrikaans", "🇿🇦", "af-ZA", "af"),
        LanguageOption("la", "Latim", "Latina", "🏛️", "la", null),
        LanguageOption("eo", "Esperanto", "Esperanto", "🌍", "eo", "eo"),
        LanguageOption("et", "Estoniano", "Eesti", "🇪🇪", "et-EE", "et"),
        LanguageOption("lv", "Letão", "Latviešu", "🇱🇻", "lv-LV", "lv"),
        LanguageOption("lt", "Lituano", "Lietuvių", "🇱🇹", "lt-LT", "lt"),
        LanguageOption("is", "Islandês", "Íslenska", "🇮🇸", "is-IS", "is"),
        LanguageOption("ga", "Irlandês", "Gaeilge", "🇮🇪", "ga-IE", "ga"),
        LanguageOption("cy", "Galês", "Cymraeg", "🏴", "cy-GB", "cy"),
        LanguageOption("gl", "Galego", "Galego", "🇪🇸", "gl-ES", "gl"),
        LanguageOption("eu", "Basco", "Euskara", "🇪🇸", "eu-ES", null)
    )

    private val byCode: Map<String, LanguageOption> =
        (listOf(AUTO) + ALL).associateBy { it.code.lowercase() }

    fun findByCode(code: String?): LanguageOption {
        if (code.isNullOrBlank()) return AUTO
        val normalized = code.trim().lowercase()
        byCode[normalized]?.let { return it }
        if (normalized == "zh") return byCode["zh-cn"] ?: AUTO
        if (normalized == "pt-br" || normalized == "pt-pt") return byCode["pt"] ?: AUTO
        if (normalized == "he" || normalized == "iw") return byCode["he"] ?: AUTO
        if (normalized == "fil") return byCode["tl"] ?: AUTO
        val prefix = normalized.substringBefore('-')
        return byCode[prefix] ?: LanguageOption(
            code = code,
            namePt = code.uppercase(),
            nativeName = code.uppercase(),
            flag = "🌐",
            ttsTag = code
        )
    }

    fun normalizeForTranslate(code: String): String {
        return when (code.lowercase()) {
            "iw" -> "he"
            "zh" -> "zh-CN"
            "fil" -> "tl"
            else -> code
        }
    }

    fun normalizeForMlKit(code: String): String? {
        val option = findByCode(code)
        return option.mlKitCode
    }
}
