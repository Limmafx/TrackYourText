package com.example.domain

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import com.example.R
import com.example.core.i18n.AppLanguage

enum class SpeechCategory(val key: String) {
    ARTICULATION("articulation"),
    BREATHING("breathing"),
    RESONANCE("resonance"),
    DICTION("diction")
}

enum class ExerciseVisualKind {
    BREATHING_448,
    STRAW_SOVT,
    SMILE_TUBE,
    CORK_SPEAKING,
    JAW_RELEASE,
    TONGUE_RIDGE,
    LIP_TRILL,
    TWISTERS
}

@Immutable
data class ExercisePhase(
    val label: String,
    val durationSec: Int
)

@Immutable
data class SpeechExercise(
    val id: String,
    val category: SpeechCategory,
    val visualKind: ExerciseVisualKind,
    @DrawableRes val illustrationRes: Int,
    val durationSec: Int,
    val inQuickWarmup: Boolean,
    val title: String,
    val subtitle: String,
    val targetArea: String,
    val steps: List<String>,
    val commonMistake: String,
    val phases: List<ExercisePhase>,
    val practiceLines: List<String> = emptyList()
)

data class ActivePhaseSnapshot(
    val phaseIndex: Int,
    val phaseLabel: String,
    val phaseProgress: Float,
    val phaseRemainingSec: Int
)

/**
 * Evidence-based Broadcast & Voice-Acting Speech Exercise Catalog localized in RU, EN, PL, FR.
 * Sequences vocal warm-up scientifically: Breathing -> SOVT Resonance -> Facial/Jaw Mobility -> Cork Articulation -> Plosives & Twisters.
 */
object SpeechTrainerCatalog {

    val quickWarmupOrder = listOf(
        "diaphragm_448",
        "straw_sovt",
        "smile_tube",
        "cork_articulation",
        "broadcast_twisters"
    )

    fun exercisesFor(language: AppLanguage): List<SpeechExercise> = when (language) {
        AppLanguage.RU -> russianExercises()
        AppLanguage.EN -> englishExercises()
        AppLanguage.PL -> polishExercises()
        AppLanguage.FR -> frenchExercises()
    }

    fun quickWarmupExercises(language: AppLanguage): List<SpeechExercise> {
        val byId = exercisesFor(language).associateBy { it.id }
        return quickWarmupOrder.mapNotNull { byId[it] }
    }

    /**
     * Pure deterministic phase resolver given elapsed milliseconds inside an exercise.
     */
    fun resolvePhase(phases: List<ExercisePhase>, elapsedMs: Long): ActivePhaseSnapshot {
        if (phases.isEmpty()) {
            return ActivePhaseSnapshot(0, "", 0f, 0)
        }
        val cycleSec = phases.sumOf { it.durationSec.coerceAtLeast(1) }
        val cycleMs = cycleSec * 1000L
        val posInCycleMs = (elapsedMs.coerceAtLeast(0L)) % cycleMs
        var accMs = 0L
        phases.forEachIndexed { idx, phase ->
            val phaseMs = phase.durationSec.coerceAtLeast(1) * 1000L
            if (posInCycleMs < accMs + phaseMs) {
                val localMs = posInCycleMs - accMs
                val progress = (localMs.toFloat() / phaseMs.toFloat()).coerceIn(0f, 1f)
                val remSec = (((phaseMs - localMs) + 999L) / 1000L).toInt().coerceAtLeast(1)
                return ActivePhaseSnapshot(idx, phase.label, progress, remSec)
            }
            accMs += phaseMs
        }
        val last = phases.last()
        return ActivePhaseSnapshot(phases.lastIndex, last.label, 1f, 1)
    }

