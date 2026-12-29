package com.ailauncher.domain.usecase

import com.ailauncher.domain.ai.SystemPrompts
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.CategoryNames
import com.ailauncher.domain.model.DeclaredCategory
import com.ailauncher.domain.model.DetailedCategory
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** DETAILED_CATEGORIES (1.35): the owner's category list, the instant sorter and the model's prompt. */
class DetailedCategoriesTest {

    /** The list as the owner wrote it, in their order (the drawer shows it in this order). */
    private val ownersList = listOf(
        "AI & Assistants", "Office & Productivity", "Games", "Chat & Messaging", "Social Media", "Security & Privacy",
        "Finance & Banking", "Shopping", "Entertainment & Streaming", "Music & Audio", "Video & Photo", "Photography & Editing",
        "News & Reading", "Education & Learning", "Health & Fitness", "Travel & Maps", "Food & Delivery", "Utilities & Tools",
        "System & Settings", "File Management", "Cloud Storage", "Browsers", "VPN & Network", "Dating", "Lifestyle",
        "Parenting & Family", "Sports", "Weather", "Business", "Developer Tools", "Accessibility", "Wearables",
        "Smart Home & IoT", "Automotive", "Books & Comics", "Podcasts & Radio", "Notes & To-Do", "Calendar & Email",
        "Calls & Contacts", "Translation & Dictionaries", "Scanner & PDF", "Keyboards & Launchers", "Themes & Widgets",
        "Cleaners & Battery", "Antivirus & Password Managers", "Crypto & Investments", "Budgeting & Tax",
        "Government & Local Services", "Ride Sharing & Transit", "Hotels & Flights", "Events & Tickets",
        "Recipes & Restaurants", "Fashion & Beauty", "Home & DIY", "Gardening", "Pets", "Baby & Kids", "Meditation & Sleep",
        "Medical", "Language Learning", "Coding & Learning", "Remote Desktop & Control", "Video Conferencing & Team Chat",
        "Project Management & CRM", "Accounting & Invoicing", "Inventory & POS", "HR & Collaboration", "Backup & File Transfer",
        "Ad Blockers & Parental Controls", "Device Management", "QR & Barcode", "Calculators & Converters", "Clock & Alarm",
        "Flashlight & Compass", "Sound & Screen Recorders", "Casting & Remote", "Public Transport & Parking",
        "Streaming Devices", "Music Production", "Art & Design", "3D & Drawing", "Live Streaming", "Forums & Blogging",
        "Professional Networking", "Microblogging", "Photo Sharing", "Video Sharing", "Audiobooks", "Magazines",
        "Exam Prep & Flashcards", "Document Printing",
    )

    @Test
    fun theListIsTheOwnersInTheirOrder() {
        assertThat(DetailedCategory.entries.map { it.displayName }).containsExactlyElementsIn(ownersList).inOrder()
        assertThat(DetailedCategory.entries).hasSize(91)
    }

    @Test
    fun storedNamesNeverClashWithTheBroadOnes() {
        // The app_categories table holds both kinds of name, so one must never mean two things.
        val broad = AppCategory.entries.map { it.name }.toSet()
        DetailedCategory.entries.forEach { assertWithMessage(it.name).that(it.name).isNotIn(broad) }
        assertThat(DetailedCategory.entries.map { it.displayName.lowercase() }.toSet()).hasSize(DetailedCategory.entries.size)
    }

    @Test
    fun everyBroadGroupHasItsUsualDetailedCategory() {
        AppCategory.entries.forEach { group ->
            assertWithMessage(group.name).that(DetailedCategory.forGroup(group).group).isEqualTo(group)
        }
        assertThat(DetailedCategory.forGroup(AppCategory.PRODUCTIVITY)).isEqualTo(DetailedCategory.OFFICE_PRODUCTIVITY)
    }

