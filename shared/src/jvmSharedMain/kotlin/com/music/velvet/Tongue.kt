package com.music.velvet

import com.music.bitchord.data.model.Song

/**
 * The language of a song, judged by its name and by whose it is: YouTube Music
 * never says. Script settles some of it. Hindi, Bengali and Punjabi titles are
 * as often as not written in English letters, so those go by words that turn up
 * in titles, and by what whoever made the song is known to sing in.
 */
enum class Tongue(val label: String, private val script: IntRange? = null, private vararg val words: String) {
    BENGALI(
        "Bengali", 0x0980..0x09FF, "ami", "amar", "amake", "amay", "tumi", "tomar", "tomay", "tomake", "bhalobasha", "bhalobashi", "bhalo", "mon", "moner", "keno",
        "ekta", "ekla", "akash", "brishti", "bristi", "jodi", "jabe", "jabo", "ache", "nei", "gaan", "shudhu", "sudhu", "hoye", "tui", "tor", "ektu", "bangla", "boshonto", "kothay", "phire", "aaji", "aji",
        "aamar", "aami", "tumhi", "toke", "tore", "mone", "majhi", "keu", "ore", "oi", "baro", "boro", "eka", "chokh", "chokhe", "kore", "bhule", "bhule", "kotha", "kothaye", "bojhena", "bujhi", "shey", "jani", "jaani", "bolo", "bol", "dao", "dey", "geche", "gelo", "hobe", "holo", "habe", "bhalobese", "bhalobasa", "valobasha", "valobashi", "porena", "pore", "prane", "pran", "poran", "ghum", "ghore", "raater", "raate", "rater", "megh", "megher", "nodi", "dure", "kichhu", "kichu", "amra", "tomra", "tara", "ele", "elo", "esho", "eso", "bondhu", "pakhi", "phul", "bhanga", "shon", "shono", "thakbo", "chai", "jaay", "mayabi", "manush",
    ),
    HINDI(
        "Hindi", 0x0900..0x097F, "tum", "tu", "tera", "tere", "teri", "mera", "mere", "meri", "hai", "hain", "hoon", "dil", "ishq", "pyaar", "pyar", "kya", "nahi", "nahin", "mein", "main", "aur", "ke", "ki", "ka",
        "se", "ko", "jaan", "zindagi", "saath", "raat", "aaj", "kabhi", "kahani", "yaad", "yaadein", "sajna", "piya", "saiyaan", "mohabbat", "bekhayali", "dhun", "hum", "tujhe", "mujhe", "chahiye", "khuda", "jeene", "channa", "raataan", "phir", "bin", "hi", "ho", "na", "jo", "ye", "yeh", "woh", "toh", "bhi", "ab", "kar", "aashiqui", "aankhon", "baadal", "barse", "hindi", "bollywood",
        "ek", "naya", "nayi", "jara", "udi", "uda", "sahiba", "banno", "tumhe", "tumhare", "hamari", "humein", "hamein", "apna", "apni", "sanam", "jaana", "jana", "janam", "ishqa", "mausam", "safar", "sapna", "sapne", "duniya", "deewana", "deewani", "nazar", "pehli", "pehla", "chand", "sitare", "raahi", "bhar", "kuch", "kuchh", "itna", "kitna", "kaise", "kaisi", "aisa", "jaisa", "wala", "wali", "jaa", "lagi", "laga", "aayi", "aaya", "gaya", "gayi", "rang", "saawan", "sajan", "chaleya", "dilbar", "dilruba", "silsila", "dastak", "poocho", "raste", "manzil", "khwab", "waqt", "sukoon", "tanha", "judaa", "bewafa", "wafa", "teriyaan", "meriyaan",
    ),
    PUNJABI("Punjabi", 0x0A00..0x0A7F, "jatt", "kudi", "munda", "gabru", "yaar", "sohneya", "sohniye", "naal", "nal", "ni", "nu", "sadi", "sada", "mehnga", "geya", "gal", "gallan", "jatta", "kangana", "jogi", "vich", "punjabi", "jatti", "nakhra", "pind", "tenu", "mainu", "lagdi", "kinna"),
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
        /** The language of a song called [title] by whoever [credit] names. Where neither says, English. */
        fun of(title: String, credit: String = ""): Tongue {
            byScript(title)?.let { return it }
            byScript(credit)?.let { return it }
            val words = wordsOf(title)
            val named = byWords(words)
            val sung = Singers.of(credit)
            // Hindi shares its commonest words with its neighbours, so somebody known to sing in one of those is believed over them.
            if (named != null && !(named == HINDI && sung != null && sung in NEAR_HINDI)) return named
            return sung ?: hits(words.filter { it.length > 3 && it != "main" }).entries.sortedByDescending { it.value }.let { h -> h.firstOrNull()?.takeIf { it.key in INDIAN && it.value > (h.getOrNull(1)?.value ?: 0) }?.key } ?: if (words.any { it.length > 4 && SOUNDS_HINDI.containsMatchIn(it) }) HINDI else ENGLISH
        }