    private fun russianExercises(): List<SpeechExercise> = listOf(
        SpeechExercise(
            id = "diaphragm_448",
            category = SpeechCategory.BREATHING,
            visualKind = ExerciseVisualKind.BREATHING_448,
            illustrationRes = R.drawable.img_speech_breathing,
            durationSec = 64,
            inQuickWarmup = true,
            title = "Диафрагмальное дыхание 4-4-8",
            subtitle = "Опора голоса без зажима в горле",
            targetArea = "Диафрагма и нижние рёбра",
            steps = listOf(
                "Положите ладонь на нижние рёбра и живот, плечи держите опущенными и расслабленными.",
                "Спокойно вдохните носом на 4 счёта — живот и рёбра мягко расширяются вперёд и в стороны.",
                "Сделайте мягкую паузу на 4 счёта без напряжения шеи.",
                "Выдыхайте ровной тонкой струёй на звук «С-с-с» или «Ш-ш-ш» 8 секунд без рывков."
            ),
            commonMistake = "Подъём плеч и ключиц на вдохе — это поверхностное дыхание, из-за которого голос быстро устаёт.",
            phases = listOf(
                ExercisePhase("Вдох носом в живот", 4),
                ExercisePhase("Мягкая пауза", 4),
                ExercisePhase("Ровный выдох «Ш-ш-ш»", 8)
            )
        ),
        SpeechExercise(
            id = "straw_sovt",
            category = SpeechCategory.RESONANCE,
            visualKind = ExerciseVisualKind.STRAW_SOVT,
            illustrationRes = R.drawable.img_speech_straw_sovt,
            durationSec = 60,
            inQuickWarmup = true,
            title = "Фонация через трубочку (SOVT)",
            subtitle = "Безопасный разогрев связок и снятие хрипоты",
            targetArea = "Голосовые складки и гортань",
            steps = listOf(
                "Зажмите обычную тонкую коктейльную трубочку расслабленными губами (не прикусывая зубами).",
                "На плавном выдохе пойте звук «У» через трубочку, следя чтобы воздух не выходил через нос.",
                "Плавно скользите голосом снизу вверх и обратно («сирена») без давления на горло."
            ),
            commonMistake = "Раздувание щёк и зажим шеи. Звук должен идти легко, с ощущением мягкой вибрации в губах.",
            phases = listOf(
                ExercisePhase("Плавный вдох носом", 3),
                ExercisePhase("Сирена вверх и вниз через трубочку", 7)
            )
        ),
        SpeechExercise(
            id = "smile_tube",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.SMILE_TUBE,
            illustrationRes = R.drawable.img_speech_smile_tube,
            durationSec = 48,
            inQuickWarmup = true,
            title = "Улыбка ↔ Трубочка",
            subtitle = "Тонус губ и чёткая мимическая подача",
            targetArea = "Круговая мышца рта и щёки",
            steps = listOf(
                "Максимально широко растяните губы в энергичной улыбке, обнажив зубы, и зафиксируйте на 3 секунды.",
                "Резко, но плавно вытяните сомкнутые губы далеко вперёд в плотную «трубочку» на 3 секунды.",
                "Чередуйте положения ритмично до приятного тепла в мышцах губ."
            ),
            commonMistake = "Вялые полудвижения или напряжение бровей и лба — работают только губы и щёки.",
            phases = listOf(
                ExercisePhase("Широкая улыбка", 3),
                ExercisePhase("Плотная трубочка вперёд", 3)
            )
        ),
        SpeechExercise(
            id = "cork_articulation",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.CORK_SPEAKING,
            illustrationRes = R.drawable.img_speech_cork,
            durationSec = 60,
            inQuickWarmup = true,
            title = "Говорение с пробкой",
            subtitle = "Эталонная дикторская чёткость и свобода челюсти",
            targetArea = "Язык, губы и мягкое нёбо",
            steps = listOf(
                "Возьмите чистую винную пробку (или чистый палец/колпачок) и аккуратно придержите её передними зубами.",
                "В течение 40 секунд громко и максимально отчётливо читайте фразы ниже, активно работая языком и губами.",
                "Выньте пробку и сразу прочтите те же фразы в обычном режиме — ощутите лёгкость и кристальную дикцию."
            ),
            commonMistake = "Сильное сжатие челюсти — пробку нужно держать мягко, чтобы не перенапрягать височно-челюстной сустав.",
            phases = listOf(
                ExercisePhase("Читаем С ПРОБКОЙ (усиленная артикуляция)", 40),
                ExercisePhase("Выньте пробку — читаем СВОБОДНО", 20)
            ),
            practiceLines = listOf(
                "В четверг четвёртого числа в четыре с четвертью часа лигурийский регулировщик регулировал в Лигурии.",
                "Корабли лавировали, лавировали, да не вылавировали — ведь ветер переменился.",
                "Бык тупогуб, тупогубенький бычок, у быка бела губа была тупа."
            )
        ),
        SpeechExercise(
            id = "jaw_lion_lemon",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.JAW_RELEASE,
            illustrationRes = R.drawable.img_speech_tongue_jaw,
            durationSec = 48,
            inQuickWarmup = false,
            title = "Снятие зажима «Лимон ↔ Лев»",
            subtitle = "Свободная нижняя челюсть и объёмный тембр",
            targetArea = "Жевательные мышцы и челюстной сустав",
            steps = listOf(
                "«Лимон»: соберите всё лицо к кончику носа — зажмурьтесь и сожмите губы на 3 секунды.",
                "«Лев»: резко отпустите напряжение, мягко опустите нижнюю челюсть вниз, откройте глаза и слегка высуньте язык.",
                "В финале сделайте лёгкий круговой массаж жевательных мышц подушечками пальцев."
            ),
            commonMistake = "Слишком резкое выдвижение челюсти вперёд — челюсть должна падать мягко вниз под собственным весом.",
            phases = listOf(
                ExercisePhase("Сжатие «Лимон»", 3),
                ExercisePhase("Свободное раскрытие «Лев»", 3)
            )
        ),
        SpeechExercise(
            id = "tongue_ridge",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.TONGUE_RIDGE,
            illustrationRes = R.drawable.img_speech_tongue_jaw,
            durationSec = 48,
            inQuickWarmup = false,
            title = "Уколы и альвеолы языка",
            subtitle = "Ловкость кончика языка для согласных Т, Д, Л, Р",
            targetArea = "Мышцы кончика и корня языка",
            steps = listOf(
                "С закрытым ртом с силой упритесь острым кончиком языка поочерёдно в левую и правую щёку.",
                "Откройте рот и чётко постучите кончиком языка по бугоркам за верхними зубами (альвеолам): «Д-Т-Д-Т-Л-Н».",
                "Держите нижнюю челюсть неподвижной — двигается только язык."
            ),
            commonMistake = "Помощь нижней челюстью вместо изолированной работы языка.",
            phases = listOf(
                ExercisePhase("Уколы языком в щёки влево-вправо", 6),
                ExercisePhase("Отбой по альвеолам: Т-Д-Т-Д-Л-Н", 6)
            )
        ),
        SpeechExercise(
            id = "lip_trill",
            category = SpeechCategory.RESONANCE,
            visualKind = ExerciseVisualKind.LIP_TRILL,
            illustrationRes = R.drawable.img_speech_smile_tube,
            durationSec = 48,
            inQuickWarmup = false,
            title = "Губной вибрант «Моторчик»",
            subtitle = "Ровная подача воздуха и снятие зажима губ",
            targetArea = "Губы и ровность выдоха",
            steps = listOf(
                "Сомкните расслабленные губы и пустите ровную струю воздуха, чтобы губы завибрировали («Бр-р-р»).",
                "Добавьте мягкий голос и ведите звук вверх-вниз по удобному диапазону.",
                "Если вибрация срывается, слегка придержите уголки щёк пальцами вверх."
            ),
            commonMistake = "Слишком сильный напор воздуха или сжатые губы — вибрация держится на мягком ровном потоке.",
            phases = listOf(
                ExercisePhase("Вдох в рёбра", 2),
                ExercisePhase("Ровный «Бр-р-р» с голосом", 6)
            )
        ),
        SpeechExercise(
            id = "broadcast_twisters",
            category = SpeechCategory.DICTION,
            visualKind = ExerciseVisualKind.TWISTERS,
            illustrationRes = R.drawable.img_speech_cork,
            durationSec = 60,
            inQuickWarmup = true,
            title = "Дикторские скороговорки и взрывные",
            subtitle = "Чистые согласные П/Б/Т/Д/К/Г в эфирном темпе",
            targetArea = "Скорость и точность переключений",
            steps = listOf(
                "Первый круг (20 сек): читайте медленно, утрированно выговаривая каждый согласный и окончание.",
                "Второй круг (20 сек): средний уверенный дикторский темп с ровным дыханием.",
                "Третий круг (20 сек): быстрый темп без проглатывания гласных и смазывания концовок."
            ),
            commonMistake = "Погоня за скоростью в ущерб чистоте — лучше на 10% медленнее, но с идеально чёткими согласными.",
            phases = listOf(
                ExercisePhase("Медленно и утрированно", 20),
                ExercisePhase("Уверенный эфирный темп", 20),
                ExercisePhase("Быстрый чистый темп", 20)
            ),
            practiceLines = listOf(
                "ПТК — БТК — ПТКА — ПТКО — ПТКУ — ПТКЭ — ПТКИ.",
                "Шла Саша по шоссе и сосала сушку — чисто, звонко, без шипения.",
                "Карл у Клары украл кораллы, а Клара у Карла украла кларнет.",
                "Расскажите про покупки — про какие про покупки? Про покупки, про покупки, про покупочки мои."
            )
        )
    )

