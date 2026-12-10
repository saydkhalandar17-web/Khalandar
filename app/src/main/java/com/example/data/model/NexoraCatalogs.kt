package com.example.data.model

data class LanguageOption(
    val name: String,
    val nativeLabel: String,
    val bcp47Tag: String
)

enum class ToolIntegrationType(val label: String) {
    NATIVE_GEMINI("Built-in NEXORA AI"),
    AUTHORIZED_LINK("Authorized Official Link"),
    EXTERNAL_API_REQUIRED("External API Required")
}

data class AiToolItem(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val integrationType: ToolIntegrationType,
    val presetPrompt: String = "",
    val targetMode: ChatMode = ChatMode.CHAT,
    val externalUrl: String? = null
)

data class SocialIntegrationItem(
    val name: String,
    val subtitle: String,
    val url: String,
    val category: String
)

object NexoraCatalogs {
    const val FOUNDER_NAME = "Khalandar"
    const val FOUNDER_EMAIL = "saydkhalandar17@gmail.com"
    const val BRAND_NAME = "NEXORA AI"
    const val VISION_TAGLINE = "ONE PLATFORM. MULTIPLE AI CAPABILITIES. WORLDWIDE ACCESS."

    val supportedLanguages = listOf(
        LanguageOption("Auto-Detect", "Global Auto", "en-US"),
        LanguageOption("English", "English", "en-US"),
        LanguageOption("Hindi", "हिन्दी", "hi-IN"),
        LanguageOption("Kannada", "ಕನ್ನಡ", "kn-IN"),
        LanguageOption("Urdu", "اردو", "ur-PK"),
        LanguageOption("Arabic", "العربية", "ar-SA"),
        LanguageOption("Spanish", "Español", "es-ES"),
        LanguageOption("French", "Français", "fr-FR"),
        LanguageOption("German", "Deutsch", "de-DE"),
        LanguageOption("Chinese", "中文", "zh-CN"),
        LanguageOption("Japanese", "日本語", "ja-JP"),
        LanguageOption("Korean", "한국어", "ko-KR"),
        LanguageOption("Portuguese", "Português", "pt-BR"),
        LanguageOption("Russian", "Русский", "ru-RU"),
        LanguageOption("Tamil", "தமிழ்", "ta-IN"),
        LanguageOption("Telugu", "తెలుగు", "te-IN"),
        LanguageOption("Bengali", "বাংলা", "bn-IN"),
        LanguageOption("Marathi", "मराठी", "mr-IN"),
        LanguageOption("Italian", "Italiano", "it-IT"),
        LanguageOption("Turkish", "Türkçe", "tr-TR")
    )

    val codingLanguages = listOf(
        "Kotlin", "Python", "JavaScript", "HTML", "CSS",
        "Java", "C", "C++", "PHP", "SQL", "React", "Node.js"
    )

    val codingActions = listOf(
        "Generate Code",
        "Explain Code",
        "Debug Errors",
        "Fix Syntax",
        "Website Project",
        "Android Template",
        "Project Docs"
    )

    val toolCategories = listOf(
        "All",
        "Writing AI",
        "Coding AI",
        "Image AI",
        "Video AI",
        "Audio AI",
        "Business AI",
        "Education AI",
        "Marketing AI",
        "Productivity AI",
        "Research AI"
    )