    @Test
    fun lookupIsLenient() {
        assertThat(DetailedCategory.fromName("chat and messaging")).isEqualTo(DetailedCategory.CHAT_MESSAGING)
        assertThat(DetailedCategory.fromName(" \"Video Conferencing & Team Chat\" ")).isEqualTo(DetailedCategory.VIDEO_CONFERENCING)
        assertThat(DetailedCategory.fromName("NOTES_TODO")).isEqualTo(DetailedCategory.NOTES_TODO)
        assertThat(DetailedCategory.fromName("games")).isEqualTo(DetailedCategory.GAMING)
        assertThat(DetailedCategory.fromName("Productivity")).isNull()
        assertThat(DetailedCategory.fromName("")).isNull()
    }

    @Test
    fun storedValuesFromBothVersionsAreRead() {
        assertThat(CategoryNames.read("CHAT_MESSAGING")).isEqualTo(AppCategory.COMMUNICATION to DetailedCategory.CHAT_MESSAGING)
        assertThat(CategoryNames.read("MEDIA")).isEqualTo(AppCategory.MEDIA to null)
        assertThat(CategoryNames.read("SOMETHING")).isEqualTo(null to null)
        // Imports: a profile from either version, by name or display name.
        assertThat(CategoryNames.stored("GAMES")).isEqualTo("GAMES")
        assertThat(CategoryNames.stored("Chat & Messaging")).isEqualTo("CHAT_MESSAGING")
        assertThat(CategoryNames.stored("Media")).isEqualTo("MEDIA")
        assertThat(CategoryNames.stored("Not a category")).isNull()
    }

    @Test
    fun wellKnownAppsAreCertain() {
        val cases = mapOf(
            "com.whatsapp" to DetailedCategory.CHAT_MESSAGING,
            "com.whatsapp.w4b" to DetailedCategory.BUSINESS,
            "com.google.android.apps.docs" to DetailedCategory.CLOUD_STORAGE,
            "com.google.android.apps.docs.editors.sheets" to DetailedCategory.OFFICE_PRODUCTIVITY,
            "com.microsoft.office.outlook" to DetailedCategory.CALENDAR_EMAIL,
            "com.microsoft.office.word" to DetailedCategory.OFFICE_PRODUCTIVITY,
            "com.google.android.keep" to DetailedCategory.NOTES_TODO,
            "com.google.android.gm" to DetailedCategory.CALENDAR_EMAIL,
            "com.google.android.youtube" to DetailedCategory.VIDEO_SHARING,
            "com.instagram.android" to DetailedCategory.PHOTO_SHARING,
            "com.twitter.android" to DetailedCategory.MICROBLOGGING,
            "in.swiggy.android" to DetailedCategory.FOOD_DELIVERY,
            "com.phonepe.app" to DetailedCategory.FINANCE_BANKING,
            "com.zerodha.kite3" to DetailedCategory.CRYPTO_INVESTMENTS,
            "com.microsoft.teams" to DetailedCategory.VIDEO_CONFERENCING,
            "com.microsoft.windowsintune.companyportal" to DetailedCategory.DEVICE_MANAGEMENT,
            "com.supercell.clashofclans" to DetailedCategory.GAMING,
            "com.openai.chatgpt" to DetailedCategory.AI_ASSISTANTS,
            "com.android.settings" to DetailedCategory.SYSTEM_SETTINGS,
        )
        cases.forEach { (pkg, expected) -> assertWithMessage(pkg).that(DetailedCategorizer.known(pkg)).isEqualTo(expected) }
        assertThat(DetailedCategorizer.known("com.example.unknown")).isNull()
        // A sub-package only matches at a dot: "com.whatsappx" is not WhatsApp.
        assertThat(DetailedCategorizer.known("com.whatsappx")).isNull()
        assertThat(DetailedCategorizer.knownCount).isGreaterThan(600)
    }