    private fun englishExercises(): List<SpeechExercise> = listOf(
        SpeechExercise(
            id = "diaphragm_448",
            category = SpeechCategory.BREATHING,
            visualKind = ExerciseVisualKind.BREATHING_448,
            illustrationRes = R.drawable.img_speech_breathing,
            durationSec = 64,
            inQuickWarmup = true,
            title = "Diaphragmatic 4-4-8 Breathing",
            subtitle = "Steady broadcast support without throat tension",
            targetArea = "Diaphragm & lower ribs",
            steps = listOf(
                "Place one hand on your belly and lower ribs while keeping your shoulders relaxed and low.",
                "Inhale smoothly through your nose for 4 seconds, expanding your lower ribs outward.",
                "Hold gently for 4 seconds without locking your throat.",
                "Exhale on a steady, pressurized 'Shhhhh' for 8 full seconds without wavering."
            ),
            commonMistake = "Lifting your shoulders during inhalation creates shallow clavicular breathing and vocal strain.",
            phases = listOf(
                ExercisePhase("Inhale deeply into ribs", 4),
                ExercisePhase("Gentle relaxed hold", 4),
                ExercisePhase("Steady 'Shhhh' exhale", 8)
            )
        ),
        SpeechExercise(
            id = "straw_sovt",
            category = SpeechCategory.RESONANCE,
            visualKind = ExerciseVisualKind.STRAW_SOVT,
            illustrationRes = R.drawable.img_speech_straw_sovt,
            durationSec = 60,
            inQuickWarmup = true,
            title = "Straw Phonation (SOVT Sirens)",
            subtitle = "Zero-friction vocal fold cushion & resonance",
            targetArea = "Vocal folds & larynx balance",
            steps = listOf(
                "Hold a narrow drinking straw lightly between relaxed lips (do not bite down).",
                "Hum smoothly through the straw so air exits solely through the tube.",
                "Glide comfortably from low to high and back down like a gentle siren."
            ),
            commonMistake = "Puffing your cheeks or pushing volume too hard — keep the tone effortless and buzzy.",
            phases = listOf(
                ExercisePhase("Low nasal inhale", 3),
                ExercisePhase("Smooth pitch siren through straw", 7)
            )
        ),
        SpeechExercise(
            id = "smile_tube",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.SMILE_TUBE,
            illustrationRes = R.drawable.img_speech_smile_tube,
            durationSec = 48,
            inQuickWarmup = true,
            title = "Smile ↔ Tube Lip Stretch",
            subtitle = "Energetic lip mobility & expressive projection",
            targetArea = "Orbicularis oris & cheeks",
            steps = listOf(
                "Stretch your lips into an exaggerated wide smile showing teeth and hold for 3 seconds.",
                "Transition briskly into a tight forward pucker ('tube' / 'OO') and hold for 3 seconds.",
                "Alternate rhythmically until your lips feel warm and nimble."
            ),
            commonMistake = "Tensing your forehead or neck — isolate the stretch strictly to lips and cheeks.",
            phases = listOf(
                ExercisePhase("Wide energetic Smile", 3),
                ExercisePhase("Tight forward Tube", 3)
            )
        ),
        SpeechExercise(
            id = "cork_articulation",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.CORK_SPEAKING,
            illustrationRes = R.drawable.img_speech_cork,
            durationSec = 60,
            inQuickWarmup = true,
            title = "Wine Cork Articulation",
            subtitle = "Elite anchor diction & jaw freedom",
            targetArea = "Tongue, lips & soft palate",
            steps = listOf(
                "Place a clean wine cork horizontally between your front teeth and bite gently.",
                "For 40 seconds read the practice lines aloud, exaggerating every consonant with your tongue and lips.",
                "Remove the cork and immediately re-read the same lines — feel the sudden clarity and ease."
            ),
            commonMistake = "Clenching the jaw tightly onto the cork; keep your bite light so jaw muscles stay free.",
            phases = listOf(
                ExercisePhase("Read WITH CORK (over-articulate)", 40),
                ExercisePhase("Remove cork — read FREELY", 20)
            ),
            practiceLines = listOf(
                "Unique New York, you know you need unique New York.",
                "Red leather, yellow leather, red leather, yellow leather.",
                "The big black bug bit the big black bear, but the big black bear bled blood."
            )
        ),
        SpeechExercise(
            id = "jaw_lion_lemon",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.JAW_RELEASE,
            illustrationRes = R.drawable.img_speech_tongue_jaw,
            durationSec = 48,
            inQuickWarmup = false,
            title = "Jaw Release: Lemon ↔ Lion",
            subtitle = "Dissolve jaw clenching for warmer tone",
            targetArea = "Masseter & TMJ hinge",
            steps = listOf(
                "Lemon: scrunch your whole face tightly toward the tip of your nose for 3 seconds.",
                "Lion: release completely — drop your jaw loose, open eyes wide, and relax your tongue forward.",
                "Finish with slow circular fingertip massage along the jaw hinge."
            ),
            commonMistake = "Forcing the jaw forward instead of letting it drop vertically with gravity.",
            phases = listOf(
                ExercisePhase("Scrunch tight (Lemon)", 3),
                ExercisePhase("Wide open release (Lion)", 3)
            )
        ),
        SpeechExercise(
            id = "tongue_ridge",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.TONGUE_RIDGE,
            illustrationRes = R.drawable.img_speech_tongue_jaw,
            durationSec = 48,
            inQuickWarmup = false,
            title = "Tongue-Tip Push & Alveolar Tap",
            subtitle = "Razor-sharp T, D, L, N consonants on mic",
            targetArea = "Tongue blade & tip precision",
            steps = listOf(
                "With lips closed, press your tongue tip firmly into the inside of your left and right cheeks.",
                "Open slightly and tap crisp alveolar consonants behind your upper teeth: 'T-D-T-D-L-N'.",
                "Keep your lower jaw completely still while the tongue does 100% of the motion."
            ),
            commonMistake = "Bobbing the lower jaw up and down instead of isolating the tongue tip.",
            phases = listOf(
                ExercisePhase("Tongue cheek presses L / R", 6),
                ExercisePhase("Crisp alveolar taps: T-D-L-N", 6)
            )
        ),
        SpeechExercise(
            id = "lip_trill",
            category = SpeechCategory.RESONANCE,
            visualKind = ExerciseVisualKind.LIP_TRILL,
            illustrationRes = R.drawable.img_speech_smile_tube,
            durationSec = 48,
            inQuickWarmup = false,
            title = "Motorbike Lip Trills",
            subtitle = "Balanced airflow & loose lip release",
            targetArea = "Lips & steady breath pressure",
            steps = listOf(
                "Keep lips gently closed and blow a steady stream of air to make them flutter ('Brrrr').",
                "Add easy voiced pitch glides up and down your speaking range.",
                "Lightly lift the corners of your cheeks with two fingers if the trill stalls."
            ),
            commonMistake = "Pushing too much air blast instead of a smooth, steady column of breath.",
            phases = listOf(
                ExercisePhase("Relaxed rib inhale", 2),
                ExercisePhase("Steady voiced lip trill", 6)
            )
        ),
        SpeechExercise(
            id = "broadcast_twisters",
            category = SpeechCategory.DICTION,
            visualKind = ExerciseVisualKind.TWISTERS,
            illustrationRes = R.drawable.img_speech_cork,
            durationSec = 60,
            inQuickWarmup = true,
            title = "Broadcast Plosives & Twisters",
            subtitle = "Crisp P/B/T/D/K/G transitions at speed",
            targetArea = "Articulatory agility & clarity",
            steps = listOf(
                "Round 1 (20s): Read slowly with exaggerated consonant precision.",
                "Round 2 (20s): Smooth broadcast conversational cadence.",
                "Round 3 (20s): Brisk tempo without dropping final consonants."
            ),
            commonMistake = "Rushing faster than clarity allows — prioritize razor-sharp endings over raw speed.",
            phases = listOf(
                ExercisePhase("Slow & over-enunciated", 20),
                ExercisePhase("Confident broadcast pace", 20),
                ExercisePhase("Brisk & crystal clear", 20)
            ),
            practiceLines = listOf(
                "P-T-K, B-D-G — Pah-Tah-Kah, Bah-Dah-Gah, crisp and clean.",
                "Whether the weather be fine or whether the weather be not.",
                "Six sleek swans swam swiftly southwards.",
                "Peter Piper picked a peck of pickled peppers with precision."
            )
        )
    )

