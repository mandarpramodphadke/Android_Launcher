package com.ailauncher.domain.model

import java.util.Locale

/**
 * DETAILED_CATEGORIES (1.35): the owner's list of app categories, in the order the drawer shows
 * them. Each belongs to one broad [AppCategory] ([group]), which the rest of the launcher keeps using
 * (smart folders, suggestions in the car or with headphones, work mode), so nothing that reads
 * `AppInfo.category` changes.
 *
 * Stored by [name] in the `app_categories` table, where older versions stored an [AppCategory]
 * name; no name is used by both (hence [GAMING] and [SHOPPING_STORES]). [examples] are for the
 * model and for the category picker.
 */
enum class DetailedCategory(val displayName: String, val group: AppCategory, val examples: String) {
    AI_ASSISTANTS("AI & Assistants", AppCategory.PRODUCTIVITY, "ChatGPT, Gemini, Copilot, Perplexity"),
    OFFICE_PRODUCTIVITY("Office & Productivity", AppCategory.PRODUCTIVITY, "Word, Excel, Docs, Sheets, WPS"),
    GAMING("Games", AppCategory.GAMES, "every kind of game"),
    CHAT_MESSAGING("Chat & Messaging", AppCategory.COMMUNICATION, "WhatsApp, Telegram, Signal, Messages"),
    SOCIAL_MEDIA("Social Media", AppCategory.SOCIAL, "Facebook, Snapchat, ShareChat"),
    SECURITY_PRIVACY("Security & Privacy", AppCategory.UTILITIES, "authenticators, app lock, Find My Device"),
    FINANCE_BANKING("Finance & Banking", AppCategory.FINANCE, "banks, UPI, PhonePe, Google Pay, Paytm"),
    SHOPPING_STORES("Shopping", AppCategory.SHOPPING, "Amazon, Flipkart, Meesho"),
    ENTERTAINMENT_STREAMING("Entertainment & Streaming", AppCategory.MEDIA, "Netflix, Prime Video, Hotstar"),
    MUSIC_AUDIO("Music & Audio", AppCategory.MEDIA, "Spotify, YouTube Music, JioSaavn"),
    VIDEO_PHOTO("Video & Photo", AppCategory.PHOTOGRAPHY, "camera, gallery, Google Photos, VLC"),
    PHOTO_EDITING("Photography & Editing", AppCategory.PHOTOGRAPHY, "Snapseed, Lightroom, CapCut, PicsArt"),
    NEWS_READING("News & Reading", AppCategory.NEWS, "Google News, Inshorts, Wikipedia"),
    EDUCATION_LEARNING("Education & Learning", AppCategory.EDUCATION, "Classroom, Coursera, Khan Academy"),
    HEALTH_FITNESS("Health & Fitness", AppCategory.HEALTH, "Fit, Strava, HealthifyMe"),
    TRAVEL_MAPS("Travel & Maps", AppCategory.TRAVEL, "Google Maps, Waze, Tripadvisor"),
    FOOD_DELIVERY("Food & Delivery", AppCategory.SHOPPING, "Swiggy, Zomato, Blinkit, Zepto"),
    UTILITIES_TOOLS("Utilities & Tools", AppCategory.UTILITIES, "tools that fit no other category"),
    SYSTEM_SETTINGS("System & Settings", AppCategory.UTILITIES, "Settings, Play Store, Digital Wellbeing"),
    FILE_MANAGEMENT("File Management", AppCategory.UTILITIES, "Files, file managers, ZIP"),
    CLOUD_STORAGE("Cloud Storage", AppCategory.UTILITIES, "Drive, OneDrive, Dropbox"),
    BROWSERS("Browsers", AppCategory.UTILITIES, "Chrome, Firefox, Edge, Brave"),
    VPN_NETWORK("VPN & Network", AppCategory.UTILITIES, "VPNs, 1.1.1.1, Speedtest, Jio, Airtel"),
    DATING("Dating", AppCategory.SOCIAL, "Tinder, Bumble, Hinge, matrimony"),
    LIFESTYLE("Lifestyle", AppCategory.SHOPPING, "astrology, quotes, religion, daily life"),
    PARENTING_FAMILY("Parenting & Family", AppCategory.HEALTH, "pregnancy, family locator"),
    SPORTS("Sports", AppCategory.NEWS, "Cricbuzz, ESPN, fantasy sports"),
    WEATHER("Weather", AppCategory.NEWS, "weather and air quality"),
    BUSINESS("Business", AppCategory.PRODUCTIVITY, "WhatsApp Business, business tools"),
    DEVELOPER_TOOLS("Developer Tools", AppCategory.UTILITIES, "Termux, GitHub, SSH"),
    ACCESSIBILITY("Accessibility", AppCategory.UTILITIES, "TalkBack, Voice Access, Live Transcribe"),
    WEARABLES("Wearables", AppCategory.UTILITIES, "Galaxy Wearable, Wear OS, Zepp, NoiseFit"),
    SMART_HOME("Smart Home & IoT", AppCategory.UTILITIES, "Google Home, Alexa, SmartThings"),
    AUTOMOTIVE("Automotive", AppCategory.TRAVEL, "Android Auto, car apps"),
    BOOKS_COMICS("Books & Comics", AppCategory.NEWS, "Kindle, Play Books, Webtoon"),
    PODCASTS_RADIO("Podcasts & Radio", AppCategory.MEDIA, "Pocket Casts, radio"),
    NOTES_TODO("Notes & To-Do", AppCategory.PRODUCTIVITY, "Keep, Todoist, Notion, OneNote"),
    CALENDAR_EMAIL("Calendar & Email", AppCategory.PRODUCTIVITY, "Gmail, Outlook, Calendar"),
    CALLS_CONTACTS("Calls & Contacts", AppCategory.COMMUNICATION, "Phone, Contacts, Truecaller"),
    TRANSLATION_DICTIONARIES("Translation & Dictionaries", AppCategory.EDUCATION, "Google Translate, dictionaries"),
    SCANNER_PDF("Scanner & PDF", AppCategory.PRODUCTIVITY, "Adobe Scan, Acrobat, CamScanner"),
    KEYBOARDS_LAUNCHERS("Keyboards & Launchers", AppCategory.UTILITIES, "Gboard, SwiftKey, launchers"),
    THEMES_WIDGETS("Themes & Widgets", AppCategory.UTILITIES, "themes, wallpapers, KWGT"),
    CLEANERS_BATTERY("Cleaners & Battery", AppCategory.UTILITIES, "device care, cleaners, battery"),
    ANTIVIRUS_PASSWORDS("Antivirus & Password Managers", AppCategory.UTILITIES, "Avast, Bitwarden, 1Password"),
    CRYPTO_INVESTMENTS("Crypto & Investments", AppCategory.FINANCE, "Kite, Groww, Binance"),
    BUDGETING_TAX("Budgeting & Tax", AppCategory.FINANCE, "expense trackers, Splitwise, tax"),
    GOVERNMENT_SERVICES("Government & Local Services", AppCategory.UTILITIES, "DigiLocker, UMANG, mAadhaar"),
    RIDE_SHARING_TRANSIT("Ride Sharing & Transit", AppCategory.TRAVEL, "Uber, Ola, Rapido, IRCTC, redBus"),
    HOTELS_FLIGHTS("Hotels & Flights", AppCategory.TRAVEL, "MakeMyTrip, Booking.com, Airbnb"),
    EVENTS_TICKETS("Events & Tickets", AppCategory.SHOPPING, "BookMyShow, event tickets"),
    RECIPES_RESTAURANTS("Recipes & Restaurants", AppCategory.SHOPPING, "recipes, restaurant guides"),
    FASHION_BEAUTY("Fashion & Beauty", AppCategory.SHOPPING, "Myntra, Ajio, Nykaa"),
    HOME_DIY("Home & DIY", AppCategory.SHOPPING, "Urban Company, IKEA, home decor"),
    GARDENING("Gardening", AppCategory.SHOPPING, "plant care, plant identifiers"),
    PETS("Pets", AppCategory.SHOPPING, "pet care"),
    BABY_KIDS("Baby & Kids", AppCategory.EDUCATION, "YouTube Kids, baby trackers"),
    MEDITATION_SLEEP("Meditation & Sleep", AppCategory.HEALTH, "Calm, Headspace, sleep trackers"),
    MEDICAL("Medical", AppCategory.HEALTH, "Practo, 1mg, PharmEasy, ABHA"),
    LANGUAGE_LEARNING("Language Learning", AppCategory.EDUCATION, "Duolingo, Babbel"),
    CODING_LEARNING("Coding & Learning", AppCategory.EDUCATION, "Sololearn, Mimo, Pydroid"),
    REMOTE_DESKTOP("Remote Desktop & Control", AppCategory.UTILITIES, "TeamViewer, AnyDesk, Chrome Remote Desktop"),
    VIDEO_CONFERENCING("Video Conferencing & Team Chat", AppCategory.COMMUNICATION, "Zoom, Teams, Meet, Slack"),
    PROJECT_MANAGEMENT("Project Management & CRM", AppCategory.PRODUCTIVITY, "Trello, Asana, Jira"),
    ACCOUNTING_INVOICING("Accounting & Invoicing", AppCategory.FINANCE, "Vyapar, Khatabook, Zoho Books"),
    INVENTORY_POS("Inventory & POS", AppCategory.PRODUCTIVITY, "Shopify, point of sale, merchant apps"),
    HR_COLLABORATION("HR & Collaboration", AppCategory.PRODUCTIVITY, "Workday, greytHR, Zoho People"),
    BACKUP_TRANSFER("Backup & File Transfer", AppCategory.UTILITIES, "Smart Switch, ShareMe, Clone Phone"),
    ADBLOCK_PARENTAL("Ad Blockers & Parental Controls", AppCategory.UTILITIES, "Family Link, AdGuard"),
    DEVICE_MANAGEMENT("Device Management", AppCategory.UTILITIES, "Company Portal, Android Device Policy"),
    QR_BARCODE("QR & Barcode", AppCategory.UTILITIES, "QR and barcode scanners, Lens"),
    CALCULATORS_CONVERTERS("Calculators & Converters", AppCategory.UTILITIES, "Calculator, unit converters"),
    CLOCK_ALARM("Clock & Alarm", AppCategory.UTILITIES, "Clock, alarms, timers"),
    FLASHLIGHT_COMPASS("Flashlight & Compass", AppCategory.UTILITIES, "flashlight, compass, level"),
    RECORDERS("Sound & Screen Recorders", AppCategory.UTILITIES, "voice recorder, screen recorder"),
    CASTING_REMOTE("Casting & Remote", AppCategory.MEDIA, "TV remotes, casting, screen mirroring"),
    PUBLIC_TRANSPORT_PARKING("Public Transport & Parking", AppCategory.TRAVEL, "metro, Citymapper, parking"),
    STREAMING_DEVICES("Streaming Devices", AppCategory.MEDIA, "Fire TV, Roku"),
    MUSIC_PRODUCTION("Music Production", AppCategory.MEDIA, "BandLab, tuners, karaoke"),
    ART_DESIGN("Art & Design", AppCategory.PHOTOGRAPHY, "Canva, Adobe Express, Figma"),
    DRAWING_3D("3D & Drawing", AppCategory.PHOTOGRAPHY, "Sketchbook, ibis Paint, CAD"),
    LIVE_STREAMING("Live Streaming", AppCategory.MEDIA, "Twitch, Streamlabs"),
    FORUMS_BLOGGING("Forums & Blogging", AppCategory.SOCIAL, "Reddit, Quora, Medium, WordPress"),
    PROFESSIONAL_NETWORKING("Professional Networking", AppCategory.SOCIAL, "LinkedIn, Naukri, Indeed"),
    MICROBLOGGING("Microblogging", AppCategory.SOCIAL, "X, Threads, Mastodon, Bluesky"),
    PHOTO_SHARING("Photo Sharing", AppCategory.SOCIAL, "Instagram, Pinterest, Flickr"),
    VIDEO_SHARING("Video Sharing", AppCategory.MEDIA, "YouTube, TikTok, Moj, Josh"),
    AUDIOBOOKS("Audiobooks", AppCategory.MEDIA, "Audible, Pocket FM, Kuku FM"),
    MAGAZINES("Magazines", AppCategory.NEWS, "Magzter, Readly"),
    EXAM_PREP("Exam Prep & Flashcards", AppCategory.EDUCATION, "Anki, Quizlet, Testbook, Unacademy"),
    PRINTING("Document Printing", AppCategory.PRODUCTIVITY, "HP Smart, Epson, Canon PRINT"),
    ;

