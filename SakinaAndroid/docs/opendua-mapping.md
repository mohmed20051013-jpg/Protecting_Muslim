# The English dhikr layers: where they come from and how they were mapped

The file `app/src/main/assets/dhikr/en.json` is generated from the OpenDua
Hisn al-Muslim collection (dataVersion 0.0.5, https://opendua.org) by
`tools/build_en_layers.py`. The transliteration and the meaning in that file are
OpenDua's own strings, copied without rewording, without punctuation tidying, and
without filling any gap from anywhere else.

## The rule used to pair a dhikr with its OpenDua entry

A dhikr is paired only when its Arabic and the entry's Arabic are the same text
after both sides are reduced to their letters: vowel marks and other Quranic marks
removed, tatweel removed, spacing removed, brackets and punctuation removed, and
the letter variants ا/أ/إ/آ/ٱ folded together and ى folded to ي. Chapter order,
titles and slugs are never used to pair anything.

One further step is allowed, and only this one: a bracketed note inside our own
source text is dropped before comparing, when the note is an instruction to the
reader rather than part of the dhikr, meaning a repeat count such as (ثلاث مرات)
or when to say it such as (إذا أصبح) or (بعد كل صلاة). No word of the dhikr
itself is ever dropped, and a note is never dropped to make a near-miss fit.
Where the wording genuinely differs, the dhikr is left absent and named below.

## Result

- 52 of 79 dhikr are present: 42 matched the Arabic exactly, 10 after dropping a repeat note from our own text.
- 27 are absent. Their wording is not in OpenDua as given, and nothing was sourced elsewhere to fill them.

### The 10 that needed a bracketed note dropped

| id | section | note dropped | our text (start) |
| --- | --- | --- | --- |
| 441eafd8ddc0 | الصباح والمساء | ثلاثَ مرَّاتٍ | بسم الله الرحمن الرحيم ﴿قُلْ هُوَ اللَّهُ أَحَدٌ* اللَّهُ الصَّمَدُ* ل |
| 5732475eb30f | الصباح والمساء | ثلاثَ مرَّاتٍ | ((اللَّهُمَّ عَافِنِي فِي بَدَنِي، اللَّهُمَّ عَافِنِي فِي سَمْعِي، ال |
| dad026b0db76 | الصباح والمساء | ثلاثَ مرَّاتٍ | ((بِسْمِ اللَّهِ الَّذِي لاَ يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ |
| 8f085e40d83f | الصباح والمساء | ثلاثَ مرَّاتٍ | ((رَضِيتُ بِاللَّهِ رَبَّاً، وَبِالْإِسْلاَمِ دِيناً، وَبِمُحَمَّدٍ صل |
| dcaf22cc87db | الصباح والمساء | مائة مرَّةٍ | ((سُبْحَانَ اللَّهِ وَبِحَمْدِهِ)) (مائة مرَّةٍ). |
| 1bac110c720e | الصباح والمساء | مائةَ مرَّةٍ إذا أصبحَ | ((لاَ إِلَهَ إِلاَّ اللَّهُ، وَحْدَهُ لاَ شَرِيكَ لَهُ، لَهُ الْمُلْكُ |
| d158f69818dc | الصباح والمساء | ثلاثَ مرَّاتٍ إذا أصبحَ | ((سُبْحَانَ اللَّهِ وَبِحَمْدِهِ: عَدَدَ خَلْقِهِ، وَرِضَا نَفْسِهِ، و |
| 512c2076c8cd | الصباح والمساء | إذا أصبحَ | ((اللَّهُمَّ إِنِّي أَسْأَلُكَ عِلْماً نَافِعاً، وَرِزْقاً طَيِّباً، و |
| 09c2fddc7fa5 | الصباح والمساء | ثلاثَ مرَّاتٍ إذا أمسى | ((أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ)) (ثل |
| cb6abe3d9c61 | الصباح والمساء | عشرَ مرَّاتٍ | ((اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبَيِّنَا مُحَمَّدٍ)) (عشرَ مرَّات |

### The 27 that are absent

| id | section | our text (start) |
| --- | --- | --- |
| f51e4aad5292 | بعد الصلاة | ((أَسْتَغْفِرُ اللَّهَ (ثَلاَثَاً) اللَّهُمَّ أَنْتَ السَّلاَمُ، وَمِن |
| dbab02bcd13b | بعد الصلاة | ((لاَ إِلَهَ إِلاَّ اللَّهُ وَحْدَهُ لاَ شَرِيكَ لَهُ، لَهُ الْمُلْكُ  |
| 305aae34e0d6 | بعد الصلاة | ((سُبْحَانَ اللَّهِ، وَالْحَمْدُ لِلَّهِ، وَاللَّهُ أَكْبَرُ (ثلاثاً و |
| a4ca71c0ef1e | بعد الصلاة | بسم الله الرحمن الرحيم ﴿قُلْ هُوَ اللَّهُ أَحَدٌ* اللَّهُ الصَّمَدُ* ل |
| 600cb09258b6 | بعد الصلاة | ﴿اللَّهُ لاَ إِلَهَ إِلاَّ هُوَ الْحَيُّ الْقَيُّومُ لاَ تَأْخُذُهُ سِ |
| eef314182b2f | بعد الصلاة | ((لاَ إِلَهَ إِلاَّ اللَّهُ وَحْدَهُ لاَ شَرِيكَ لَهُ، لَهُ الْمُلْكُ  |
| dd87be9cdd62 | بعد الصلاة | ((اللَّهُمَّ إِنِّي أَسْأَلُكَ عِلْماً نافِعاً، وَرِزْقاً طَيِّباً، وَ |
| 61becccdbe7f | الصباح والمساء | ((أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ ، وَالْحَمْدُ لِلَّهِ، لاَ  |
| 70763c475bc1 | الصباح والمساء | ((اللَّهُمَّ بِكَ أَصْبَحْنَا، وَبِكَ أَمْسَيْنَا ، وَبِكَ نَحْيَا، وَ |
| 98b41352b6a0 | الصباح والمساء | ((اللَّهُمَّ إِنِّي أَصْبَحْتُ أُشْهِدُكَ، وَأُشْهِدُ حَمَلَةَ عَرْشِك |
| 64133a69dfae | الصباح والمساء | ((اللَّهُمَّ مَا أَصْبَحَ بِي مِنْ نِعْمَةٍ أَوْ بِأَحَدٍ مِنْ خَلْقِك |
| 47d401bd4e5d | الصباح والمساء | ((حَسْبِيَ اللَّهُ لاَ إِلَهَ إِلاَّ هُوَ عَلَيهِ تَوَكَّلتُ وَهُوَ رَ |
| fe5928fe0191 | الصباح والمساء | ((أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ رَبِّ الْعَالَمِينَ، اللَّه |
| 0e007dc2d348 | الصباح والمساء | ((أَصْبَحْنا عَلَى فِطْرَةِ الْإِسْلاَمِ، وَعَلَى كَلِمَةِ الْإِخْلاَص |
| 393da11f542b | الصباح والمساء | ((لاَ إِلَهَ إِلاَّ اللَّهُ وَحْدَهُ لاَ شَرِيكَ لَهُ، لَهُ الْمُلْكُ  |
| f2058412969d | الصباح والمساء | ((أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ)) (مِائَةَ مَرَّةٍ فِي الْيَ |
| 8ba60f53e508 | قبل النوم | ((يَجْمَعُ كَفَّيْهِ ثُمَّ يَنْفُثُ فِيهِمَا فَيَقْرَأُ فِيهِمَا:بسم ا |
| ac740c86bbd0 | قبل النوم | ((سُبْحَانَ اللَّهِ (ثلاثاً وثلاثين) وَالْحَمْدُ لِلَّهِ (ثلاثاً وثلاث |
| 1ca431d7690c | قبل النوم | ((يَقْرَأُ ﴿الم﴾ تَنْزِيلَ السَّجْدَة ِ،  وَتَبَارَكَ الَّذي بِيَدِهِ  |
| ab722eaa4f9b | السفر | اللَّهُ أَكْبَرُ، اللَّهُ أَكْبَرُ، اللَّهُ أَكْبَرُ، ﴿سُبْحَانَ الَّذ |
| 96b571b592e8 | قبل الطعام | ((إِذَا أَكَلَ أَحَدُكُمْ طَعَاماً فَلْيَقُلْ بِسْمِ اللَّهِ، فَإِنْ ن |
| e24f9323b601 | قبل الطعام | ((مَنْ أَطْعَمَهُ اللَّهُ الطَّعَامَ فَلْيَقُلْ: اللَّهُمَّ بَارِكْ لَ |
| 7d405be4495f | أذكار المساء | ﴿ٱللَّهُ لَآ إِلَٰهَ إِلَّا هُوَ ٱلۡحَيُّ ٱلۡقَيُّومُۚ لَا تَأۡخُذُهُ |
| ecf641c302f3 | أذكار المساء | اللَّهُمَّ عَالِمَ الْغَيْبِ وَالشَّهَادَةِ، فَاطِرَ السَّمَاوَاتِ وَا |
| 98c0f32e1902 | أذكار المساء | ﴿قُلۡ هُوَ ٱللَّهُ أَحَدٌ ١ ٱللَّهُ ٱلصَّمَدُ ٢ لَمۡ يَلِدۡ وَلَمۡ يُو |
| d4a386c2143d | أذكار المساء | ﴿قُلۡ أَعُوذُ بِرَبِّ ٱلۡفَلَقِ ١ مِن شَرِّ مَا خَلَقَ ٢ وَمِن شَرِّ غ |
| 4238753763f3 | أذكار المساء | ﴿قُلۡ أَعُوذُ بِرَبِّ ٱلنَّاسِ ١ مَلِكِ ٱلنَّاسِ ٢ إِلَٰهِ ٱلنَّاسِ ٣  |

## The credit is part of the data, not a nicety

OpenDua is licensed CC BY 4.0, and attribution is a condition of that licence. The
credit block lives on the settings screen under «مصادر النصوص», with the link to
https://opendua.org/licence/data. **The data file and the credit must never ship
apart.** If en.json is ever emptied, moved or replaced, the credit block moves with
it in the same commit. Nothing in the credit may suggest that OpenDua endorses the
app.

Russian stays empty until a Russian source is settled. Its stub file is
`app/src/main/assets/dhikr/ru.json` and it must stay `{}` until then.
