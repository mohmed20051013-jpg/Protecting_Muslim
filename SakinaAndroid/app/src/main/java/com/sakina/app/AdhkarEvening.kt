package com.sakina.app

/**
 * The evening wording exactly as the source prints it: the bracketed notes of
 * the chapter, copied whole, brackets included. Nothing is completed, stitched
 * or reworded. Where the source stops at "...", so does this.
 */
object AdhkarEvening {
    /** Keyed by the position of the dhikr in the source chapter. */
    val byIndex: Map<Int, String> = mapOf(
        2 to "[ وإذا أمسى قال: أمسينا وأمسى الملك للَّه]\n[وإذا أمسى قال: رب أسألك خير ما في هذه الليلة، وخير ما بعدها، وأعوذ بك من شر ما في هذه الليلة، وشر ما بعدها.]",
        3 to "[وإذا أمسى قال: اللَّهم بك أمسينا، وبك أصبحنا، وبك نحيا، وبك نموت، وإليك المصير.]",
        5 to "[ وإذا أمسى قال: اللَّهم إني أمسيت...]",
        6 to "[وإذا أمسى قال: اللَّهم ما أمسى بي...]",
        14 to "[وإذا أمسى قال: أمسينا وأمسى الملك للَّه ربّ العالمين اللَّهم إني أسألك خير هذه الليلة: فتحها، ونصرها، ونورها، وبركتها، وهداها، وأعوذ بك من شر ما فيها، وشر ما بعدها.]",
        15 to "[وإذا أمسى قال: أمسينا على فطرة الإسلام...]",
    )
}
