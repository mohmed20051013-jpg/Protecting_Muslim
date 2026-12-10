package com.sakina.app

/**
 * The evening section, completed from the narrations themselves.
 *
 * The chapter in the book prints the morning wording as the text and the
 * evening wording only as a note in brackets, sometimes cut at "...". Where the
 * same narration carries the evening form in full, that form is used here, word
 * for word, and the reference sits beside it. Nothing is invented and nothing is
 * stitched together from two narrations. Positions 2, 3 and 14 keep the book's
 * own bracketed text as printed, because that is how the book gives them.
 *
 *  - 5: Abu Dawud 5069, the evening form: "اللهم إني أمسيت أشهدك ...", said in
 *    the morning and in the evening. Every other word is the morning entry.
 *  - 6: Abu Dawud 5075, and al-Nasa'i, 'Amal al-Yawm wa al-Layla 7; hasan, and
 *    Ibn Baz graded its chain hasan in Tuhfat al-Akhbar p.24. The narration
 *    gives both times: "ومن قال مثل ذلك حين يمسي".
 *  - 15: Ahmad 15360 and al-Tabarani, printed in Majma' al-Zawa'id 17003 as
 *    "أو أمسينا على فطرة الإسلام" for the evening; al-Nasa'i, al-Sunan al-Kubra
 *    9829 carries the same wording.
 *  - 18: al-Nasa'i, al-Sunan al-Kubra 10410 (= 'Amal al-Yawm wa al-Layla 575),
 *    "مائة مرة إذا أصبح، ومائة مرة إذا أمسى"; hasan, and al-Albani graded it
 *    hasan in al-Silsila al-Sahiha 2762. Only the condition changes here.
 *
 * Position 20, "اللهم إني أسألك علما نافعا", is a morning dhikr in the source
 * and no evening narration of it was found, so it keeps the source's own word.
 */
object AdhkarEvening {
    /** Keyed by the position of the dhikr in the source chapter. */
    val byIndex: Map<Int, String> = mapOf(
        2 to "[ وإذا أمسى قال: أمسينا وأمسى الملك للَّه]\n[وإذا أمسى قال: رب أسألك خير ما في هذه الليلة، وخير ما بعدها، وأعوذ بك من شر ما في هذه الليلة، وشر ما بعدها.]",
        3 to "[وإذا أمسى قال: اللَّهم بك أمسينا، وبك أصبحنا، وبك نحيا، وبك نموت، وإليك المصير.]",
        5 to "((اللَّهُمَّ إِنِّي أَمْسَيْتُ أُشْهِدُكَ، وَأُشْهِدُ حَمَلَةَ عَرْشِكَ، وَمَلاَئِكَتِكَ، وَجَمِيعَ خَلْقِكَ، أَنَّكَ أَنْتَ اللَّهُ لَا إِلَهَ إِلاَّ أَنْتَ وَحْدَكَ لاَ شَرِيكَ لَكَ، وَأَنَّ مُحَمَّداً عَبْدُكَ وَرَسُولُكَ)) (أربعَ مَرَّاتٍ).",
        6 to "((اللَّهُمَّ مَا أَمْسَى بِي مِنْ نِعْمَةٍ أَوْ بِأَحَدٍ مِنْ خَلْقِكَ فَمِنْكَ وَحْدَكَ لاَ شَرِيكَ لَكَ، فَلَكَ الْحَمْدُ وَلَكَ الشُّكْرُ)).",
        14 to "[وإذا أمسى قال: أمسينا وأمسى الملك للَّه ربّ العالمين اللَّهم إني أسألك خير هذه الليلة: فتحها، ونصرها، ونورها، وبركتها، وهداها، وأعوذ بك من شر ما فيها، وشر ما بعدها.]",
        15 to "((أَمْسَيْنا عَلَى فِطْرَةِ الْإِسْلاَمِ، وَعَلَى كَلِمَةِ الْإِخْلاَصِ، وَعَلَى دِينِ نَبِيِّنَا مُحَمَّدٍ صلى الله عليه وسلم، وَعَلَى مِلَّةِ أَبِينَا إِبْرَاهِيمَ، حَنِيفاً مُسْلِماً وَمَا كَانَ مِنَ الْمُشرِكِينَ)).",
        18 to "((لاَ إِلَهَ إِلاَّ اللَّهُ، وَحْدَهُ لاَ شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ)) (مائةَ مرَّةٍ إذا أمسى).",
    )
}