        /** What [title] alone gives away, where it does. Marathi is written in the same letters as Hindi: only a word can tell them apart. */
        internal fun sure(title: String): Tongue? = byScript(title) ?: byWords(wordsOf(title))

        /** The words of a title, without what film it is from or which take of it this is. */
        private fun wordsOf(title: String) = title.lowercase().replace(ASIDE, " ").split(NOT_WORDS).filter { it.isNotEmpty() }.distinct()

        private fun hits(words: List<String>) = entries.associateWith { t -> words.count { it in t.words || t == BENGALI && BENGALI_STEMS.containsMatchIn(it) } }.filterValues { it > 0 }

        private fun byScript(text: String) = entries.firstOrNull { t -> t.script != null && text.any { it.code in t.script } }

        private fun byWords(words: List<String>): Tongue? {
            val hits = hits(words)
            // One short common word on its own proves little ("Main Street", "Mon Amour"), unless it is most of the title.
            val best = hits.maxByOrNull { it.value } ?: return null
            // As much of one as of another: the title alone can't say.
            if (hits.count { it.value == best.value } > 1) return null
            val telling = words.any { (it in best.key.words || best.key == BENGALI && BENGALI_STEMS.containsMatchIn(it)) && it.length > (if (words.size <= 2) 2 else 4) }
            return best.key.takeIf { best.value >= 2 || telling }
        }

        private val NOT_WORDS = Regex("[^\\p{L}-]+")
        private val NEAR_HINDI = setOf(PUNJABI, BENGALI)
        private val INDIAN = setOf(HINDI, BENGALI, PUNJABI, TAMIL, TELUGU, MALAYALAM, MARATHI)
        private val ASIDE = Regex("[(\\[](?:from|feat|ft|with|official|lyric|video|audio|title track|male|female)[^)\\]]*[)\\]]?| - from .*| \\| .*|\\b(?:male|female|duet|lofi|title) (?:version|track)\\b")
        private val BENGALI_STEMS = Regex("^(?:bh|v)alobas|^tomar|^amar(?:o|i)?$|^kokhon|^kemon|^jokhon|^tokhon|^ekhon|^shudh|^bojh|^shopn|^swapn|^bhebe|^hothat|^kyamon|^borsha|^srabon|^praktan")
        /** Endings and doublings that English doesn't have, and Hindi in English letters is full of. */
        private val SOUNDS_HINDI = Regex("aa|iya$|iyaan?$|iyan$|eya$|ein$|oon$|dh[aeiou]|bh[aeiou]|jh|kh[aeiou]|chh")
    }
}

/**
 * What the people credited with a song sing in. A list of the best known, and
 * for everybody else what the titles of their songs on this phone have shown.
 */