    val aiTools = listOf(
        AiToolItem(
            id = "writing_article",
            name = "Executive AI Writer",
            category = "Writing AI",
            description = "Draft articles, essays, emails, and polished reports in any language.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            presetPrompt = "Write a well-structured, engaging article on: ",
            targetMode = ChatMode.CHAT
        ),
        AiToolItem(
            id = "writing_resume",
            name = "ATS Resume Architect",
            category = "Writing AI",
            description = "Create tailored resumes, bullet achievements, and cover letters.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            presetPrompt = "Create an ATS-optimized professional resume and cover letter for the role of: ",
            targetMode = ChatMode.CHAT
        ),
        AiToolItem(
            id = "coding_generator",
            name = "Full-Stack Code Studio",
            category = "Coding AI",
            description = "Generate, debug, and document HTML, Python, Kotlin, React, SQL & more.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            targetMode = ChatMode.CODING
        ),
        AiToolItem(
            id = "coding_android",
            name = "Android Compose Scaffolder",
            category = "Coding AI",
            description = "Generate Jetpack Compose + MVVM + Material 3 project blueprints.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            presetPrompt = "Generate a clean Jetpack Compose + ViewModel screen template for: ",
            targetMode = ChatMode.CODING
        ),
        AiToolItem(
            id = "image_gen",
            name = "Nano Banana Image Creator",
            category = "Image AI",
            description = "Synthesize and edit high-resolution images directly inside NEXORA AI.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            targetMode = ChatMode.IMAGE
        ),
        AiToolItem(
            id = "image_vision",
            name = "Visual Intelligence Scanner",
            category = "Image AI",
            description = "Upload any photo from your gallery for deep multimodal AI analysis.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            targetMode = ChatMode.IMAGE
        ),
        AiToolItem(
            id = "video_script",
            name = "AI Video Script & Storyboard",
            category = "Video AI",
            description = "Generate scene-by-scene scripts, hooks, and shot lists for creators.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            presetPrompt = "Create a scene-by-scene video script, visual cues, and voiceover for: ",
            targetMode = ChatMode.CHAT
        ),
        AiToolItem(
            id = "video_render_external",
            name = "Cloud Video Rendering API",
            category = "Video AI",
            description = "Direct MP4 video synthesis requires an authorized third-party video API (not bundled in free tier).",
            integrationType = ToolIntegrationType.EXTERNAL_API_REQUIRED,
            externalUrl = "https://ai.google.dev/"
        ),
        AiToolItem(
            id = "audio_voice",
            name = "NEXORA Voice & Speech AI",
            category = "Audio AI",
            description = "Real-time speech recognition, AI voice answers, and voice translation.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            targetMode = ChatMode.VOICE
        ),
        AiToolItem(
            id = "audio_music_external",
            name = "Third-Party Music Stem API",
            category = "Audio AI",
            description = "External commercial audio stem generation requires separate API authorization.",
            integrationType = ToolIntegrationType.EXTERNAL_API_REQUIRED,
            externalUrl = "https://ai.google.dev/"
        ),
        AiToolItem(
            id = "business_deck",
            name = "Presentation & Pitch Deck AI",
            category = "Business AI",
            description = "Build slide-by-slide investor pitch decks, executive summaries, and KPIs.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            presetPrompt = "Create a 10-slide executive presentation outline with speaker notes for: ",
            targetMode = ChatMode.CHAT
        ),
        AiToolItem(
            id = "business_data",
            name = "Business & Data Strategist",
            category = "Business AI",
            description = "Analyze spreadsheets, CSV metrics, market sizing, and growth strategy.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            presetPrompt = "Perform a structured business and data analysis for: ",
            targetMode = ChatMode.CHAT
        ),
        AiToolItem(
            id = "edu_math",
            name = "AI Mathematics & STEM Tutor",
            category = "Education AI",
            description = "Step-by-step calculus, algebra, physics, and exam preparation.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            presetPrompt = "Solve step-by-step and teach the underlying concept clearly: ",
            targetMode = ChatMode.CHAT
        ),
        AiToolItem(
            id = "edu_pdf",
            name = "PDF & Textbook Summarizer",
            category = "Education AI",
            description = "Open PDFs and study notes for instant summaries and Q&A.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            targetMode = ChatMode.DOCUMENT
        ),
        AiToolItem(
            id = "marketing_campaign",
            name = "Growth & Ad Copy Engine",
            category = "Marketing AI",
            description = "Craft SEO hooks, social campaigns, product positioning, and landing copy.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            presetPrompt = "Design a multi-channel marketing campaign with hooks and CTAs for: ",
            targetMode = ChatMode.CHAT
        ),
        AiToolItem(
            id = "prod_translate",
            name = "Worldwide Language Translator",
            category = "Productivity AI",
            description = "Instant translation across Hindi, Kannada, Urdu, Arabic, English & 15+ languages.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            targetMode = ChatMode.TRANSLATE
        ),
        AiToolItem(
            id = "prod_doc_qa",
            name = "Document Intelligence",
            category = "Productivity AI",
            description = "Extract action items, clauses, and summaries from uploaded PDFs or text files.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            targetMode = ChatMode.DOCUMENT
        ),
        AiToolItem(
            id = "research_deep",
            name = "AI Research Synthesizer",
            category = "Research AI",
            description = "Structured literature reviews, pros/cons matrices, and hypothesis testing.",
            integrationType = ToolIntegrationType.NATIVE_GEMINI,
            presetPrompt = "Conduct a structured research breakdown with key findings, tradeoffs, and open questions on: ",
            targetMode = ChatMode.CHAT
        )
    )

    val socialIntegrations = listOf(
        SocialIntegrationItem("Google", "Official Search & Workspace", "https://www.google.com", "Web"),
        SocialIntegrationItem("YouTube", "Creator Studio & Learning", "https://www.youtube.com", "Video"),
        SocialIntegrationItem("GitHub", "Open-Source Repositories", "https://github.com", "Developer"),
        SocialIntegrationItem("LinkedIn", "Professional Network", "https://www.linkedin.com", "Business"),
        SocialIntegrationItem("X (Twitter)", "Real-Time Tech Updates", "https://x.com", "Social"),
        SocialIntegrationItem("Instagram", "Visual Creator Hub", "https://www.instagram.com", "Social"),
        SocialIntegrationItem("Facebook", "Community & Pages", "https://www.facebook.com", "Social"),
        SocialIntegrationItem("WhatsApp", "Messaging Portal", "https://www.whatsapp.com", "Messaging"),
        SocialIntegrationItem("Telegram", "Channels & Bot Platform", "https://telegram.org", "Messaging"),
        SocialIntegrationItem("Firebase Console", "Cloud Backend Portal", "https://console.firebase.google.com", "Cloud")
    )
}
