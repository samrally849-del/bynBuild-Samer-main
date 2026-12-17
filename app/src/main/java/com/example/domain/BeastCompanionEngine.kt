package com.example.domain

import com.example.data.audio.BeastVoiceTone
import com.example.data.audio.normalizeArabicVoiceText
import com.example.data.audio.parseVoicePairSymbol
import com.example.data.audio.parseVoiceTimeframe
import java.util.concurrent.atomic.AtomicInteger

const val COMPANION_STRESS_COMFORT_ARABIC =
    "لا تقلق يا ملك، السوق فيه ربح وخسارة، المهم أننا نتعلم"

enum class CompanionTopic {
    CASUAL_GREETING,
    JOKE_HUMOR,
    MARKET_STORY_OR_FACT,
    EMOTIONAL_SUPPORT,
    GENERAL_SOCIAL
}

data class CompanionIntent(
    val topic: CompanionTopic,
    val rawQuery: String,
    val isArabic: Boolean
)

data class CompanionReply(
    val text: String,
    val topic: CompanionTopic,
    val voiceTone: BeastVoiceTone
)

object BeastCompanionEngine {

    private val jokeCursor = AtomicInteger(0)
    private val storyCursor = AtomicInteger(0)

    private val arabicJokes = listOf(
        "محلل فني دخل مطعم يطلب قهوة، قاله النادل: سكر زيادة؟ قاله: لا يا أخي، حطلي ستوب لوز عند الكوب عشان ما يفيض علينا! 😄☕",
        "متداول قال لصاحبه: أنا حولت حسابي من مية دولار لمليون! صاحبه انبهر وسأله: كيف؟ قاله: كان عندي مليوني دولار قبل ما أفتح صفقة عكس الترند! 😂📉",
        "واحد سأل بيست: متى يصير المتداول فيلسوف؟ قلتله: لما يفتح صفقة عشوائية وتخسر، فيقول: أنا داخل استثمار طويل الأمد لتعزيز خبرتي الحياتية! 😅",
        "في متداول اشترى ذهب ونام، حلم إن الشمعة طلعت للقمر، صحي لقاها مسوية تصحيح بس عشان تاخذ قهوتها وترجع تكمل صعود! ☕✨",
        "متداول سأل زوجته: تحبيني؟ قالتله: طبعاً، قالها: طيب أعطيني تأكيد على فريم الأربع ساعات وإغلاق شمعة ابتلاعية! 😂🕯️",
        "بيست يقولك: القهوة والتداول نفس الشيء، لو دخلت بدري قبل ما تجهز بتحرق لسانك، ولو صبرت عليها تطلع مزبوطة! 😄"
    )

    private val arabicMarketStoriesAndFacts = listOf(
        "حكاية من السوق يا ملك: في عام 1992 راهن جورج سوروس ضد الجنيه الإسترليني لأن البنك المركزي البريطاني كان يدافع عن سعر غير منطقي، فحقق مليار دولار في يوم واحد! الدرس: لا تعاند اتجاه السيولة الكبرى أبداً.",
        "معلومة ممتعة عن الذهب: كل الذهب الذي استخرجه البشر عبر التاريخ لو صُهر في مكعب واحد لكان طول ضلعه نحو 22 متراً فقط — ولهذا يظل الذهب ملك الملاذات الآمنة عبر القرون! ✨",
        "قصة قصيرة: الأسطورة جيسي ليفرمور قال جملته الخالدة: «الأموال الكبيرة لا تُصنع من التداول المستمر، بل من الجلوس والانتظار بصبر حتى ينضج الاتجاه». الصبر نصف الربح يا صديقي!",
        "حقيقة طريفة من التاريخ: في هولندا عام 1637 وصل سعر بصلة زهرة توليب واحدة إلى سعر منزل فخم في أمستردام قبل أن تنهار الفقاعة فجأة! من يومها صرنا نعرف أن الهوس الجماعي علامة خطر."
    )

