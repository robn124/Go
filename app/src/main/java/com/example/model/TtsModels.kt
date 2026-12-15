package com.example.model

enum class VoiceGender(val arabicLabel: String) {
    ALL("الكل"),
    FEMALE("أنثى"),
    MALE("ذكر"),
}

enum class DeliveryTone(
    val id: String,
    val arabicLabel: String,
    val styleInstruction: String,
) {
    NATURAL(
        id = "natural",
        arabicLabel = "طبيعي",
        styleInstruction = "natural, conversational, warm and clear pacing",
    ),
    CALM(
        id = "calm",
        arabicLabel = "هادئ ودافئ",
        styleInstruction = "calm, soothing, gentle and reassuring delivery",
    ),
    ENERGETIC(
        id = "energetic",
        arabicLabel = "حماسي ومشرق",
        styleInstruction = "upbeat, lively, expressive and engaging delivery",
    ),
    FORMAL(
        id = "formal",
        arabicLabel = "رسمي وواضح",
        styleInstruction = "clear, articulate, composed broadcast narrator style",
    ),
}

data class ArabicDialect(
    val code: String,
    val label: String,
    val emoji: String,
    val styleHint: String,
    val sampleText: String,
)

data class VoiceProfile(
    val name: String,
    val gender: VoiceGender,
    val arabicHint: String,
)

data class PlayerState(
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val currentPositionMs: Int = 0,
    val durationMs: Int = 0,
    val playbackSpeed: Float = 1.0f,
)

data class GeneratedAudioResult(
    val filePath: String,
    val voiceName: String,
    val dialectLabel: String,
    val dialectEmoji: String,
    val chunksCount: Int,
    val charactersCount: Int,
)

sealed interface TtsUiState {
    data object Idle : TtsUiState
    data class Generating(val currentChunk: Int = 1, val totalChunks: Int = 1) : TtsUiState
    data class Success(val result: GeneratedAudioResult, val notice: String) : TtsUiState
    data class Error(val message: String) : TtsUiState
}

object TtsCatalog {
    const val MAX_CHARACTERS = 5000

    val dialects: List<ArabicDialect> = listOf(
        ArabicDialect(
            code = "ar-IQ",
            label = "العراقية",
            emoji = "🇮🇶",
            styleHint = "Speak in an authentic Iraqi Arabic dialect (Baghdadi accent and natural Iraqi cadence)",
            sampleText = "شلونكم حبايب، اليوم الجو كلش حلو ومناسب نطلع نتمشى يم دجلة ونشرب جاي مهيل.",
        ),
        ArabicDialect(
            code = "ar-SA",
            label = "السعودية",
            emoji = "🇸🇦",
            styleHint = "Speak in an authentic Saudi Arabic dialect with natural Gulf/Najdi pronunciation",
            sampleText = "يا هلا والله ومسهلا، نورتونا اليوم ونتمنى لكم أوقات سعيدة ومليانة خير وبركة.",
        ),
        ArabicDialect(
            code = "ar-EG",
            label = "المصرية",
            emoji = "🇪🇬",
            styleHint = "Speak in an authentic Egyptian Arabic dialect (Cairene accent and warm Egyptian rhythm)",
            sampleText = "إزيكم عاملين إيه؟ النهارده يوم جميل أوي وبإذن الله نخلص كل شغلنا على خير.",
        ),
        ArabicDialect(
            code = "ar-JO",
            label = "الشامية",
            emoji = "🇯🇴",
            styleHint = "Speak in an authentic Levantine Arabic dialect with smooth natural pronunciation",
            sampleText = "يسعد مساكم جميعاً، الجو اليوم بيجنن وكتير مناسب لقعدة هادية مع فنجان قهوة.",
        ),
        ArabicDialect(
            code = "ar-AE",
            label = "الخليجية",
            emoji = "🇦🇪",
            styleHint = "Speak in an authentic Gulf Khaleeji Arabic dialect with natural Emirati/Gulf intonation",
            sampleText = "حياكم الله وبياكم، اليوم بنسولف عن فكرة جديدة وبنشارككم أجمل التفاصيل.",
        ),
        ArabicDialect(
            code = "ar-MA",
            label = "المغربية",
            emoji = "🇲🇦",
            styleHint = "Speak in an authentic Moroccan Arabic (Darija) dialect with natural Maghrebi cadence",
            sampleText = "أهلاً وسهلاً لاباس عليكم، كنتمنى ليكم نهار زوين ومليان بالنشاط والفرحة.",
        ),
        ArabicDialect(
            code = "ar",
            label = "فصحى",
            emoji = "📖",
            styleHint = "Speak in clear Modern Standard Arabic (Fusha) with accurate articulation and classical poise",
            sampleText = "أهلاً بكم في عالم الكلمة المسموعة، حيث تتحول الحروف المكتوبة إلى صوتٍ واضحٍ ونابضٍ بالحياة.",
        ),
    )

    val voices: List<VoiceProfile> = listOf(
        VoiceProfile("Kore", VoiceGender.FEMALE, "حازم وواضح"),
        VoiceProfile("Puck", VoiceGender.MALE, "حيوي ومشرق"),
        VoiceProfile("Aoede", VoiceGender.FEMALE, "لطيف وودود"),
        VoiceProfile("Charon", VoiceGender.MALE, "معلوماتي ومتزن"),
        VoiceProfile("Fenrir", VoiceGender.MALE, "متحمس ونشيط"),
        VoiceProfile("Leda", VoiceGender.FEMALE, "شاب وخفيف"),
        VoiceProfile("Orus", VoiceGender.MALE, "ثابت وواثق"),
        VoiceProfile("Zephyr", VoiceGender.FEMALE, "مشرق وحيوي"),
        VoiceProfile("Callirrhoe", VoiceGender.FEMALE, "سلس وطبيعي"),
        VoiceProfile("Autonoe", VoiceGender.FEMALE, "مشرق وودود"),
        VoiceProfile("Enceladus", VoiceGender.MALE, "هادئ ونَفَسي"),
        VoiceProfile("Iapetus", VoiceGender.MALE, "واضح ومباشر"),
        VoiceProfile("Umbriel", VoiceGender.MALE, "عفوي ومريح"),
        VoiceProfile("Algieba", VoiceGender.MALE, "ناعم ودافئ"),
        VoiceProfile("Despina", VoiceGender.FEMALE, "ناعم وهادئ"),
        VoiceProfile("Erinome", VoiceGender.FEMALE, "واضح ومطمئن"),
        VoiceProfile("Algenib", VoiceGender.MALE, "عميق ومميز"),
        VoiceProfile("Rasalgethi", VoiceGender.MALE, "سردي ومعلوماتي"),
        VoiceProfile("Laomedeia", VoiceGender.FEMALE, "حيوي ومتحمس"),
        VoiceProfile("Achernar", VoiceGender.FEMALE, "ناعم وقريب"),
    )

    fun findDialect(code: String): ArabicDialect =
        dialects.firstOrNull { it.code == code } ?: dialects.first()

    fun findVoice(name: String): VoiceProfile =
        voices.firstOrNull { it.name == name } ?: voices.first()

    fun findTone(id: String): DeliveryTone =
        DeliveryTone.entries.firstOrNull { it.id == id } ?: DeliveryTone.NATURAL
}