    private fun polishExercises(): List<SpeechExercise> = listOf(
        SpeechExercise(
            id = "diaphragm_448",
            category = SpeechCategory.BREATHING,
            visualKind = ExerciseVisualKind.BREATHING_448,
            illustrationRes = R.drawable.img_speech_breathing,
            durationSec = 64,
            inQuickWarmup = true,
            title = "Oddech przeponowy 4-4-8",
            subtitle = "Podparcie głosu bez napięcia w gardle",
            targetArea = "Przepona i dolne żebra",
            steps = listOf(
                "Połóż dłoń na dolnych żebrach i brzuchu, utrzymując rozluźnione ramiona.",
                "Weź spokojny wdech nosem przez 4 sekundy — rozszerzając dolne żebra.",
                "Zatrzymaj powietrze miękko na 4 sekundy bez zaciskania gardła.",
                "Wydychaj równym strumieniem na głoskę «Sz-sz-sz» przez 8 sekund."
            ),
            commonMistake = "Unoszenie barków przy wdechu powoduje płytki oddech i szybkie zmęczenie głosu.",
            phases = listOf(
                ExercisePhase("Wdech nosem do przepony", 4),
                ExercisePhase("Miękkie zatrzymanie", 4),
                ExercisePhase("Równy wydech «Sz-sz-sz»", 8)
            )
        ),
        SpeechExercise(
            id = "straw_sovt",
            category = SpeechCategory.RESONANCE,
            visualKind = ExerciseVisualKind.STRAW_SOVT,
            illustrationRes = R.drawable.img_speech_straw_sovt,
            durationSec = 60,
            inQuickWarmup = true,
            title = "Fonacja przez słomkę (SOVT)",
            subtitle = "Bezpieczna rozgrzewka strun głosowych",
            targetArea = "Fałdy głosowe i krtań",
            steps = listOf(
                "Umieść cienką słomkę między rozluźnionymi wargami bez zaciskania zębów.",
                "Wydawaj płynny dźwięk «U» wyłącznie przez słomkę.",
                "Płynnie przesuwaj wysokość głosu w górę i w dół jak syrena."
            ),
            commonMistake = "Nadmuchiwanie policzków lub napinanie szyi — dźwięk ma płynąć lekko.",
            phases = listOf(
                ExercisePhase("Spokojny wdech nosem", 3),
                ExercisePhase("Syrena głosem przez słomkę", 7)
            )
        ),
        SpeechExercise(
            id = "smile_tube",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.SMILE_TUBE,
            illustrationRes = R.drawable.img_speech_smile_tube,
            durationSec = 48,
            inQuickWarmup = true,
            title = "Uśmiech ↔ Dzióbek (Rurka)",
            subtitle = "Sprawność warg i wyraźna mimika",
            targetArea = "Mięsień okrężny ust i policzki",
            steps = listOf(
                "Rozciągnij usta w szeroki, wyraźny uśmiech i przytrzymaj przez 3 sekundy.",
                "Dynamicznie wysuń złączone wargi daleko do przodu w dzióbek na 3 sekundy.",
                "Powtarzaj rytmicznie aż poczujesz przyjemne rozgrzanie ust."
            ),
            commonMistake = "Napinanie czoła i brwi — pracują wyłącznie wargi oraz policzki.",
            phases = listOf(
                ExercisePhase("Szeroki uśmiech", 3),
                ExercisePhase("Mocny dzióbek do przodu", 3)
            )
        ),
        SpeechExercise(
            id = "cork_articulation",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.CORK_SPEAKING,
            illustrationRes = R.drawable.img_speech_cork,
            durationSec = 60,
            inQuickWarmup = true,
            title = "Mówienie z korkiem",
            subtitle = "Radiowa wyrazistość dykcji i swoboda żuchwy",
            targetArea = "Język, wargi i podniebienie miękkie",
            steps = listOf(
                "Przytrzymaj delikatnie czysty korek od wina między przednimi zębami.",
                "Przez 40 sekund czytaj na głos poniższe frazy, mocno angażując język i wargi.",
                "Wyjmij korek i natychmiast przeczytaj ten sam tekst naturalnie — poczujesz lekkość."
            ),
            commonMistake = "Zbyt mocne zagryzanie korka, które usztywnia stawy skroniowo-żuchwowe.",
            phases = listOf(
                ExercisePhase("Czytamy Z KORKIEM (wyraźna artykulacja)", 40),
                ExercisePhase("Wyjmij korek — czytaj SWOBODNIE", 20)
            ),
            practiceLines = listOf(
                "W Szczebrzeszynie chrząszcz brzmi w trzcinie i Szczebrzeszyn z tego słynie.",
                "Król Karol kupił królowej Karolinie korale koloru koralowego.",
                "Stół z powyłamywanymi nogami stoi pośrodku przestronnej sali."
            )
        ),
        SpeechExercise(
            id = "jaw_lion_lemon",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.JAW_RELEASE,
            illustrationRes = R.drawable.img_speech_tongue_jaw,
            durationSec = 48,
            inQuickWarmup = false,
            title = "Rozluźnienie żuchwy «Cytryna ↔ Lew»",
            subtitle = "Głębszy rezonans bez zaciśniętej szczęki",
            targetArea = "Żwacze i staw żuchwowy",
            steps = listOf(
                "«Cytryna»: mocno zmarszcz całą twarz ku środkowi nosa przez 3 sekundy.",
                "«Lew»: puść napięcie, szeroko otwórz oczy i luźno opuść dolną żuchwę w dół.",
                "Na koniec rozmasuj delikatnie policzki przy zawiasach żuchwy."
            ),
            commonMistake = "Wysuwanie brody do przodu zamiast swobodnego opuszczania żuchwy w dół.",
            phases = listOf(
                ExercisePhase("Napięcie «Cytryna»", 3),
                ExercisePhase("Luźne otwarcie «Lew»", 3)
            )
        ),
        SpeechExercise(
            id = "tongue_ridge",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.TONGUE_RIDGE,
            illustrationRes = R.drawable.img_speech_tongue_jaw,
            durationSec = 48,
            inQuickWarmup = false,
            title = "Gimnastyka języka i wałka dziąsłowego",
            subtitle = "Precyzja spółgłosek T, D, L, N, R",
            targetArea = "Czubek i nasada języka",
            steps = listOf(
                "Przy zamkniętych ustach wypychaj naprzemiennie lewy i prawy policzek czubkiem języka.",
                "Otwórz lekko usta i energicznie stukaj czubkiem języka za górnymi zębami: «T-D-T-D-L-N».",
                "Utrzymuj dolną żuchwę nieruchomo."
            ),
            commonMistake = "Poruszanie żuchwą zamiast izolowanej pracy samego języka.",
            phases = listOf(
                ExercisePhase("Wypychanie policzków językiem", 6),
                ExercisePhase("Precyzyjne uderzenia: T-D-L-N", 6)
            )
        ),
        SpeechExercise(
            id = "lip_trill",
            category = SpeechCategory.RESONANCE,
            visualKind = ExerciseVisualKind.LIP_TRILL,
            illustrationRes = R.drawable.img_speech_smile_tube,
            durationSec = 48,
            inQuickWarmup = false,
            title = "Wibracja warg «Motorek»",
            subtitle = "Równy strumień powietrza i miękkie wargi",
            targetArea = "Wargi i kontrola wydechu",
            steps = listOf(
                "Złącz luźno wargi i puść równy wydech, wprawiając je w wibrację («Brrr»).",
                "Dodaj miękki głos, przechodząc lekko w górę i w dół skali."
            ),
            commonMistake = "Zbyt mocne zaciskanie ust przerywające wibrację.",
            phases = listOf(
                ExercisePhase("Wdech do żeber", 2),
                ExercisePhase("Równe «Brrr» z głosem", 6)
            )
        ),
        SpeechExercise(
            id = "broadcast_twisters",
            category = SpeechCategory.DICTION,
            visualKind = ExerciseVisualKind.TWISTERS,
            illustrationRes = R.drawable.img_speech_cork,
            durationSec = 60,
            inQuickWarmup = true,
            title = "Łamańce językowe i spółgłoski wybuchowe",
            subtitle = "Czyste końcówki i tempo lektorskie",
            targetArea = "Zwinność artykulacji",
            steps = listOf(
                "Runda 1 (20 s): czytaj wolno z maksymalnie wyraźną artykulacją.",
                "Runda 2 (20 s): naturalne, pewne tempo radiowe.",
                "Runda 3 (20 s): szybkie tempo bez połykania końcówek."
            ),
            commonMistake = "Pośpiech kosztem wyraźnych końcówek wyrazów.",
            phases = listOf(
                ExercisePhase("Wolno i bardzo wyraźnie", 20),
                ExercisePhase("Pewne tempo lektorskie", 20),
                ExercisePhase("Szybko i czysto", 20)
            ),
            practiceLines = listOf(
                "P-T-K, B-D-G — Pa-Ta-Ka, Ba-Da-Ga, wyraźnie i sprężyście.",
                "Wyindywidualizowaliśmy się z rozentuzjazmowanego tłumu.",
                "Czarna krowa w kropki bordo gryzła trawę kręcąc mordą."
            )
        )
    )