object Singers {
    private val KNOWN: Map<String, Tongue> = HashMap<String, Tongue>().apply {
        fun all(tongue: Tongue, names: String) = names.split(',').forEach { put(key(it), tongue) }
        all(Tongue.HINDI, "Pritam,Arijit Singh,Atif Aslam,Amit Trivedi,Vishal-Shekhar,Vishal Dadlani,Shekhar Ravjiani,Vishal & Shekhar,Sachin-Jigar,Mohit Chauhan,Udit Narayan,Alka Yagnik,Kumar Sanu,Sonu Nigam,Shreya Ghoshal,Sunidhi Chauhan,KK,Shaan,Javed Ali,Neha Kakkar,Tony Kakkar,Jubin Nautiyal,Armaan Malik,Amaal Mallik,Darshan Raval,Vishal Mishra,Anuv Jain,Prateek Kuhad,Aditya Rikhari,Swanand Kirkire,Amitabh Bhattacharya,Irshad Kamil,Kumaar,Gulzar,Javed Akhtar,Sameer Anjaan,Sayeed Quadri,Manoj Muntashir,Rashmi Virag,Kausar Munir,Anvita Dutt,Varun Grover,Raj Shekhar,Kishore Kumar,Lata Mangeshkar,Mohammed Rafi,Mukesh,Asha Bhosle,R. D. Burman,Rahul Dev Burman,Laxmikant-Pyarelal,Kalyanji-Anandji,Shankar-Jaikishan,Bappi Lahiri,Anu Malik,Nadeem Shravan,Jatin-Lalit,Himesh Reshammiya,Mithoon,Tanishk Bagchi,Ankit Tiwari,Shankar-Ehsaan-Loy,Salim-Sulaiman,Shankar Mahadevan,Kailash Kher,Rahat Fateh Ali Khan,Nusrat Fateh Ali Khan,Jagjit Singh,Pankaj Udhas,Ghulam Ali,Mehdi Hassan,Lucky Ali,Papon,Benny Dayal,Neeti Mohan,Monali Thakur,Palak Muchhal,Tulsi Kumar,Dhvani Bhanushali,Asees Kaur,Shilpa Rao,Jonita Gandhi,Nikhita Gandhi,Rekha Bhardwaj,Vishal Bhardwaj,Ram Sampath,Sneha Khanwalkar,Clinton Cerejo,Jasleen Royal,Akhil Sachdeva,Stebin Ben,Sachet Tandon,Parampara Tandon,Sachet-Parampara,Payal Dev,Raghav Chaitanya,Faheem Abdullah,Arslan Nizami,Madhubanti Bagchi,Varun Jain,Divya Kumar,Nakash Aziz,Dev Negi,Mika Singh,Badshah,Raftaar,DIVINE,Naezy,Seedhe Maut,KR\$NA,Emiway Bantai,MC STAN,King,Raga,Ikka,Dino James,Chaar Diwaari,Banjaare,The Local Train,Indian Ocean,Euphoria,Agnee,When Chai Met Toast,Aditya A,Osho Jain,Iqlipse Nova,Mitraz,Taba Chake,Rochak Kohli,Shashwat Sachdev,Arko,Sandesh Shandilya,Ismail Darbar,Sajid-Wajid,Meet Bros,Vayu,Priya Saraiya,Kunaal Vermaa,Kunaal Verma,Hansika Pareek,Saaj Bhatt,Mustafa Zahid,Roop Kumar Rathod,Hariharan,Kavita Krishnamurthy,Sadhana Sargam,Anuradha Paudwal,Abhijeet,Abhijeet Bhattacharya,Vinod Rathod,Farhan Akhtar,Talat Aziz,Strings,Junoon,Fuzon,Jal,Ali Zafar,Ali Sethi,Young Stunners,Hasan Raheem,Kaifi Khalil,Bayaan,Abida Parveen,Momina Mustehsan,Asim Azhar,Aima Baig,Shae Gill,Maanu,Abdul Hannan,Rovalio,Annural Khalid,Talwiinder,Hansraj Raghuwanshi,Anupam Kher,A.R. Rahman,Hamza Malik")
        all(Tongue.BENGALI, "Jeet Gannguli,Anupam Roy,Rupam Islam,Fossils,Nachiketa,Nachiketa Chakraborty,Anjan Dutt,Chandrabindoo,Anindya Chatterjee,Upal Sengupta,Lagnajita Chakraborty,Iman Chakraborty,Rupankar Bagchi,Rupankar,Raghab Chatterjee,Somlata Acharyya Chowdhury,Somlata,Cactus,Bhoomi,Surojit Chatterjee,Lakkhichhara,Prithibi,Krosswindz,Moheener Ghoraguli,Hemanta Mukherjee,Manna Dey,Sandhya Mukherjee,Shyamal Mitra,Satinath Mukherjee,Arati Mukherjee,Haimanti Sukla,Srikanto Acharya,Srikanta Acharya,Lopamudra Mitra,Swagatalakshmi Dasgupta,Rezwana Choudhury Bannya,Debabrata Biswas,Suchitra Mitra,Kanika Banerjee,Indrani Sen,Srabani Sen,Jayati Chakraborty,Kabir Suman,Suman Chattopadhyay,Silajit Majumder,Silajit,Tapas Pal,Indraadip Dasgupta,Indradeep Dasgupta,Debojyoti Mishra,Arindom Chatterjee,Arindom,Savvy Gupta,Savvy,Dabbu Ghoshal,Prasen,Rana Mazumder,Timir Biswas,Durnibar Saha,Mekhla Dasgupta,Subhamita Banerjee,Shaan Bangla,Ash King Bangla,Ishan Mitra,Dev Arijit,Ranajoy Bhattacharjee,Ranajoy Bhattacharya,Amit-Ishan,Nilayan Chatterjee,Tahsan,Tahsan Khan,Habib Wahid,Hridoy Khan,James,Ayub Bachchu,LRB,Artcell,Aurthohin,Shironamhin,Warfaze,Miles,Ashes,Shunno,Nemesis,Minar Rahman,Minar,Imran Mahmudul,Pritom Hasan,Balam,Arnob,Shayan Chowdhury Arnob,Topu,Mahtim Shakib,Tanjib Sarowar,Muza,Sahana Bajpaie,Rabindranath Tagore,Kazi Nazrul Islam,Lalon,Lalon Band,Paban Das Baul,Kaushik Hossain Taposh,Eleyas Hossain,Samz Vai,Tanveer Evan,Subhasree Debnath,Snigdhajit Bhowmik,Anwesshaa,Antara Mitra Bangla,Srijato,Prosenjit Mukherjee")
        all(Tongue.PUNJABI, "Diljit Dosanjh,AP Dhillon,Gurinder Gill,Shinda Kahlon,Karan Aujla,Sidhu Moose Wala,B Praak,Jaani,Shubh,Satinder Sartaaj,Amrinder Gill,Ammy Virk,Hardy Sandhu,Harrdy Sandhu,Guru Randhawa,Jass Manak,Jassie Gill,Jordan Sandhu,Garry Sandhu,Parmish Verma,Gur Sidhu,Navaan Sandhu,Cheema Y,Sukha,Tegi Pannu,Prem Dhillon,Arjan Dhillon,Nimrat Khaira,Sunanda Sharma,Neha Bhasin,Jasmine Sandlas,Gippy Grewal,Babbu Maan,Gurdas Maan,Surjit Bindrakhia,Harbhajan Mann,Kulwinder Billa,Ranjit Bawa,Sharry Mann,Mankirt Aulakh,Kaka,Khan Bhaini,Himmat Sandhu,Kulbir Jhinjer,Tarsem Jassar,Maninder Buttar,Akhil,Preetinder,Prabh Gill,Bohemia,Imran Khan,The PropheC,Mickey Singh,Zack Knight,Jaz Dhami,Dr Zeus,Panjabi MC,Jazzy B,Kiran Bajwa,Avvy Sra,MixSingh,The Kidd,Kaptaan,Ikky,Intense,Desi Crew,Desi Routz,Snappy,Mxrci,Starboy X,Dishant,Laddi Gill,Gurnam Bhullar,Gulab Sidhu,Dilpreet Dhillon,Baani Sandhu,Afsana Khan,Barbie Maan,Simar Doraha,Varinder Brar,Jerry,Bilal Saeed,Honey Singh,Yo Yo Honey Singh,Manni Sandhu,Wazir Patar,Chani Nattan,Inderpal Moga,Harnoor,Ilahi Jass,Gurnazar,Nirvair Pannu,Bir Singh,Kanwar Grewal,Lakhwinder Wadali,Wadali Brothers,Hans Raj Hans,Malkit Singh,Amar Singh Chamkila,Kuldeep Manak,Yamla Jatt")
        all(Tongue.TAMIL, "Anirudh Ravichander,Ilaiyaraaja,Yuvan Shankar Raja,Sid Sriram,Harris Jayaraj,S. P. Balasubrahmanyam,Sai Abhyankkar,G. V. Prakash,G. V. Prakash Kumar,Santhosh Narayanan,Sean Roldan,Vivek,Thamarai,Vairamuthu,Vignesh Shivan,Heisenberg,Hiphop Tamizha,D. Imman,Karthik,Haricharan,Vijay Prakash,Vijay Yesudas,Chinmayi,Bombay Jayashri,Shakthisree Gopalan,Dhanush,Vijay Antony,Sam C.S.,Leon James,Pradeep Kumar,Dhee,Arivu,Madhan Karky,Na. Muthukumar,Kabilan,Super Subu,Vishnu Edavan,Andrea Jeremiah,Jonita Tamil,Unni Krishnan,Mano,Deva,Vidyasagar,Govind Vasantha,Darbuka Siva,Nivas K. Prasanna,Justin Prabhakaran")
        all(Tongue.TELUGU, "Thaman S,S.S. Thaman,S. Thaman,Devi Sri Prasad,M. M. Keeravani,M.M. Keeravaani,Mickey J. Meyer,Ram Miriyala,Anurag Kulkarni,Mangli,Chandrabose,Ramajogayya Sastry,Sirivennela Seetharama Sastry,Ananta Sriram,Bheems Ceciroleo,Gopi Sundar Telugu,Rahul Sipligunj,Kaala Bhairava,Radhan,Vivek Sagar,Mani Sharma,Geetha Madhuri,Hesham Abdul Wahab Telugu")
        all(Tongue.MALAYALAM, "Sushin Shyam,Vineeth Sreenivasan,K. J. Yesudas,Shaan Rahman,Gopi Sundar,Hesham Abdul Wahab,Rex Vijayan,Vinayak Sasikumar,Shahabaz Aman,Jakes Bejoy,Dabzee,Sithara Krishnakumar,M. G. Sreekumar,K. S. Harisankar,Job Kurian,Thaikkudam Bridge,Avial,Bijibal")
        all(Tongue.MARATHI, "Ajay-Atul,Avadhoot Gupte,Swapnil Bandodkar,Vaishali Samant,Sudhir Phadke,Suresh Wadkar,Adarsh Shinde,Anand Shinde,Bela Shende,Nilesh Moharir")
        all(Tongue.KOREAN, "BTS,BLACKPINK,IU,NewJeans,EXO,Stray Kids,TWICE,SEVENTEEN,Red Velvet,LE SSERAFIM,IVE,aespa,TOMORROW X TOGETHER,ENHYPEN,BIGBANG,(G)I-DLE,ITZY,NCT 127,NCT DREAM")
        all(Tongue.JAPANESE, "YOASOBI,Kenshi Yonezu,RADWIMPS,Aimer,LiSA,Official HIGE DANdism,Ado,Fujii Kaze,Eve,King Gnu,Yorushika,ZUTOMAYO,Vaundy,Mrs. GREEN APPLE")
        all(Tongue.ARABIC, "Fairuz,Amr Diab,Umm Kulthum,Nancy Ajram,Marwan Pablo,Wegz,Elissa,Tamer Hosny,Sherine")
        all(Tongue.SPANISH, "Bad Bunny,ROSALÍA,Karol G,J Balvin,Manuel Turizo,Ozuna,Maluma,Peso Pluma,Rauw Alejandro,Luis Fonsi,Daddy Yankee,Feid,Romeo Santos,Aventura,Maná")
        all(Tongue.ENGLISH, "Coldplay,The Weeknd,Taylor Swift,Ed Sheeran,Billie Eilish,Arctic Monkeys,Eminem,Adele,Imagine Dragons,Linkin Park,Lana Del Rey,The Beatles,Cigarettes After Sex,Queen,Modern Talking,Tame Impala,Seb Lowe,Jason Mraz,Akon")
    }
    /** In a name that isn't on the list. Little to go by, but nobody in the English charts is called these. */
    private val FAMILIES = mapOf(
        Tongue.PUNJABI to setOf("sandhu", "gill", "dhillon", "sidhu", "aujla", "dosanjh", "grewal", "virk", "brar", "pannu", "bajwa", "cheema", "maan", "randhawa", "dhaliwal", "deol", "jatt", "khehra", "bhinder", "nijjar", "sohi", "jaswal"),
        Tongue.BENGALI to setOf("chakraborty", "chakrabarty", "mukherjee", "mukhopadhyay", "banerjee", "bandyopadhyay", "chatterjee", "chattopadhyay", "bagchi", "dasgupta", "sengupta", "majumder", "mazumder", "bhowmik", "ghosh", "biswas", "chattapadhyay", "gannguli", "ganguly", "sarkar", "munshi", "kolay", "bhattacharjee", "chakrabarti", "chackrabarty", "chakravarty", "bhattacharya", "barman", "acharyya", "kundu", "saha", "nandy", "mitra", "bose", "basu", "nath", "debnath", "mondal", "halder", "guha", "dutta", "dutt"),
        Tongue.HINDI to setOf("singh", "sharma", "kumar", "kumari", "mishra", "khan", "verma", "vermaa", "chauhan", "ali", "malik", "bhatt", "tiwari", "pandey", "jain", "kaur", "kapoor", "gupta", "yadav", "joshi", "trivedi", "rathod", "nigam", "fateh", "srivastava", "tyagi", "kashyap", "bhardwaj", "bhargava", "ahuja", "langa", "chopra", "mehta", "saxena", "agarwal", "aggarwal", "rawat", "thakur", "qureshi", "ansari", "sheikh", "mehra", "khanna", "arora", "kaushal"),
        Tongue.TAMIL to setOf("subramaniam", "ravichander", "sriram", "narayanan", "raja", "karky", "prakash", "krishnan"),
    )