    @Test
    fun keywordGuessesPickTheSpecificCategory() {
        val cases = mapOf(
            "Acme Bank" to DetailedCategory.FINANCE_BANKING,
            "Phone Clone" to DetailedCategory.BACKUP_TRANSFER,
            "Quick Notes" to DetailedCategory.NOTES_TODO,
            "QR Scanner" to DetailedCategory.QR_BARCODE,
            "PDF Scanner" to DetailedCategory.SCANNER_PDF,
            "Cricket Live Scores" to DetailedCategory.SPORTS,
            "Daily Horoscope" to DetailedCategory.LIFESTYLE,
            "Weather Forecast" to DetailedCategory.WEATHER,
            "Delhi Metro Rail" to DetailedCategory.PUBLIC_TRANSPORT_PARKING,
            "AI Photo Editor" to DetailedCategory.PHOTO_EDITING,
            "AI Chat Assistant" to DetailedCategory.AI_ASSISTANTS,
            "Calculator Plus" to DetailedCategory.CALCULATORS_CONVERTERS,
            "File Manager" to DetailedCategory.FILE_MANAGEMENT,
            "Galaxy Store" to DetailedCategory.SYSTEM_SETTINGS,
            "Caller ID" to DetailedCategory.CALLS_CONTACTS,
            "Voice Recorder" to DetailedCategory.RECORDERS,
            "Home Workout" to DetailedCategory.HEALTH_FITNESS,
            "Learn English" to DetailedCategory.LANGUAGE_LEARNING,
            "JEE Mock Tests" to DetailedCategory.EXAM_PREP,
            "Expense Tracker" to DetailedCategory.BUDGETING_TAX,
        )
        cases.forEach { (label, expected) ->
            assertWithMessage(label).that(DetailedCategorizer.guess("com.example.app", label)).isEqualTo(expected)
        }
    }

    @Test
    fun androidsOwnCategoryIsOnlyALastGuess() {
        // Nothing in the name: what the app declares is used, but only a game is certain.
        assertThat(DetailedCategorizer.guess("com.acme.zorbo", "Zorbo")).isNull()
        assertThat(DetailedCategorizer.guess("com.acme.zorbo", "Zorbo", DeclaredCategory.PRODUCTIVITY)).isEqualTo(DetailedCategory.OFFICE_PRODUCTIVITY)
        assertThat(DetailedCategorizer.certain("com.acme.zorbo", DeclaredCategory.PRODUCTIVITY)).isNull()
        assertThat(DetailedCategorizer.certain("com.acme.zorbo", DeclaredCategory.GAME)).isEqualTo(DetailedCategory.GAMING)
        // A name says more than the declaration: a notes app that calls itself "productivity".
        assertThat(DetailedCategorizer.guess("com.acme.memo", "Memo Pad", DeclaredCategory.PRODUCTIVITY)).isEqualTo(DetailedCategory.NOTES_TODO)
    }

    @Test
    fun theModelSeesEveryCategoryAndCanOnlyAnswerWithOne() {
        DetailedCategory.entries.forEach { assertThat(SystemPrompts.detailedCategorizer).contains(it.displayName + " (") }
        // About 1,100 to 1,250 tokens: with 8 apps and their answers it still fits a 2048-token context.
        assertThat(SystemPrompts.detailedCategorizer.length).isLessThan(4_300)
        val grammar = SystemPrompts.detailedCategorizerGrammar(listOf("com.whatsapp", "org.example_app"))
        assertThat(grammar).contains("""key ::= "\"com.whatsapp\"" | "\"org.example_app\""""")
        DetailedCategory.entries.forEach { assertThat(grammar).contains("\"\\\"${it.displayName}\\\"\"") }
    }

    @Test
    fun parsesTheModelsAnswer() {
        val output = """{"com.whatsapp": "Chat & Messaging", "com.notes": "Notes & To-Do", "com.x": "Productivity", "com.other": "Games"}"""
        assertThat(CategorizeAppsUseCase.parseDetailed(output, setOf("com.whatsapp", "com.notes", "com.x"))).containsExactly(
            "com.whatsapp", DetailedCategory.CHAT_MESSAGING,
            "com.notes", DetailedCategory.NOTES_TODO,
        )
        assertThat(CategorizeAppsUseCase.parseDetailed("no json", setOf("a"))).isEmpty()
    }
}
