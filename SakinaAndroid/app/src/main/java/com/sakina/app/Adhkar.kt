package com.sakina.app

/**
 * Dhikr text reproduced exactly as published in "حصن المسلم" by
 * سعيد بن علي بن وهف القحطاني, taken from the book's official site:
 *   https://www.hisnmuslim.com/api/ar/25.json  (الأذكار بعد السلام من الصلاة)
 *   https://www.hisnmuslim.com/api/ar/28.json  (أذكار النوم)
 * Every character, vowel mark and bracket is unchanged, including the (( ))
 * quotation marks of the source. Do not edit these strings by hand; if they
 * ever need to change, copy them from the source again.
 */
object Adhkar {
    data class Dhikr(val text: String, val repeat: Int)

    /** أذكار بعد السلام من الصلاة */
    val afterPrayer: List<Dhikr> = listOf(
        Dhikr(
            text = "((أَسْتَغْفِرُ اللَّهَ (ثَلاَثَاً) اللَّهُمَّ أَنْتَ السَّلاَمُ، وَمِنْكَ السَّلاَمُ، تَبَارَكْتَ يَا ذَا الْجَلاَلِ وَالْإِكْرَامِ)).",
            repeat = 1,
        ),
        Dhikr(
            text = "((سُبْحَانَ اللَّهِ، وَالْحَمْدُ لِلَّهِ، وَاللَّهُ أَكْبَرُ (ثلاثاً وثلاثين) لاَ إِلَهَ إِلاَّ اللَّهُ وَحْدَهُ لاَ شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ)).",
            repeat = 33,
        ),
        Dhikr(
            text = "((اللَّهُمَّ إِنِّي أَسْأَلُكَ عِلْماً نافِعاً، وَرِزْقاً طَيِّباً، وَعَمَلاً مُتَقَبَّلاً)) بَعْدَ السّلامِ مِنْ صَلاَةِ الفَجْرِ.",
            repeat = 1,
        ),
    )

    /** أذكار النوم */
    val beforeSleep: List<Dhikr> = listOf(
        Dhikr(
            text = "((بِاسْمِكَ رَبِّي وَضَعْتُ جَنْبِي، وَبِكَ أَرْفَعُهُ، فَإِن أَمْسَكْتَ نَفْسِي فارْحَمْهَا، وَإِنْ أَرْسَلْتَهَا فَاحْفَظْهَا، بِمَا تَحْفَظُ بِهِ عِبَادَكَ الصَّالِحِينَ)).",
            repeat = 1,
        ),
        Dhikr(
            text = "((بِاسْمِكَ اللَّهُمَّ أَمُوتُ وَأَحْيَا)).",
            repeat = 1,
        ),
        Dhikr(
            text = "((سُبْحَانَ اللَّهِ (ثلاثاً وثلاثين) وَالْحَمْدُ لِلَّهِ (ثلاثاً وثلاثين) وَاللَّهُ أَكْبَرُ (أربعاً وثلاثينَ))).",
            repeat = 1,
        ),
        Dhikr(
            text = "((اللَّهُمَّ قِنِي عَذَابَكَ يَوْمَ تَبْعَثُ عِبَادَكَ)).",
            repeat = 1,
        ),
    )

    fun forLock(night: Boolean): List<Dhikr> = if (night) beforeSleep else afterPrayer
}