    private fun key(name: String) = name.lowercase().filter { it.isLetterOrDigit() }

    @Volatile private var learnt: Map<String, Tongue> = emptyMap()

    /** Goes by the titles that give their language away. Three of somebody's, nearly all in one language, are enough to go by. */
    fun learn(songs: List<Song>) {
        val shown = HashMap<String, HashMap<Tongue, Int>>()
        for (song in songs.distinctBy { it.videoId }) { val tongue = Tongue.sure(song.title) ?: continue; for (name in names(song.artist)) shown.getOrPut(name) { HashMap() }.merge(tongue, 1, Int::plus) }
        learnt = shown.mapNotNull { (name, in_) -> in_.maxBy { it.value }.takeIf { it.value >= 3 && it.value >= in_.values.sum() * .8 }?.let { name to it.key } }.toMap()
    }

    private fun names(credit: String): List<String> = (credit.split(BETWEEN) + credit).map(::key).filter { it.isNotEmpty() }.distinct()

    /** The language most of those in [credit] sing in. Null where none of them is known. */
    fun of(credit: String): Tongue? {
        if (credit.isBlank()) return null
        val votes = HashMap<Tongue, Float>()
        for (name in names(credit)) (KNOWN[name] ?: learnt[name])?.let { votes.merge(it, 1f, Float::plus) }
        // A known name says more than a family's.
        for (word in credit.lowercase().split(Regex("[^\\p{L}]+"))) for ((tongue, families) in FAMILIES) if (word in families) votes.merge(tongue, .4f, Float::plus)
        // Hindi's singers sing in everything. One who mostly sings in something else says more.
        votes[Tongue.HINDI]?.let { votes[Tongue.HINDI] = it * .6f }
        return votes.maxByOrNull { it.value }?.key
    }