    fun isExplicitTradingIntent(rawText: String): Boolean {
        val norm = normalizeArabicVoiceText(rawText)
        if (norm.isBlank()) return false
        if (AutonomousAgentEngine.parsePriceWhyQuery(rawText) != null) return true
        if (BeastSovereignEngine.isSubconsciousRecallQuery(rawText)) return true
        if (parseVoicePairSymbol(norm) != null || parseVoiceTimeframe(norm) != null) return true

        val tradingKeywords = listOf(
            "حلل", "تحليل", "توصيه", "اشاره", "السوق", "فلاتر", "فلتر",
            "دروس", "اخطائي", "خسائري", "لماذا اخسر", "ليش اخسر",
            "صفقه شراء", "صفقه بيع", "افتح شراء", "افتح بيع", "محاكا",
            "شارت", "مؤشر", "البصيره", "عين الصقر", "الذاكره الحركيه",
            "اعدادات", "ماسح", "بوت", "deriv",
            "analyze", "analyse", "signal", "chart", "lesson", "mistake",
            "why do i lose", "eagle eye", "oracle", "kinetic", "simulate",
            "open buy", "open sell", "setting", "scanner", "trading bot",
            "مساعد", "اوامر", "help"
        )
        return tradingKeywords.any { norm.contains(it) }
    }

    fun detectCompanionIntent(rawText: String): CompanionIntent? {
        val norm = normalizeArabicVoiceText(rawText)
        if (norm.isBlank()) return null

        val isArabic = rawText.any { it in '\u0600'..'\u06FF' }

        // 1. Emotional Support & Stress/Loss Comfort (checked BEFORE generic trading checks)
        val supportTriggers = listOf(
            "متوتر", "مضغوط", "ضغط نفسي", "قلقان", "زعلان", "مكتئب",
            "حزين", "محبط", "تعبان نفسيا", "خسرت صفقه", "خسرت فلوس",
            "خسرت اليوم", "انا خسران", "تعبت من الخساره",
            "i am stressed", "im stressed", "stressed", "feeling stressed",
            "lost a trade", "i lost a trade", "lost money", "anxious",
            "depressed", "feeling down", "i am sad"
        )
        if (supportTriggers.any { norm.contains(it) }) {
            return CompanionIntent(
                topic = CompanionTopic.EMOTIONAL_SUPPORT,
                rawQuery = rawText,
                isArabic = isArabic
            )
        }

        // If the user explicitly asked for trading/analysis/help, do not intercept as casual chat
        if (isExplicitTradingIntent(rawText)) {
            return null
        }

        // 2. Humor, Jokes & Boredom
        val jokeTriggers = listOf(
            "نكته", "نكت", "اضحكني", "ضحكني", "زهقان", "ملل", "ملان",
            "ممل", "فرفش", "تسليه", "سولف", "اضحك",
            "joke", "funny", "bored", "i am bored", "im bored", "make me laugh",
            "entertain"
        )
        if (jokeTriggers.any { norm.contains(it) }) {
            return CompanionIntent(
                topic = CompanionTopic.JOKE_HUMOR,
                rawQuery = rawText,
                isArabic = isArabic
            )
        }

        // 3. Market Stories & Interesting Facts
        val storyTriggers = listOf(
            "قصه", "حكايه", "معلومه", "حقيقه", "تاريخ الذهب", "طريفه",
            "story", "fact", "trivia", "tell me something interesting"
        )
        if (storyTriggers.any { norm.contains(it) }) {
            return CompanionIntent(
                topic = CompanionTopic.MARKET_STORY_OR_FACT,
                rawQuery = rawText,
                isArabic = isArabic
            )
        }

        // 4. Casual Greeting & Friendly Questions ("How are you?", "What is your favorite color?")
        val casualTriggers = listOf(
            "كيف حالك", "كيفك", "عامل ايه", "اخبارك", "شلونك", "وش اخبارك",
            "لونك المفضل", "تحب ايه", "ما لونك", "وش لونك", "صديقي", "رفيقي",
            "ندردش", "صباح الخير", "مساء الخير", "تصبح علي خير",
            "how are you", "whats up", "what s up", "how s it going", "hows it going",
            "favorite color", "favourite color", "best friend", "just chat", "talk with me"
        )
        if (casualTriggers.any { norm.contains(it) }) {
            return CompanionIntent(
                topic = CompanionTopic.CASUAL_GREETING,
                rawQuery = rawText,
                isArabic = isArabic
            )
        }

        return null
    }

