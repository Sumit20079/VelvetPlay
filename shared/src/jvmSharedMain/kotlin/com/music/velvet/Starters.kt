package com.music.velvet

/** Names to offer somebody who has told the app only what languages they listen in. Pictures are looked up. */
object Starters {
    private val NAMES = mapOf(
        Tongue.BENGALI to listOf("Anupam Roy", "Arijit Singh", "Rupam Islam", "Shreya Ghoshal", "Anjan Dutt", "Lagnajita Chakraborty", "Iman Chakraborty", "Nachiketa Chakraborty", "Hemanta Mukherjee", "Chandrabindoo", "Bhoomi", "Tahsan"),
        Tongue.HINDI to listOf("Arijit Singh", "A.R. Rahman", "Pritam", "Atif Aslam", "KK", "Shreya Ghoshal", "Kishore Kumar", "Lata Mangeshkar", "Mohit Chauhan", "Anuv Jain", "Prateek Kuhad", "Sonu Nigam", "Vishal Mishra", "Darshan Raval"),
        Tongue.PUNJABI to listOf("Diljit Dosanjh", "AP Dhillon", "Karan Aujla", "Sidhu Moose Wala", "B Praak", "Shubh", "Satinder Sartaaj", "Amrinder Gill"),
        Tongue.TAMIL to listOf("Anirudh Ravichander", "Ilaiyaraaja", "A.R. Rahman", "Yuvan Shankar Raja", "Sid Sriram", "Harris Jayaraj", "S. P. Balasubrahmanyam"),
        Tongue.TELUGU to listOf("Thaman S", "Devi Sri Prasad", "Sid Sriram", "M. M. Keeravani", "S. P. Balasubrahmanyam", "Mickey J. Meyer"),
        Tongue.MALAYALAM to listOf("Sushin Shyam", "Vineeth Sreenivasan", "K. J. Yesudas", "Shaan Rahman", "Gopi Sundar"),
        Tongue.MARATHI to listOf("Ajay-Atul", "Avadhoot Gupte", "Swapnil Bandodkar", "Asha Bhosle", "Vaishali Samant"),
        Tongue.KOREAN to listOf("BTS", "BLACKPINK", "IU", "NewJeans", "EXO", "Stray Kids", "TWICE", "SEVENTEEN"),
        Tongue.JAPANESE to listOf("YOASOBI", "Kenshi Yonezu", "RADWIMPS", "Aimer", "LiSA", "Official HIGE DANdism", "Ado", "Fujii Kaze"),
        Tongue.ARABIC to listOf("Fairuz", "Amr Diab", "Umm Kulthum", "Nancy Ajram", "Marwan Pablo", "Wegz"),
        Tongue.SPANISH to listOf("Bad Bunny", "Shakira", "ROSALÍA", "Karol G", "Enrique Iglesias", "J Balvin", "Manuel Turizo"),
        Tongue.ENGLISH to listOf("Coldplay", "The Weeknd", "Taylor Swift", "Ed Sheeran", "Billie Eilish", "Arctic Monkeys", "Eminem", "Adele", "Imagine Dragons", "Linkin Park", "Lana Del Rey", "The Beatles", "Cigarettes After Sex", "Queen"),
    )

    /** Turn about from each language, so the first screenful has some of all of them. */
    fun of(tongues: Set<Tongue>, most: Int = 30): List<String> {
        val lists = tongues.ifEmpty { setOf(Tongue.HINDI, Tongue.ENGLISH, Tongue.BENGALI) }.map { NAMES.getValue(it) }
        return (0 until lists.maxOf { it.size }).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }.distinct().take(most)
    }
}