    companion object {
        /** Lenient lookup for model output, imports and picker values ("chat and messaging", "CHAT_MESSAGING"). */
        fun fromName(name: String?): DetailedCategory? {
            val value = name?.trim()?.removeSurrounding("\"")?.takeIf { it.isNotEmpty() } ?: return null
            entries.firstOrNull { it.name == value }?.let { return it }
            val key = key(value)
            return entries.firstOrNull { key(it.displayName) == key || key(it.name) == key }
        }

        /** Where an app sorted before 1.35 (one of the 13 broad categories) shows until it is sorted again. */
        fun forGroup(group: AppCategory): DetailedCategory = when (group) {
            AppCategory.PRODUCTIVITY -> OFFICE_PRODUCTIVITY
            AppCategory.COMMUNICATION -> CHAT_MESSAGING
            AppCategory.SOCIAL -> SOCIAL_MEDIA
            AppCategory.FINANCE -> FINANCE_BANKING
            AppCategory.SHOPPING -> SHOPPING_STORES
            AppCategory.MEDIA -> ENTERTAINMENT_STREAMING
            AppCategory.PHOTOGRAPHY -> VIDEO_PHOTO
            AppCategory.GAMES -> GAMING
            AppCategory.TRAVEL -> TRAVEL_MAPS
            AppCategory.HEALTH -> HEALTH_FITNESS
            AppCategory.EDUCATION -> EDUCATION_LEARNING
            AppCategory.NEWS -> NEWS_READING
            AppCategory.UTILITIES -> UTILITIES_TOOLS
        }

        private fun key(text: String) = text.lowercase(Locale.ROOT).replace("&", "and").filter { it.isLetterOrDigit() }
    }
}

/** What an app declares about itself in `android:appCategory` (Android's own short list). */
enum class DeclaredCategory { GAME, AUDIO, VIDEO, IMAGE, SOCIAL, NEWS, MAPS, PRODUCTIVITY, ACCESSIBILITY }

/** The value stored in `app_categories.category`: a [DetailedCategory] or (before 1.35) an [AppCategory] name. */
object CategoryNames {
    /** The name to store for [value] (an enum name or a display name of either list); null if it is neither. */
    fun stored(value: String?): String? {
        val v = value?.trim()?.removeSurrounding("\"")?.takeIf { it.isNotEmpty() } ?: return null
        DetailedCategory.entries.firstOrNull { it.name == v }?.let { return it.name }
        AppCategory.entries.firstOrNull { it.name == v }?.let { return it.name }
        DetailedCategory.fromName(v)?.let { return it.name }
        return AppCategory.fromName(v)?.name
    }

    /** The broad category and (from 1.35) the detailed one for a stored [value]. */
    fun read(value: String?): Pair<AppCategory?, DetailedCategory?> {
        if (value == null) return null to null
        DetailedCategory.entries.firstOrNull { it.name == value }?.let { return it.group to it }
        return AppCategory.entries.firstOrNull { it.name == value } to null
    }
}