    fun buildCompanionReply(
        intent: CompanionIntent,
        preferredJokeIndex: Int? = null,
        preferredStoryIndex: Int? = null
    ): CompanionReply {
        val norm = normalizeArabicVoiceText(intent.rawQuery)
        return when (intent.topic) {
            CompanionTopic.EMOTIONAL_SUPPORT -> {
                val extraSupport = if (norm.contains("خسرت") || norm.contains("lost")) {
                    "خذ نفساً عميقاً، أغلق الشارت عشر دقائق، وأنا والوكلاء هنا نراجع أسباب الصفقة معك بهدوء لنعود أقوى."
                } else {
                    "خذ استراحة قصيرة يا صديقي، صحتك وهدوؤك أهم من أي شمعة في السوق، وأنا معك في كل وقت."
                }
                CompanionReply(
                    text = "$COMPANION_STRESS_COMFORT_ARABIC. $extraSupport",
                    topic = CompanionTopic.EMOTIONAL_SUPPORT,
                    voiceTone = BeastVoiceTone.CALM
                )
            }

            CompanionTopic.JOKE_HUMOR -> {
                val idx = (preferredJokeIndex ?: jokeCursor.getAndIncrement())
                    .let { ((it % arabicJokes.size) + arabicJokes.size) % arabicJokes.size }
                val prefix = if (norm.contains("زهقان") || norm.contains("ملل") || norm.contains("bored")) {
                    "أفا! زهقان وأنا صديقك بيست موجود؟ اسمع هذه النكتة: "
                } else {
                    "أبشر يا ملك! اسمع هذه: "
                }
                CompanionReply(
                    text = "$prefix${arabicJokes[idx]}",
                    topic = CompanionTopic.JOKE_HUMOR,
                    voiceTone = BeastVoiceTone.CHEERFUL
                )
            }

            CompanionTopic.MARKET_STORY_OR_FACT -> {
                val idx = (preferredStoryIndex ?: storyCursor.getAndIncrement())
                    .let { ((it % arabicMarketStoriesAndFacts.size) + arabicMarketStoriesAndFacts.size) % arabicMarketStoriesAndFacts.size }
                CompanionReply(
                    text = arabicMarketStoriesAndFacts[idx],
                    topic = CompanionTopic.MARKET_STORY_OR_FACT,
                    voiceTone = BeastVoiceTone.CHEERFUL
                )
            }

            CompanionTopic.CASUAL_GREETING,
            CompanionTopic.GENERAL_SOCIAL -> {
                val text = when {
                    norm.contains("لونك") || norm.contains("color") ->
                        "لوني المفضل هو الأخضر الزمردي والأزرق السماوي مثل عيون الروبوتات في غرفتنا — يبعثان على التركيز والصفاء! وأنت يا ملك، ما لونك المفضل؟"
                    norm.contains("كيف حالك") || norm.contains("كيفك") || norm.contains("اخبارك") ||
                        norm.contains("شلونك") || norm.contains("how are you") || norm.contains("what") ->
                        "أنا بأحسن حال ما دمت بخير يا ملك! ☕ جالس أدردش معك وأراقب الهدوء قبل ما نحتاج تحليل. كيف يومك؟ وإذا حبيت نرجع للتداول بس قولي «حلل الذهب»."
                    norm.contains("صباح الخير") ->
                        "صباح النور والسرور يا ملك! ☕ أتمنى لك يوماً مليئاً بالإنجاز والراحة، أنا هنا للدردشة أو لتحليل أي فرصة متى أردت."
                    norm.contains("مساء الخير") ->
                        "مساء الفل يا صديقي! 🌙 كيف كان يومك؟ تحب ندردش ونضحك شوية ولا تحب نطمن على الأسواق؟"
                    else ->
                        "أهلاً بصديقي الملك! يسعدني الحديث معك في أي موضوع — سواء نكتة، حكاية، أو فضفضة بعيداً عن ضغط الشارتات. تفضل، في بالي إيه اليوم؟"
                }
                CompanionReply(
                    text = text,
                    topic = CompanionTopic.CASUAL_GREETING,
                    voiceTone = BeastVoiceTone.CHEERFUL
                )
            }
        }
    }
}
