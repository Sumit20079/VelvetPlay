package com.music.velvet

/**
 * The language of a song, judged by its name: YouTube Music never says. Script
 * settles most of it. Hindi, Bengali and Punjabi titles are as often as not
 * written in English letters, so those go by words that turn up in titles.
 */
enum class Tongue(val label: String, private val script: IntRange? = null, private vararg val words: String) {
    BENGALI(
        "Bengali", 0x0980..0x09FF, "ami", "amar", "amake", "amay", "tumi", "tomar", "tomay", "tomake", "bhalobasha", "bhalobashi", "bhalo", "mon", "moner", "keno",
        "ekta", "ekla", "akash", "brishti", "bristi", "jodi", "jabe", "jabo", "ache", "nei", "gaan", "shudhu", "sudhu", "hoye", "tui", "tor", "ektu", "bangla", "boshonto", "kothay", "phire", "aaji", "aji",
    ),
    HINDI(
        "Hindi", 0x0900..0x097F, "tum", "tu", "tera", "tere", "teri", "mera", "mere", "meri", "hai", "hain", "hoon", "dil", "ishq", "pyaar", "pyar", "kya", "nahi", "nahin", "mein", "main", "aur", "ke", "ki", "ka",
        "se", "ko", "jaan", "zindagi", "saath", "raat", "aaj", "kabhi", "kahani", "yaad", "yaadein", "sajna", "piya", "saiyaan", "mohabbat", "bekhayali", "dhun", "hum", "tujhe", "mujhe", "chahiye", "khuda", "jeene", "channa", "raataan", "phir", "bin", "hi", "ho", "na", "jo", "ye", "yeh", "woh", "toh", "bhi", "ab", "kar", "aashiqui", "aankhon", "baadal", "barse", "hindi", "bollywood",
    ),
    PUNJABI("Punjabi", 0x0A00..0x0A7F, "jatt", "kudi", "munda", "gabru", "yaar", "sohneya", "sohniye", "naal", "vich", "punjabi", "jatti", "nakhra", "pind", "tenu", "mainu", "lagdi", "kinna"),
    TAMIL("Tamil", 0x0B80..0x0BFF, "tamil", "kadhal", "unnai", "enna", "naan", "vaa", "kannamma", "anbe", "uyire", "nenjame"),
    TELUGU("Telugu", 0x0C00..0x0C7F, "telugu", "nuvvu", "neevu", "prema", "manasa", "nee", "cheliya", "samajavaragamana", "naa"),
    MALAYALAM("Malayalam", 0x0D00..0x0D7F, "malayalam", "pranayam", "njan", "ente", "mazha"),
    MARATHI("Marathi", null, "marathi", "majha", "mazha", "tula", "zingaat", "jeev"),
    KOREAN("Korean", 0xAC00..0xD7AF, "kpop", "k-pop"),
    JAPANESE("Japanese", 0x3040..0x30FF, "jpop", "j-pop", "anime"),
    ARABIC("Arabic", 0x0600..0x06FF, "habibi", "yalla"),
    SPANISH("Spanish", null, "el", "mi", "te", "amor", "corazon", "corazón", "quiero", "contigo", "noche", "vida", "bebé", "reggaeton", "una", "los", "las"),
    ENGLISH("English");

    /** How a phone's speech typing names it. */
    val tag: String get() = when (this) {
        BENGALI -> "bn-IN"; HINDI -> "hi-IN"; PUNJABI -> "pa-Guru-IN"; TAMIL -> "ta-IN"; TELUGU -> "te-IN"; MALAYALAM -> "ml-IN"; MARATHI -> "mr-IN"
        KOREAN -> "ko-KR"; JAPANESE -> "ja-JP"; ARABIC -> "ar-SA"; SPANISH -> "es-ES"; ENGLISH -> "en-IN"
    }

    companion object {
        fun of(title: String, credit: String = ""): Tongue {
            // Marathi is written in the same letters as Hindi: only a word can tell them apart.
            entries.firstOrNull { t -> t.script != null && title.any { it.code in t.script } }?.let { return it }
            // A title in English letters by somebody credited in their own.
            entries.firstOrNull { t -> t.script != null && credit.any { it.code in t.script } }?.let { return it }
            val words = title.lowercase().split(Regex("[^\\p{L}-]+")).filter { it.isNotEmpty() }.distinct()
            val hits = entries.associateWith { t -> words.count { it in t.words } }.filterValues { it > 0 }
            // One short common word on its own proves little ("Main Street", "Mon Amour"), unless it is most of the title.
            val best = hits.maxByOrNull { it.value } ?: return ENGLISH
            val telling = words.any { it in best.key.words && it.length > (if (words.size <= 2) 2 else 4) }
            return if (best.value >= 2 || telling) best.key else ENGLISH
        }
    }
}

/** What a song is for, where its name or its album says so. */
enum class Mood(val label: String, private vararg val words: String) {
    CALM("Calm", "lofi", "lo-fi", "acoustic", "chill", "relax", "calm", "unplugged", "piano", "ambient", "soft", "slowed", "rain", "raindrops", "peaceful"),
    SAD("Sad", "sad", "broken", "heartbreak", "alone", "cry", "tears", "goodbye", "lonely", "bewafa", "judaai", "lost"),
    LOVE("Romantic", "love", "romantic", "ishq", "pyaar", "pyar", "mohabbat", "bhalobasha", "valentine", "kiss", "darling", "amor", "wedding"),
    PARTY("Party", "party", "dance", "dj", "remix", "club", "bass", "edm", "bhangra", "nachle", "disco", "mashup"),
    WORKOUT("Workout", "workout", "gym", "phonk", "beast", "run", "power", "fight", "warrior", "motivation", "hardstyle"),
    FOCUS("Focus", "focus", "study", "instrumental", "classical", "concentration", "bgm", "theme", "soundtrack", "sitar", "flute"),
    OLD("Old favourites", "80s", "90s", "70s", "60s", "retro", "remastered", "classic", "evergreen", "golden", "oldies"),
    DEVOTIONAL("Devotional", "bhajan", "aarti", "kirtan", "mantra", "krishna", "shiva", "ganesh", "worship", "gospel", "naat", "qawwali", "rabindra", "durga");

    companion object {
        fun of(title: String, album: String? = null): Set<Mood> {
            val words = "$title ${album.orEmpty()}".lowercase().split(Regex("[^\\p{L}\\p{N}-]+")).toHashSet()
            return entries.filterTo(LinkedHashSet()) { mood -> mood.words.any { it in words } }
        }
    }
}