    private fun frenchExercises(): List<SpeechExercise> = listOf(
        SpeechExercise(
            id = "diaphragm_448",
            category = SpeechCategory.BREATHING,
            visualKind = ExerciseVisualKind.BREATHING_448,
            illustrationRes = R.drawable.img_speech_breathing,
            durationSec = 64,
            inQuickWarmup = true,
            title = "Respiration diaphragmatique 4-4-8",
            subtitle = "Soutien vocal stable sans tension dans la gorge",
            targetArea = "Diaphragme et côtes basses",
            steps = listOf(
                "Posez une main sur le ventre et les côtes basses, épaules totalement relâchées.",
                "Inspirez calmement par le nez pendant 4 secondes en ouvrant les côtes.",
                "Maintenez doucement 4 secondes sans bloquer la gorge.",
                "Expirez sur un « Chhhh » régulier et fluide pendant 8 secondes."
            ),
            commonMistake = "Lever les épaules à l’inspiration réduit le volume d’air et fatigue les cordes vocales.",
            phases = listOf(
                ExercisePhase("Inspiration nasale basse", 4),
                ExercisePhase("Pause douce", 4),
                ExercisePhase("Expiration fluide « Chhhh »", 8)
            )
        ),
        SpeechExercise(
            id = "straw_sovt",
            category = SpeechCategory.RESONANCE,
            visualKind = ExerciseVisualKind.STRAW_SOVT,
            illustrationRes = R.drawable.img_speech_straw_sovt,
            durationSec = 60,
            inQuickWarmup = true,
            title = "Phonation à la paille (SOVT)",
            subtitle = "Échauffement doux des cordes vocales",
            targetArea = "Cordes vocales et larynx",
            steps = listOf(
                "Tenez une paille fine entre les lèvres détendues sans la mordre.",
                "Émettez un son « OU » régulier uniquement à travers la paille.",
                "Faites glisser votre voix du grave à l’aigu puis redescendez comme une sirène."
            ),
            commonMistake = "Gonfler les joues ou forcer le volume — la voix doit rester douce et souple.",
            phases = listOf(
                ExercisePhase("Inspiration calme", 3),
                ExercisePhase("Sirène douce dans la paille", 7)
            )
        ),
        SpeechExercise(
            id = "smile_tube",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.SMILE_TUBE,
            illustrationRes = R.drawable.img_speech_smile_tube,
            durationSec = 48,
            inQuickWarmup = true,
            title = "Sourire ↔ Baiser (Tube)",
            subtitle = "Souplesse labiale et projection dynamique",
            targetArea = "Lèvres et muscles des joues",
            steps = listOf(
                "Étirez largement les lèvres dans un grand sourire tonique pendant 3 secondes.",
                "Projetez ensuite les lèvres fermées loin vers l’avant en « O » serré pendant 3 secondes.",
                "Alternez avec énergie jusqu’à sentir les lèvres bien échauffées."
            ),
            commonMistake = "Crisper le front ou la nuque — seules les lèvres et les joues travaillent.",
            phases = listOf(
                ExercisePhase("Grand sourire tonique", 3),
                ExercisePhase("Lèvres en tube vers l’avant", 3)
            )
        ),
        SpeechExercise(
            id = "cork_articulation",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.CORK_SPEAKING,
            illustrationRes = R.drawable.img_speech_cork,
            durationSec = 60,
            inQuickWarmup = true,
            title = "Lecture au bouchon",
            subtitle = "Diction de présentateur et liberté de la mâchoire",
            targetArea = "Langue, lèvres et voile du palais",
            steps = listOf(
                "Placez un bouchon propre horizontalement entre les dents de devant, sans serrer fort.",
                "Pendant 40 secondes, lisez les phrases ci-dessous en exagérant chaque consonne.",
                "Retirez le bouchon et relisez immédiatement : votre articulation devient nette et aérienne."
            ),
            commonMistake = "Mordre trop fort le bouchon — gardez la mâchoire légère.",
            phases = listOf(
                ExercisePhase("Lisez AVEC BOUCHON (sur-articulez)", 40),
                ExercisePhase("Sans bouchon — lisez LIBREMENT", 20)
            ),
            practiceLines = listOf(
                "Les chaussettes de l’archiduchesse sont-elles sèches, archi-sèches ?",
                "Un chasseur sachant chasser sait chasser sans son chien.",
                "Natacha n’attacha pas son chat Pacha qui s’échappa."
            )
        ),
        SpeechExercise(
            id = "jaw_lion_lemon",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.JAW_RELEASE,
            illustrationRes = R.drawable.img_speech_tongue_jaw,
            durationSec = 48,
            inQuickWarmup = false,
            title = "Relâchement « Citron ↔ Lion »",
            subtitle = "Libérer la mâchoire pour un timbre ample",
            targetArea = "Masséters et articulation de la mâchoire",
            steps = listOf(
                "« Citron » : contractez tout le visage vers le bout du nez pendant 3 secondes.",
                "« Lion » : relâchez d’un coup, ouvrez grand les yeux et laissez tomber la mâchoire.",
                "Terminez par un léger massage circulaire des joues."
            ),
            commonMistake = "Avancer le menton au lieu de laisser la mâchoire descendre verticalement.",
            phases = listOf(
                ExercisePhase("Contraction « Citron »", 3),
                ExercisePhase("Ouverture libre « Lion »", 3)
            )
        ),
        SpeechExercise(
            id = "tongue_ridge",
            category = SpeechCategory.ARTICULATION,
            visualKind = ExerciseVisualKind.TONGUE_RIDGE,
            illustrationRes = R.drawable.img_speech_tongue_jaw,
            durationSec = 48,
            inQuickWarmup = false,
            title = "Agilité de la pointe de la langue",
            subtitle = "Consonnes T, D, L, N ultra-précises au micro",
            targetArea = "Pointe de la langue",
            steps = listOf(
                "Bouche fermée, poussez fermement la joue gauche puis droite avec la pointe de la langue.",
                "Ouvrez légèrement et frappez nettement derrière les dents du haut : « T-D-T-D-L-N ».",
                "Gardez la mâchoire parfaitement immobile."
            ),
            commonMistake = "Accompagner le mouvement avec la mâchoire inférieure.",
            phases = listOf(
                ExercisePhase("Poussées langue gauche / droite", 6),
                ExercisePhase("Frappes nettes : T-D-L-N", 6)
            )
        ),
        SpeechExercise(
            id = "lip_trill",
            category = SpeechCategory.RESONANCE,
            visualKind = ExerciseVisualKind.LIP_TRILL,
            illustrationRes = R.drawable.img_speech_smile_tube,
            durationSec = 48,
            inQuickWarmup = false,
            title = "Trille labial « Moteur »",
            subtitle = "Débit d’air homogène et lèvres souples",
            targetArea = "Lèvres et stabilité du souffle",
            steps = listOf(
                "Joignez légèrement les lèvres et soufflez régulièrement pour les faire vibrer (« Brrr »).",
                "Ajoutez la voix en montant et descendant doucement dans votre tessiture."
            ),
            commonMistake = "Pincer les lèvres trop fort, ce qui bloque la vibration.",
            phases = listOf(
                ExercisePhase("Inspiration souple", 2),
                ExercisePhase("Trille labial voisé régulier", 6)
            )
        ),
        SpeechExercise(
            id = "broadcast_twisters",
            category = SpeechCategory.DICTION,
            visualKind = ExerciseVisualKind.TWISTERS,
            illustrationRes = R.drawable.img_speech_cork,
            durationSec = 60,
            inQuickWarmup = true,
            title = "Virelangues et occlusives studio",
            subtitle = "Précision des P/B/T/D/K/G à rythme réel",
            targetArea = "Vélocité et netteté",
            steps = listOf(
                "Tour 1 (20 s) : lisez lentement en exagérant chaque consonne.",
                "Tour 2 (20 s) : rythme fluide de présentation studio.",
                "Tour 3 (20 s) : rythme soutenu sans avaler les finales."
            ),
            commonMistake = "Accélérer trop tôt au détriment de la netteté des consonnes finales.",
            phases = listOf(
                ExercisePhase("Lent et sur-articulé", 20),
                ExercisePhase("Rythme studio assuré", 20),
                ExercisePhase("Rapide et limpide", 20)
            ),
            practiceLines = listOf(
                "P-T-K, B-D-G — Pa-Ta-Ka, Ba-Da-Ga, sec et précis.",
                "Didon dîna, dit-on, du dos d’un dodu dindon.",
                "Cinq chiens chassent six chats dans un champ."
            )
        )
    )
}