    private val BETWEEN = Regex("\\s*(?:,|&|•|·|/|;| x | feat\\.? | ft\\.? | and )\\s*", RegexOption.IGNORE_CASE)
}

/** What a song is for, where its name or its album says so. */
enum class Mood(val label: String, private vararg val words: String) {
    CALM("Calm", "lofi", "lo-fi", "acoustic", "chill", "relax", "calm", "unplugged", "piano", "ambient", "soft", "slowed", "rain", "raindrops", "peaceful"),
    SAD("Sad", "sad", "broken", "heartbreak", "alone", "cry", "tears", "goodbye", "lonely", "bewafa", "judaai", "lost"),
    LOVE("Romantic", "love", "romantic", "ishq", "pyaar", "pyar", "mohabbat", "bhalobasha", "valentine", "kiss", "darling", "amor", "wedding"),
    PARTY("Party", "party", "dance", "dj", "remix", "club", "bass", "edm", "bhangra", "nachle", "disco", "mashup"),
    WORKOUT("Workout", "workout", "gym", "phonk", "beast", "run", "power", "fight", "warrior", "motivation", "hardstyle"),
    FOCUS("Focus", "focus", "study", "instrumental", "classical", "concentration", "sitar", "flute", "instrumentals"),
    OLD("Old favourites", "80s", "90s", "70s", "60s", "retro", "remastered", "classic", "evergreen", "golden", "oldies"),
    DEVOTIONAL("Devotional", "bhajan", "aarti", "kirtan", "mantra", "krishna", "shiva", "ganesh", "worship", "gospel", "naat", "qawwali", "rabindra", "durga");

    companion object {
        /**
         * Its name says it in so many words, or it is on an album made for it.
         * An album called after a feeling is most often a film's: "Love Aaj Kal"
         * is no more romantic than the next one.
         */
        fun of(title: String, album: String? = null): Set<Mood> {
            val name = words(title); val on = words(album.orEmpty())
            return entries.filterTo(LinkedHashSet()) { mood -> mood.words.any { it in name || mood !in FEELINGS && it in on } }
        }

        private val FEELINGS = setOf(LOVE, SAD)
        private fun words(text: String) = text.lowercase().replace(FILM, " ").split(Regex("[^\\p{L}\\p{N}-]+")).toHashSet()
        /** Where a song is from is not what it is for. */
        private val FILM = Regex("[(\\[]?(?:from|original (?:motion picture |series |television )?(?:soundtrack|score))[^)\\]]*[)\\]]?")
    }
}
