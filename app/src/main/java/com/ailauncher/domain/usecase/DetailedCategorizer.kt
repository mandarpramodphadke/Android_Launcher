package com.ailauncher.domain.usecase

import com.ailauncher.domain.model.DeclaredCategory
import com.ailauncher.domain.model.DetailedCategory
import com.ailauncher.domain.model.DetailedCategory.ACCESSIBILITY
import com.ailauncher.domain.model.DetailedCategory.ACCOUNTING_INVOICING
import com.ailauncher.domain.model.DetailedCategory.ADBLOCK_PARENTAL
import com.ailauncher.domain.model.DetailedCategory.AI_ASSISTANTS
import com.ailauncher.domain.model.DetailedCategory.ANTIVIRUS_PASSWORDS
import com.ailauncher.domain.model.DetailedCategory.ART_DESIGN
import com.ailauncher.domain.model.DetailedCategory.AUDIOBOOKS
import com.ailauncher.domain.model.DetailedCategory.AUTOMOTIVE
import com.ailauncher.domain.model.DetailedCategory.BABY_KIDS
import com.ailauncher.domain.model.DetailedCategory.BACKUP_TRANSFER
import com.ailauncher.domain.model.DetailedCategory.BOOKS_COMICS
import com.ailauncher.domain.model.DetailedCategory.BROWSERS
import com.ailauncher.domain.model.DetailedCategory.BUDGETING_TAX
import com.ailauncher.domain.model.DetailedCategory.BUSINESS
import com.ailauncher.domain.model.DetailedCategory.CALCULATORS_CONVERTERS
import com.ailauncher.domain.model.DetailedCategory.CALENDAR_EMAIL
import com.ailauncher.domain.model.DetailedCategory.CALLS_CONTACTS
import com.ailauncher.domain.model.DetailedCategory.CASTING_REMOTE
import com.ailauncher.domain.model.DetailedCategory.CHAT_MESSAGING
import com.ailauncher.domain.model.DetailedCategory.CLEANERS_BATTERY
import com.ailauncher.domain.model.DetailedCategory.CLOCK_ALARM
import com.ailauncher.domain.model.DetailedCategory.CLOUD_STORAGE
import com.ailauncher.domain.model.DetailedCategory.CODING_LEARNING
import com.ailauncher.domain.model.DetailedCategory.CRYPTO_INVESTMENTS
import com.ailauncher.domain.model.DetailedCategory.DATING
import com.ailauncher.domain.model.DetailedCategory.DEVELOPER_TOOLS
import com.ailauncher.domain.model.DetailedCategory.DEVICE_MANAGEMENT
import com.ailauncher.domain.model.DetailedCategory.DRAWING_3D
import com.ailauncher.domain.model.DetailedCategory.EDUCATION_LEARNING
import com.ailauncher.domain.model.DetailedCategory.ENTERTAINMENT_STREAMING
import com.ailauncher.domain.model.DetailedCategory.EVENTS_TICKETS
import com.ailauncher.domain.model.DetailedCategory.EXAM_PREP
import com.ailauncher.domain.model.DetailedCategory.FASHION_BEAUTY
import com.ailauncher.domain.model.DetailedCategory.FILE_MANAGEMENT
import com.ailauncher.domain.model.DetailedCategory.FINANCE_BANKING
import com.ailauncher.domain.model.DetailedCategory.FLASHLIGHT_COMPASS
import com.ailauncher.domain.model.DetailedCategory.FOOD_DELIVERY
import com.ailauncher.domain.model.DetailedCategory.FORUMS_BLOGGING
import com.ailauncher.domain.model.DetailedCategory.GAMING
import com.ailauncher.domain.model.DetailedCategory.GARDENING
import com.ailauncher.domain.model.DetailedCategory.GOVERNMENT_SERVICES
import com.ailauncher.domain.model.DetailedCategory.HEALTH_FITNESS
import com.ailauncher.domain.model.DetailedCategory.HOME_DIY
import com.ailauncher.domain.model.DetailedCategory.HOTELS_FLIGHTS
import com.ailauncher.domain.model.DetailedCategory.HR_COLLABORATION
import com.ailauncher.domain.model.DetailedCategory.INVENTORY_POS
import com.ailauncher.domain.model.DetailedCategory.KEYBOARDS_LAUNCHERS
import com.ailauncher.domain.model.DetailedCategory.LANGUAGE_LEARNING
import com.ailauncher.domain.model.DetailedCategory.LIFESTYLE
import com.ailauncher.domain.model.DetailedCategory.LIVE_STREAMING
import com.ailauncher.domain.model.DetailedCategory.MAGAZINES
import com.ailauncher.domain.model.DetailedCategory.MEDICAL
import com.ailauncher.domain.model.DetailedCategory.MEDITATION_SLEEP
import com.ailauncher.domain.model.DetailedCategory.MICROBLOGGING
import com.ailauncher.domain.model.DetailedCategory.MUSIC_AUDIO
import com.ailauncher.domain.model.DetailedCategory.MUSIC_PRODUCTION
import com.ailauncher.domain.model.DetailedCategory.NEWS_READING
import com.ailauncher.domain.model.DetailedCategory.NOTES_TODO
import com.ailauncher.domain.model.DetailedCategory.OFFICE_PRODUCTIVITY
import com.ailauncher.domain.model.DetailedCategory.PARENTING_FAMILY
import com.ailauncher.domain.model.DetailedCategory.PETS
import com.ailauncher.domain.model.DetailedCategory.PHOTO_EDITING
import com.ailauncher.domain.model.DetailedCategory.PHOTO_SHARING
import com.ailauncher.domain.model.DetailedCategory.PODCASTS_RADIO
import com.ailauncher.domain.model.DetailedCategory.PRINTING
import com.ailauncher.domain.model.DetailedCategory.PROFESSIONAL_NETWORKING
import com.ailauncher.domain.model.DetailedCategory.PROJECT_MANAGEMENT
import com.ailauncher.domain.model.DetailedCategory.PUBLIC_TRANSPORT_PARKING
import com.ailauncher.domain.model.DetailedCategory.QR_BARCODE
import com.ailauncher.domain.model.DetailedCategory.RECIPES_RESTAURANTS
import com.ailauncher.domain.model.DetailedCategory.RECORDERS
import com.ailauncher.domain.model.DetailedCategory.REMOTE_DESKTOP
import com.ailauncher.domain.model.DetailedCategory.RIDE_SHARING_TRANSIT
import com.ailauncher.domain.model.DetailedCategory.SCANNER_PDF
import com.ailauncher.domain.model.DetailedCategory.SECURITY_PRIVACY
import com.ailauncher.domain.model.DetailedCategory.SHOPPING_STORES
import com.ailauncher.domain.model.DetailedCategory.SMART_HOME
import com.ailauncher.domain.model.DetailedCategory.SOCIAL_MEDIA
import com.ailauncher.domain.model.DetailedCategory.SPORTS
import com.ailauncher.domain.model.DetailedCategory.STREAMING_DEVICES
import com.ailauncher.domain.model.DetailedCategory.SYSTEM_SETTINGS
import com.ailauncher.domain.model.DetailedCategory.THEMES_WIDGETS
import com.ailauncher.domain.model.DetailedCategory.TRANSLATION_DICTIONARIES
import com.ailauncher.domain.model.DetailedCategory.TRAVEL_MAPS
import com.ailauncher.domain.model.DetailedCategory.UTILITIES_TOOLS
import com.ailauncher.domain.model.DetailedCategory.VIDEO_CONFERENCING
import com.ailauncher.domain.model.DetailedCategory.VIDEO_PHOTO
import com.ailauncher.domain.model.DetailedCategory.VIDEO_SHARING
import com.ailauncher.domain.model.DetailedCategory.VPN_NETWORK
import com.ailauncher.domain.model.DetailedCategory.WEARABLES
import com.ailauncher.domain.model.DetailedCategory.WEATHER
import java.util.Locale

/**
 * DETAILED_CATEGORIES (1.35): instant, offline sorting into [DetailedCategory].
 *
 *  - [known]: a table of well-known apps (exact package or a package and its sub-packages). These are
 *    certain, so the model never re-sorts them.
 *  - [guess]: keyword rules on the name and package, from the most specific to the most general, then
 *    what the app declares about itself. A guess shows at once and the model can replace it.
 *
 * Android's own `android:appCategory` is a short list in which "productivity" covers almost
 * anything; before 1.35 it was taken as final, which is why so many apps were in Productivity. Now
 * only a declared game is taken as certain, and the rest is the last guess.
 */
object DetailedCategorizer {

    /** The category of a well-known app, or null. The longest matching package wins. */
    fun known(packageName: String): DetailedCategory? {
        KNOWN[packageName]?.let { return it }
        var pkg = packageName
        while (true) {
            val dot = pkg.lastIndexOf('.')
            if (dot <= 0) return null
            pkg = pkg.substring(0, dot)
            KNOWN[pkg]?.let { return it }
        }
    }

    /** A guess from the app's name and package, else from what it declares; null when there is nothing to go on. */
    fun guess(packageName: String, label: String, declared: DeclaredCategory? = null): DetailedCategory? {
        val haystack = (label + " " + packageName.replace('.', ' ').replace('_', ' '))
            .lowercase(Locale.ROOT)
        RULES.firstOrNull { (regex, _) -> regex.containsMatchIn(haystack) }?.let { return it.second }
        return declared?.let(::fromDeclared)
    }

    /** Certain: a well-known app, or one that declares itself a game. */
    fun certain(packageName: String, declared: DeclaredCategory?): DetailedCategory? =
        known(packageName) ?: GAMING.takeIf { declared == DeclaredCategory.GAME }

    fun fromDeclared(declared: DeclaredCategory): DetailedCategory = when (declared) {
        DeclaredCategory.GAME -> GAMING
        DeclaredCategory.AUDIO -> MUSIC_AUDIO
        DeclaredCategory.VIDEO -> ENTERTAINMENT_STREAMING
        DeclaredCategory.IMAGE -> VIDEO_PHOTO
        DeclaredCategory.SOCIAL -> SOCIAL_MEDIA
        DeclaredCategory.NEWS -> NEWS_READING
        DeclaredCategory.MAPS -> TRAVEL_MAPS
        DeclaredCategory.PRODUCTIVITY -> OFFICE_PRODUCTIVITY
        DeclaredCategory.ACCESSIBILITY -> ACCESSIBILITY
    }

    /** How many apps the table knows (for tests). */
    val knownCount: Int get() = KNOWN.size

    private fun words(vararg words: String) = Regex("\\b(" + words.joinToString("|") + ")\\b")

    /** Most specific first: "Phone Clone" is a transfer app before it is a phone app. */
    private val RULES: List<Pair<Regex, DetailedCategory>> = listOf(
        words("company portal", "intune", "device policy", "mdm", "workspace one", "airwatch") to DEVICE_MANAGEMENT,
        words("ad ?block\\w*", "adguard", "adaway", "blokada", "family link", "parental\\w*", "kids ?safe", "screen time") to ADBLOCK_PARENTAL,
        words("antivirus", "anti-virus", "virus", "malware", "passwords?", "password manager", "keepass\\w*", "bitwarden", "1password", "lastpass") to ANTIVIRUS_PASSWORDS,
        words("authenticator", "2fa", "otp", "app ?lock", "privacy", "secure folder", "find my \\w+", "security", "lock") to SECURITY_PRIVACY,
        words("cleaner", "clean", "booster", "battery", "junk", "optimi[sz]er", "device care", "phone manager", "i manager") to CLEANERS_BATTERY,
        words("backup", "restore", "file transfer", "data transfer", "shareit", "share ?me", "clone phone", "phone clone", "smart switch", "easy ?share", "send anywhere", "localsend") to BACKUP_TRANSFER,
        words("vpn", "proxy", "wi-?fi", "speed ?test", "network", "hotspot", "firewall", "dns", "airtel", "my ?jio", "vodafone", "vi app", "bsnl") to VPN_NETWORK,
        words("file manager", "files", "file explorer", "explorer", "zip", "unzip", "rar", "archiver?") to FILE_MANAGEMENT,
        words("cloud", "drive", "dropbox", "onedrive", "terabox", "mega") to CLOUD_STORAGE,
        words("browser", "chrome", "firefox", "incognito", "web browser", "internet browser") to BROWSERS,
        words("keyboard", "launcher", "gboard", "swiftkey", "input method") to KEYBOARDS_LAUNCHERS,
        words("themes?", "wallpapers?", "widgets?", "icon packs?", "icons", "live wallpaper", "kwgt", "klwp") to THEMES_WIDGETS,
        words("settings", "sim toolkit", "play store", "galaxy store", "app ?store", "getapps", "app market", "system update", "software update", "wellbeing", "device health", "system") to SYSTEM_SETTINGS,
        words("qr", "barcode", "qr code") to QR_BARCODE,
        words("scan", "scanner", "pdf", "ocr", "document reader") to SCANNER_PDF,
        words("print", "printer", "printing", "iprint") to PRINTING,
        words("recorder", "recording", "voice memo", "dictaphone", "screen record\\w*") to RECORDERS,
        words("clock", "alarms?", "timer", "stopwatch", "deskclock") to CLOCK_ALARM,
        words("calculator", "calc", "converter", "currency converter", "unit converter") to CALCULATORS_CONVERTERS,
        words("flashlight", "torch", "compass", "spirit level", "bubble level", "ruler", "magnifier") to FLASHLIGHT_COMPASS,
        words("remote desktop", "teamviewer", "anydesk", "vnc", "rdp", "remote support", "quick ?support", "rustdesk") to REMOTE_DESKTOP,
        words("fire ?tv", "roku", "chromecast", "android tv", "set top box", "stb") to STREAMING_DEVICES,
        words("cast", "casting", "screen mirroring", "mirror\\w*", "tv remote", "remote control", "remote", "ir remote") to CASTING_REMOTE,
        words("smart home", "smartthings", "alexa", "iot", "smart life", "tuya", "cctv", "security camera", "bulbs?", "hue", "mi home", "home assistant") to SMART_HOME,
        words("smart ?watch", "wearables?", "wear os", "galaxy wearable", "watch manager", "buds", "earbuds", "fitness band", "noisefit", "zepp", "amazfit") to WEARABLES,
        words("parking", "metro", "transit", "commute", "subway", "tram", "local train", "m-indicator") to PUBLIC_TRANSPORT_PARKING,
        words("cabs?", "taxi", "rides?", "ride hailing", "uber", "ola", "rapido", "bus", "buses", "trains?", "railways?", "rail", "irctc", "redbus", "namma yatri") to RIDE_SHARING_TRANSIT,
        words("cars?", "auto", "automotive", "vehicles?", "bikes?", "garage", "android auto", "mileage", "fuel", "ev charging", "fastag") to AUTOMOTIVE,
        words("hotels?", "flights?", "airlines?", "airport", "stays", "holidays?", "vacation\\w*", "resorts?", "makemytrip", "goibibo", "booking com") to HOTELS_FLIGHTS,
        words("tickets?", "events?", "concerts?", "bookmyshow", "movie tickets") to EVENTS_TICKETS,
        words("food delivery", "delivery", "eats", "swiggy", "zomato", "grocery", "groceries", "instamart", "blinkit", "zepto", "pizza", "dominos") to FOOD_DELIVERY,
        words("recipes?", "cooking", "cook", "kitchen", "restaurants?", "dine", "dining", "chef") to RECIPES_RESTAURANTS,
        words("fashion", "beauty", "makeup", "cosmetics", "clothing", "clothes", "salon", "skincare", "nykaa", "myntra", "ajio", "eyewear", "lenskart") to FASHION_BEAUTY,
        words("furniture", "home decor", "decor", "diy", "interiors?", "real estate", "property", "properties", "home services", "urban company", "plumber") to HOME_DIY,
        words("garden\\w*", "plants?", "plant care", "flower identifier") to GARDENING,
        words("pets?", "dogs?", "cats?", "puppy", "vet") to PETS,
        words("baby", "babies", "kids", "kid", "toddler", "nursery", "children", "child") to BABY_KIDS,
        words("parenting", "parents?", "pregnancy", "family", "moms?", "mother", "family locator") to PARENTING_FAMILY,
        words("meditation", "meditate", "mindful\\w*", "sleep", "calm", "relax\\w*", "breathing", "white noise") to MEDITATION_SLEEP,
        words("doctors?", "medicines?", "pharmacy", "hospital", "clinic", "medical", "health records", "pills?", "lab tests?", "abha", "1mg", "practo", "pharmeasy", "netmeds") to MEDICAL,
        words("fitness", "fit", "workouts?", "gym", "run", "running", "steps", "pedometer", "yoga", "diet", "calories?", "health", "period", "weight", "exercise", "cycling") to HEALTH_FITNESS,
        words("languages?", "learn english", "spoken english", "vocabulary", "duolingo", "babbel") to LANGUAGE_LEARNING,
        words("translate", "translator", "translation", "dictionary", "thesaurus", "lexicon") to TRANSLATION_DICTIONARIES,
        words("terminal", "ssh", "git", "github", "gitlab", "adb", "termux", "logcat", "developer tools", "dev tools", "api client", "app manager") to DEVELOPER_TOOLS,
        words("coding", "programming", "python", "javascript", "java", "c\\+\\+", "learn to code", "ide", "sololearn", "mimo") to CODING_LEARNING,
        words("exams?", "test prep", "mock tests?", "flashcards?", "quiz\\w*", "anki", "jee", "neet", "upsc", "ssc", "ielts", "toefl", "gre", "gmat", "olympiad") to EXAM_PREP,
        words("learn", "learning", "courses?", "school", "study", "classroom", "tutor", "tuition", "education", "lessons?", "maths?", "homework", "academy", "university", "college") to EDUCATION_LEARNING,
        words("audiobooks?", "audio books?", "audible", "audio stories", "pocket fm", "kuku fm") to AUDIOBOOKS,
        words("magazines?", "zinio", "readly", "magzter", "pressreader") to MAGAZINES,
        words("books?", "ebooks?", "e-books?", "kindle", "comics?", "manga", "webtoons?", "novels?", "stories", "library") to BOOKS_COMICS,
        words("podcasts?", "radio", "fm") to PODCASTS_RADIO,
        words("daw", "beat maker", "beats", "synth\\w*", "drums?", "guitar", "piano", "tuner", "karaoke", "music maker", "chords", "bandlab", "smule") to MUSIC_PRODUCTION,
        words("music", "songs?", "mp3", "audio player", "music player", "equali[sz]er", "spotify", "saavn", "gaana", "wynk", "ringtones?") to MUSIC_AUDIO,
        words("live stream\\w*", "livestream\\w*", "go live", "twitch", "streamer") to LIVE_STREAMING,
        words("shorts", "short videos?", "reels", "video sharing", "tiktok", "youtube", "moj", "josh", "vlogs?") to VIDEO_SHARING,
        words("movies?", "tv", "shows", "series", "ott", "streaming", "cinema", "anime", "web series", "hotstar", "netflix", "prime video", "zee5", "sonyliv", "jiocinema", "iptv", "live tv") to ENTERTAINMENT_STREAMING,
        words("drawing", "draw", "paint", "painting", "sketch\\w*", "3d", "cad", "sculpt\\w*", "animation", "procreate") to DRAWING_3D,
        words("photo editor", "video editor", "photo edit\\w*", "video edit\\w*", "collage", "filters?", "retouch", "snapseed", "lightroom", "capcut", "inshot", "picsart", "vsco", "meme\\w*") to PHOTO_EDITING,
        words("design", "canva", "logo", "poster", "graphics?", "fonts?", "art", "illustrat\\w*") to ART_DESIGN,
        words("instagram", "pinterest", "flickr", "photo sharing", "lemon8") to PHOTO_SHARING,
        words("camera", "cam", "gallery", "photos?", "pictures?", "albums?", "video player", "player", "selfie", "vlc") to VIDEO_PHOTO,
        words("twitter", "tweets?", "threads", "mastodon", "bluesky", "microblog\\w*", "koo") to MICROBLOGGING,
        words("forums?", "blog\\w*", "reddit", "quora", "medium", "tumblr", "wordpress", "communit(y|ies)", "discussions?") to FORUMS_BLOGGING,
        words("jobs?", "careers?", "hiring", "recruit\\w*", "resume", "linkedin", "naukri", "indeed", "internships?") to PROFESSIONAL_NETWORKING,
        words("cricket", "football", "soccer", "scores?", "sports?", "ipl", "nba", "nfl", "fantasy", "fifa", "tennis", "kabaddi", "f1", "formula 1") to SPORTS,
        words("dating", "matrimony", "matrimonial", "singles", "tinder", "bumble", "hinge", "shaadi") to DATING,
        words("lifestyle", "horoscope", "astrology", "astro", "zodiac", "quotes", "religion", "prayers?", "bible", "quran", "gita", "panchang", "spiritual", "festivals?", "greetings", "wishes") to LIFESTYLE,
        words("weather", "forecast", "rain", "radar", "aqi", "air quality") to WEATHER,
        words("government", "govt", "gov", "aadhaar", "digilocker", "umang", "passport", "epfo", "municipal\\w*", "police", "election", "voter", "e-?challan", "parivahan", "ration", "india post", "pan card", "mygov") to GOVERNMENT_SERVICES,
        words("news", "newspapers?", "times", "headlines", "daily", "herald", "tribune", "inshorts", "dailyhunt", "read later", "wikipedia") to NEWS_READING,
        words("budget\\w*", "expenses?", "tax", "taxes", "itr", "gst", "spending", "split\\w*", "money manager") to BUDGETING_TAX,
        words("crypto\\w*", "bitcoin", "btc", "invest\\w*", "stocks?", "trading", "trade", "mutual funds?", "sip", "demat", "broker\\w*", "shares", "portfolio") to CRYPTO_INVESTMENTS,
        words("accounting", "invoices?", "invoicing", "billing", "ledger", "khata\\w*", "bookkeeping") to ACCOUNTING_INVOICING,
        words("pos", "point of sale", "inventory", "stock management", "merchant", "for business", "shopkeeper", "retail") to INVENTORY_POS,
        words("banks?", "banking", "pay", "payments?", "upi", "wallet", "finance", "money", "credit cards?", "loans?", "insurance", "emi", "netbanking", "recharge") to FINANCE_BANKING,
        words("hr", "hrms", "payroll", "attendance", "employees?", "workplace", "intranet") to HR_COLLABORATION,
        words("projects?", "crm", "kanban", "jira", "trello", "asana", "sales", "leads", "pipeline") to PROJECT_MANAGEMENT,
        words("meet", "meetings?", "conference", "video calls?", "webinars?", "zoom", "teams", "slack", "webex") to VIDEO_CONFERENCING,
        words("notes?", "notebook", "memo", "todo", "to-do", "to do", "tasks?", "reminders?", "checklists?", "journal", "diary", "lists", "planner") to NOTES_TODO,
        words("mail", "email", "e-mail", "inbox", "calendar", "gmail", "outlook") to CALENDAR_EMAIL,
        words("chatgpt", "gpt", "gemini", "copilot", "assistant", "chatbot", "perplexity", "claude", "grok", "deepseek", "ai chat") to AI_ASSISTANTS,
        words("dialer", "phone", "calls?", "caller", "caller id", "contacts", "voip") to CALLS_CONTACTS,
        words("messenger", "messages?", "messaging", "chats?", "sms", "mms", "whatsapp", "telegram", "signal") to CHAT_MESSAGING,
        words("social", "friends", "sharechat", "facebook", "snapchat") to SOCIAL_MEDIA,
        words("shop", "shopping", "store", "mart", "market", "marketplace", "deals", "sale", "buy", "ecommerce", "amazon", "flipkart", "meesho", "coupons?", "cashback") to SHOPPING_STORES,
        words("accessibility", "talkback", "screen reader", "hearing", "braille", "voice access", "live transcribe", "captions?") to ACCESSIBILITY,
        words("business", "enterprise", "admin", "ads manager", "analytics", "seller") to BUSINESS,
        words("office", "word", "excel", "powerpoint", "docs", "sheets", "slides", "spreadsheets?", "documents?", "presentations?", "wps", "productivity") to OFFICE_PRODUCTIVITY,
        words("maps?", "navigation", "gps", "travel", "trips?") to TRAVEL_MAPS,
        words("games?", "gaming", "puzzles?", "chess", "casino", "racing", "arcade", "rummy", "ludo", "poker", "solitaire", "sudoku", "crossword", "shooter", "clash", "craft", "saga", "tycoon", "simulator") to GAMING,
        words("tools?", "utility", "utilities", "toolbox") to UTILITIES_TOOLS,
    )

    private val KNOWN: Map<String, DetailedCategory> = buildMap {
        fun put(category: DetailedCategory, vararg packages: String) = packages.forEach { put(it, category) }

        put(AI_ASSISTANTS, "com.openai.chatgpt", "com.google.android.apps.bard", "com.microsoft.copilot", "com.anthropic.claude",
            "ai.perplexity.app.android", "com.deepseek.chat", "ai.x.grok", "com.google.android.apps.googleassistant", "ai.character.app",
            "com.google.android.apps.labs.language.tailwind")
        put(OFFICE_PRODUCTIVITY, "com.microsoft.office.word", "com.microsoft.office.excel", "com.microsoft.office.powerpoint",
            "com.microsoft.office.officehubrow", "com.microsoft.office.officehub", "com.google.android.apps.docs.editors.docs",
            "com.google.android.apps.docs.editors.sheets", "com.google.android.apps.docs.editors.slides", "cn.wps.moffice_eng")
        put(GAMING, "com.supercell", "com.king", "com.mojang", "com.pubg.imobile", "com.tencent.ig", "com.dts.freefireth", "com.dts.freefiremax",
            "com.activision.callofduty.shooter", "com.miHoYo", "com.HoYoverse", "com.roblox.client", "com.kiloo.subwaysurf", "com.imangi.templerun2",
            "com.ludo.king", "com.nianticlabs", "com.ea.gp", "com.gameloft", "com.innersloth.spacemafia", "com.google.android.play.games",
            "com.rockstargames", "com.chess", "org.lichess.mobileapp", "com.mobile.legends", "com.garena", "com.playrix", "com.zynga", "com.rovio",
            "com.outfit7", "com.miniclip", "com.microsoft.microsoftsolitairecollection")
        put(CHAT_MESSAGING, "com.whatsapp", "org.telegram.messenger", "org.thoughtcrime.securesms", "com.google.android.apps.messaging",
            "com.samsung.android.messaging", "com.android.mms", "com.android.messaging", "com.oneplus.mms", "com.facebook.orca", "com.discord",
            "jp.naver.line.android", "com.viber.voip", "com.tencent.mm", "com.kakao.talk", "im.vector.app", "com.facebook.mlite")
        put(SOCIAL_MEDIA, "com.facebook.katana", "com.facebook.lite", "com.snapchat.android", "in.mohalla.sharechat", "com.bereal.ft")
        put(SECURITY_PRIVACY, "com.google.android.apps.authenticator2", "com.azure.authenticator", "com.google.android.apps.adm", "com.authy.authy",
            "com.samsung.knox.securefolder", "com.google.android.apps.security.securityhub")
        put(FINANCE_BANKING, "com.phonepe.app", "net.one97.paytm", "com.google.android.apps.nbu.paisa.user", "com.paypal.android.p2pmobile",
            "com.sbi.lotusintouch", "com.sbi.SBIFreedomPlus", "com.csam.icici.bank.imobile", "com.snapwork.hdfc", "com.axis.mobile",
            "com.msf.kbank.mobile", "in.org.npci.upiapp", "com.dreamplug.androidapp", "com.mobikwik_new", "com.bankofbaroda.mconnect",
            "com.revolut.revolut", "com.chase.sig.android", "com.wf.wellsfargomobile", "com.infonow.bofa", "com.venmo", "com.squareup.cash",
            "co.uk.getmondo", "com.transferwise.android", "com.google.android.apps.walletnfcrel")
        put(SHOPPING_STORES, "com.amazon.mShop.android.shopping", "in.amazon.mShop.android.shopping", "com.flipkart.android", "com.meesho.supply",
            "com.ebay.mobile", "com.alibaba.aliexpresshd", "com.walmart.android", "com.einnovation.temu", "com.jpl.jiomart", "com.bigbasket.mobileapp",
            "com.snapdeal.main", "com.tatadigital.tcp", "com.etsy.android", "com.target.ui", "com.contextlogic.wish")
        put(FOOD_DELIVERY, "in.swiggy.android", "com.application.zomato", "com.ubercab.eats", "com.grofers.customerapp", "com.zeptoconsumerapp",
            "com.dd.doordash", "com.global.foodpanda.android", "com.deliveroo.orderapp", "com.grubhub.android", "com.instacart.client", "com.Dominos")
        put(ENTERTAINMENT_STREAMING, "com.netflix.mediaclient", "com.amazon.avod.thirdpartyclient", "in.startv.hotstar", "com.disney.disneyplus",
            "com.jio.media.ondemand", "com.graymatrix.did", "com.sonyliv", "com.wbd.stream", "com.google.android.videos", "com.mxtech.videoplayer.ad",
            "com.hulu.plus", "com.plexapp.android", "tv.pluto.android", "com.crunchyroll.crunchyroid", "com.jio.jioplay.tv", "tv.accedo.airtel.wynk",
            "com.ryzmedia.tatasky")
        put(MUSIC_AUDIO, "com.spotify.music", "com.google.android.apps.youtube.music", "com.jio.media.jiobeats", "com.gaana", "com.bsbportal.music",
            "com.apple.android.music", "com.amazon.mp3", "com.soundcloud.android", "com.shazam.android", "deezer.android.app", "com.aspiro.tidal",
            "com.miui.player", "in.krosbits.musicolet", "com.maxmpz.audioplayer")
        put(VIDEO_PHOTO, "com.google.android.apps.photos", "com.google.android.GoogleCamera", "com.sec.android.app.camera", "com.sec.android.gallery3d",
            "com.android.camera", "com.android.camera2", "com.miui.gallery", "com.oneplus.camera", "com.oneplus.gallery", "com.coloros.gallery3d",
            "com.vivo.gallery", "org.videolan.vlc", "com.google.android.apps.photosgo", "com.android.gallery3d", "com.mxtech.videoplayer.pro")
        put(PHOTO_EDITING, "com.niksoftware.snapseed", "com.adobe.lrmobile", "com.adobe.psmobile", "com.lemon.lvoverseas", "com.picsart.studio",
            "com.vsco.cam", "com.nexstreaming.app.kinemasterfree", "com.camerasideas.instashot", "com.bigwinepot.nwdn.international",
            "com.lightricks.facetune.free", "com.adobe.premiererush.videoeditor")
        put(NEWS_READING, "com.google.android.apps.magazines", "flipboard.app", "com.nis.app", "com.eterno", "bbc.mobile.news.ww",
            "com.cnn.mobile.android.phone", "com.nytimes.android", "com.toi.reader.activities", "com.ht.news", "com.et.reader.activities",
            "com.july.ndtv", "com.microsoft.amp.apps.bingnews", "com.ideashower.readitlater.pro", "com.guardian", "com.thomsonreuters.reuters",
            "org.wikipedia")
        put(EDUCATION_LEARNING, "com.google.android.apps.classroom", "com.byjus.thelearningapp", "org.coursera.android", "org.khanacademy.android",
            "com.udemy.android", "org.edx.mobile", "com.microblink.photomath", "co.brainly", "com.google.socratic")
        put(HEALTH_FITNESS, "com.google.android.apps.fitness", "com.strava", "com.sec.android.app.shealth", "com.fitbit.FitbitMobile",
            "com.healthifyme.basic", "com.myfitnesspal.android", "com.nike.plusgps", "com.runtastic.android", "fit.cure.android",
            "org.iggymedia.periodtracker", "homeworkout.homeworkouts.noequipment", "com.google.android.apps.healthdata")
        put(TRAVEL_MAPS, "com.google.android.apps.maps", "com.waze", "com.google.earth", "net.osmand", "com.mmi.maps", "com.here.app.maps",
            "com.tripadvisor.tripadvisor", "com.mapswithme.maps.pro")
        put(SYSTEM_SETTINGS, "com.android.settings", "com.android.vending", "com.sec.android.app.samsungapps", "com.xiaomi.mipicks", "com.vivo.appstore",
            "com.heytap.market", "com.oppo.market", "com.samsung.android.app.tips", "com.google.android.apps.wellbeing", "com.android.stk",
            "com.google.android.apps.pixel.support", "com.samsung.android.voc")
        put(FILE_MANAGEMENT, "com.google.android.apps.nbu.files", "com.sec.android.app.myfiles", "com.mi.android.globalFileexplorer",
            "com.android.fileexplorer", "com.android.documentsui", "com.google.android.documentsui", "com.rarlab.rar", "com.ghisler.android.TotalCommander",
            "com.lonelycatgames.Xplore", "com.estrongs.android.pop", "com.coloros.filemanager", "com.android.filemanager")
        put(CLOUD_STORAGE, "com.google.android.apps.docs", "com.microsoft.skydrive", "com.dropbox.android", "com.box.android", "mega.privacy.android.app",
            "com.pcloud.pcloud", "com.dubox.drive", "com.google.android.apps.subscriptions.red")
        put(BROWSERS, "com.android.chrome", "org.mozilla.firefox", "org.mozilla.focus", "com.microsoft.emmx", "com.brave.browser", "com.opera.browser",
            "com.opera.mini.native", "com.duckduckgo.mobile.android", "com.sec.android.app.sbrowser", "com.vivaldi.browser", "com.UCMobile.intl",
            "com.kiwibrowser.browser", "com.google.android.googlequicksearchbox", "com.heytap.browser", "com.mi.globalbrowser", "com.vivo.browser",
            "org.torproject.torbrowser")
        put(VPN_NETWORK, "com.cloudflare.onedotonedotonedotone", "com.nordvpn.android", "com.expressvpn.vpn", "net.openvpn.openvpn", "com.wireguard.android",
            "ch.protonvpn.android", "org.zwanoo.android.speedtest", "com.surfshark.vpnclient.android", "free.vpn.unblock.proxy.turbovpn",
            "com.jio.myjio", "com.myairtelapp", "com.mventus.selfcare.activity")
        put(DATING, "com.tinder", "com.bumble.app", "co.hinge.app", "com.okcupid.okcupid", "com.badoo.mobile", "com.grindrapp.android",
            "com.ftw_and_co.happn", "com.trulymadly.android.app", "com.shaadi.android", "com.bharatmatrimony")
        put(PARENTING_FAMILY, "com.life360.android.safetymapd", "com.babycenter.pregnancytracker", "com.whattoexpect")
        put(SPORTS, "com.cricbuzz.android", "com.july.cricinfo", "com.espn.score_center", "de.motain.iliga", "com.mobilefootie.wc2010",
            "com.app.dream11Pro", "com.sofascore.results", "com.nbaimd.gametime.nba2011", "com.fifa.fifaapp.android")
        put(WEATHER, "com.accuweather.android", "com.weather.Weather", "com.sec.android.daemonapp", "com.miui.weather2", "com.windyty.android",
            "com.handmark.expressweather", "com.oneplus.weather", "com.vivo.weather", "com.coloros.weather2", "com.google.android.apps.weather")
        put(BUSINESS, "com.whatsapp.w4b", "com.facebook.pages.app", "com.google.android.apps.vega")
        put(DEVELOPER_TOOLS, "com.termux", "com.github.android", "io.github.muntashirakon.AppManager", "com.android.development", "com.sonelli.juicessh",
            "com.server.auditor.ssh.client", "com.foxdebug.acode")
        put(ACCESSIBILITY, "com.google.android.marvin.talkback", "com.google.android.apps.accessibility.voiceaccess",
            "com.google.audio.hearing.visualization.accessibility.scribe", "com.google.android.apps.accessibility.auditor",
            "com.google.android.accessibility.soundamplifier", "com.google.android.apps.accessibility.reveal", "com.bemyeyes.bemyeyes")
        put(WEARABLES, "com.samsung.android.app.watchmanager", "com.google.android.apps.wear.companion", "com.google.android.wearable.app",
            "com.xiaomi.wearable", "com.xiaomi.hm.health", "com.huami.watch.hmwatchmanager", "com.noisefit", "com.garmin.android.apps.connectmobile",
            "com.huawei.health", "com.samsung.accessory")
        put(SMART_HOME, "com.google.android.apps.chromecast.app", "com.amazon.dee.app", "com.xiaomi.smarthome", "com.tuya.smartlife",
            "com.philips.lighting.hue2", "com.samsung.android.oneconnect", "com.tplink.kasa_android", "com.hualai", "com.ringapp", "com.lgeha.nuts")
        put(AUTOMOTIVE, "com.google.android.projection.gearhead", "com.teslamotors.tesla", "com.carwale", "com.girnarsoft.cardekho")
        put(BOOKS_COMICS, "com.amazon.kindle", "com.google.android.apps.books", "wp.wattpad", "com.naver.linewebtoon", "com.pratilipi.mobile.android",
            "com.scribd.app.reader0", "org.readera", "com.kobobooks.android")
        put(PODCASTS_RADIO, "com.google.android.apps.podcasts", "au.com.shiftyjelly.pocketcasts", "fm.castbox.audiobook.radio.podcast",
            "com.bambuna.podcastaddict", "tunein.player", "com.jonathanpuckey.radiogarden", "com.prasarbharati.android")
        put(NOTES_TODO, "com.google.android.keep", "com.todoist", "com.microsoft.todos", "com.evernote", "notion.id", "com.microsoft.office.onenote",
            "com.ticktick.task", "com.samsung.android.app.notes", "com.miui.notes", "com.google.android.apps.tasks", "com.anydo", "md.obsidian",
            "com.automattic.simplenote", "com.oneplus.note", "com.coloros.note", "com.android.notes")
        put(CALENDAR_EMAIL, "com.google.android.gm", "com.google.android.calendar", "com.microsoft.office.outlook", "com.samsung.android.calendar",
            "com.samsung.android.email.provider", "com.yahoo.mobile.client.android.mail", "ch.protonmail.android", "com.android.email",
            "com.android.calendar", "com.readdle.spark", "com.zoho.mail", "com.fsck.k9", "com.xiaomi.calendar")
        put(CALLS_CONTACTS, "com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer", "com.google.android.contacts",
            "com.samsung.android.app.contacts", "com.android.contacts", "com.truecaller")
        put(TRANSLATION_DICTIONARIES, "com.google.android.apps.translate", "com.microsoft.translator", "com.deepl.mobiletranslator",
            "livio.pack.lang.en_US", "com.merriamwebster", "com.dictionary", "com.hinkhoj.dictionary")
        put(SCANNER_PDF, "com.adobe.scan.android", "com.adobe.reader", "com.intsig.camscanner", "com.microsoft.office.lens", "com.cv.docscanner",
            "com.xodo.pdf.reader")
        put(KEYBOARDS_LAUNCHERS, "com.google.android.inputmethod.latin", "com.touchtype.swiftkey", "com.samsung.android.honeyboard",
            "com.teslacoilsw.launcher", "com.microsoft.launcher", "app.lawnchair", "com.google.android.apps.nexuslauncher", "com.sec.android.app.launcher",
            "com.touchtalent.bobbleapp", "bitpit.launcher")
        put(THEMES_WIDGETS, "com.samsung.android.themestore", "com.android.thememanager", "com.bbk.theme", "com.heytap.themestore", "org.kustom.widget",
            "org.kustom.wallpaper", "net.zedge.android", "com.google.android.apps.wallpaper", "com.backdrops.wallpapers")
        put(CLEANERS_BATTERY, "com.samsung.android.lool", "com.miui.cleaner", "com.miui.securitycenter", "com.iqoo.secure", "com.coloros.phonemanager",
            "com.cleanmaster.mguard", "com.piriform.ccleaner", "com.avast.android.cleaner", "com.digibites.accubattery")
        put(ANTIVIRUS_PASSWORDS, "com.avast.android.mobilesecurity", "com.x8bit.bitwarden", "com.agilebits.onepassword", "com.lastpass.lpandroid",
            "com.kms.free", "com.dashlane", "com.bitdefender.security", "keepass2android.keepass2android", "com.symantec.mobilesecurity",
            "proton.android.pass")
        put(CRYPTO_INVESTMENTS, "com.zerodha.kite3", "com.nextbillion.groww", "com.msf.angelmobile", "com.binance.dev", "com.coinbase.android",
            "com.wrx.wazirx", "com.coindcx.btc", "com.robinhood.android", "com.etoro.openbook", "com.zerodha.coin", "com.paytmmoney", "in.indwealth",
            "com.avuscapital.trading212")
        put(BUDGETING_TAX, "com.daamitt.walnut.app", "com.monefy.app.lite", "com.ynab.evergreen.app", "com.Splitwise.SplitwiseMobile",
            "com.realbyteapps.moneymanagerfree")
        put(GOVERNMENT_SERVICES, "com.digilocker.android", "in.gov.umang.negd.g2c", "in.gov.uidai.mAadhaarPlus", "nic.goi.aarogyasetu",
            "com.nic.mparivahan")
        put(RIDE_SHARING_TRANSIT, "com.ubercab", "com.olacabs.customer", "com.rapido.passenger", "me.lyft.android", "ee.mtakso.client",
            "com.grabtaxi.passenger", "cris.org.in.prs.ima", "in.redbus.android", "com.whereismytrain.android", "com.comuto", "in.juspay.nammayatri")
        put(HOTELS_FLIGHTS, "com.makemytrip", "com.goibibo", "com.booking", "com.airbnb.android", "com.agoda.mobile.consumer", "com.expedia.bookings",
            "com.cleartrip.android", "net.skyscanner.android.main", "com.oyo.consumer", "com.ixigo", "in.goindigo.android", "com.trivago",
            "com.yatra.base", "com.easemytrip.android")
        put(EVENTS_TICKETS, "com.bt.bms", "com.ticketmaster.mobile.android.na", "com.eventbrite.attendee", "com.meetup")
        put(RECIPES_RESTAURANTS, "com.allrecipes.spinner.free", "com.cookpad.android.activities", "com.buzzfeed.tasty", "com.opentable", "com.yelp.android")
        put(FASHION_BEAUTY, "com.myntra.android", "com.ril.ajio", "com.zzkko", "com.fsn.nykaa", "com.hm.goe", "com.inditex.zara", "com.sephora",
            "com.manash.purpllebeauty", "com.tul.tatacliq", "com.lenskart.app")
        put(HOME_DIY, "com.urbanclap.urbanclap", "com.ingka.ikea.app", "com.pepperfry", "com.houzz.app", "com.nobroker.app", "com.homedepot",
            "com.lowes.android", "com.timesgroup.magicbricks", "com.locon.housing")
        put(GARDENING, "org.plantnet", "cn.danatech.xingseus")
        put(PETS, "com.rover.android", "app.dogo.com.dogo_android", "com.chewy.android")
        put(BABY_KIDS, "com.google.android.apps.youtube.kids", "org.khanacademy.khankids", "com.sinyee.babybus", "com.huckleberry_labs.app")
        put(MEDITATION_SLEEP, "com.calm.android", "com.getsomeheadspace.android", "com.spotlightsix.zentimerlite2", "com.urbandroid.sleep",
            "com.northcube.sleepcycle", "bot.touchkin", "meditofoundation.medito")
        put(MEDICAL, "com.practo.fabric", "com.phonegap.rxpal", "com.aranoah.healthkart.plus", "com.apollo.patientapp", "com.NetmedsMarketplace.Netmeds",
            "com.medisafe.android.client", "com.ada.app", "com.webmd.android", "in.ndhm.phr")
        put(LANGUAGE_LEARNING, "com.duolingo", "com.babbel.mobile.android.en", "com.memrise.android.memrisecompanion", "com.busuu.android.enc",
            "com.hellotalk", "com.languagedrops.drops.international", "com.cambly.cambly", "com.atistudios.mondly.languages")
        put(CODING_LEARNING, "com.sololearn", "com.getmimo", "ru.iiec.pydroid3", "com.ryzac.codecademygo", "org.brilliant.android", "com.enki.insights")
        put(REMOTE_DESKTOP, "com.teamviewer.teamviewer.market.mobile", "com.anydesk.anydeskandroid", "com.google.chromeremotedesktop",
            "com.microsoft.rdc.androidx", "com.realvnc.viewer.android", "com.teamviewer.quicksupport.market", "com.parsecgaming.parsec",
            "com.carriez.flutter_hbb")
        put(VIDEO_CONFERENCING, "us.zoom.videomeetings", "com.microsoft.teams", "com.google.android.apps.meetings", "com.google.android.apps.tachyon",
            "com.Slack", "com.skype.raider", "com.cisco.webex.meetings", "com.google.android.apps.dynamite", "com.glip.mobile", "org.jitsi.meet")
        put(PROJECT_MANAGEMENT, "com.trello", "com.asana.app", "com.atlassian.android.jira.core", "com.monday.monday", "com.hubspot.android",
            "com.salesforce.chatter", "com.zoho.crm", "com.basecamp.bc3", "com.atlassian.android.confluence.core", "com.formagrid.airtable",
            "com.microsoft.planner")
        put(ACCOUNTING_INVOICING, "in.android.vyapar", "com.vaibhavkalpe.android.khatabook", "in.okcredit.merchant", "com.zoho.books", "com.zoho.invoice",
            "com.intuit.quickbooks", "com.xero.touch", "com.freshbooks.andromeda")
        put(INVENTORY_POS, "com.shopify.mobile", "com.shopify.pos", "com.squareup", "com.bharatpe.app", "com.paytm.business", "com.phonepe.app.business",
            "com.loyverse.sale", "com.zoho.inventory")
        put(HR_COLLABORATION, "com.workday.workdroidapp", "com.greytip.ghress", "com.zoho.people", "com.larksuite.suite", "com.yammer.v1",
            "com.facebook.work", "com.adpmobile.android")
        put(BACKUP_TRANSFER, "com.sec.android.easyMover", "com.vivo.easyshare", "com.coloros.backuprestore", "com.miui.backup", "com.lenovo.anyshare.gps",
            "com.dewmobile.kuaiya.play", "com.xiaomi.midrop", "com.oneplus.backuprestore", "com.huawei.KoBackup", "org.localsend.localsend_app")
        put(ADBLOCK_PARENTAL, "com.google.android.apps.kids.familylink", "com.google.android.apps.kids.familylinkhelper", "org.adaway", "com.adguard.android",
            "com.qustodio.qustodioapp", "com.kaspersky.safekids")
        put(DEVICE_MANAGEMENT, "com.microsoft.windowsintune.companyportal", "com.google.android.apps.work.clouddpc", "com.airwatch.androidagent",
            "com.mobileiron", "com.manageengine.mdm.android")
        put(QR_BARCODE, "com.google.ar.lens", "com.gamma.scan", "com.teacapps.barcodescanner", "la.droid.qr", "com.google.zxing.client.android")
        put(CALCULATORS_CONVERTERS, "com.google.android.calculator", "com.sec.android.app.popupcalculator", "com.miui.calculator", "com.android.calculator2",
            "com.coloros.calculator", "com.android.bbkcalculator", "com.androidapps.unitconverter", "com.microsoft.math")
        put(CLOCK_ALARM, "com.google.android.deskclock", "com.sec.android.app.clockpackage", "com.android.deskclock", "com.android.BBKClock",
            "com.coloros.alarmclock", "com.oneplus.deskclock", "droom.sleepIfUCan")
        put(FLASHLIGHT_COMPASS, "com.miui.compass", "com.surpax.ledflashlight.panel")
        put(RECORDERS, "com.google.android.apps.recorder", "com.sec.android.app.voicenote", "com.android.soundrecorder", "com.miui.screenrecorder",
            "com.hecorat.screenrecorder.free", "com.coloros.soundrecorder", "com.android.bbksoundrecorder")
        put(CASTING_REMOTE, "com.xiaomi.mitv.phone.remotecontroller", "tv.peel.app", "com.koushikdutta.cast", "com.instantbits.cast.webvideo")
        put(PUBLIC_TRANSPORT_PARKING, "com.citymapper.app.release", "com.tranzmate", "app.zophop", "net.sharewire.parkmobilev2", "com.thetransitapp.droid",
            "com.mobond.mindicator", "com.paybyphone", "net.easypark.android")
        put(STREAMING_DEVICES, "com.amazon.storm.lightning.client.aosp", "com.roku.remote")
        put(MUSIC_PRODUCTION, "com.bandlab.bandlab", "com.imageline.FLM", "com.smule.singandroid", "com.yousician.yousician", "com.ultimateguitar.tabs",
            "com.ovelin.guitartuna")
        put(ART_DESIGN, "com.canva.editor", "com.adobe.spark.post", "com.figma.mirror", "com.behance.behance")
        put(DRAWING_3D, "com.adsk.sketchbook", "com.medibang.android.paint.tablet", "jp.ne.ibis.ibispaintx.app", "com.brakefield.painter",
            "com.stephaneginier.nomad", "com.autodesk.autocadws", "org.krita")
        put(LIVE_STREAMING, "tv.twitch.android.app", "com.streamlabs", "sg.bigo.live", "com.prism.live")
        put(FORUMS_BLOGGING, "com.reddit.frontpage", "com.quora.android", "com.medium.reader", "com.tumblr", "org.wordpress.android",
            "com.google.android.apps.blogger", "com.stackexchange.marvin", "com.substack.app", "com.nextdoor")
        put(PROFESSIONAL_NETWORKING, "com.linkedin.android", "naukriApp.appModules.login", "com.indeed.android.jobsearch", "com.glassdoor.app",
            "com.apnatime", "com.xing.android")
        put(MICROBLOGGING, "com.twitter.android", "com.instagram.barcelona", "org.joinmastodon.android", "xyz.blueskyweb.app")
        put(PHOTO_SHARING, "com.instagram.android", "com.pinterest", "com.yahoo.mobile.client.android.flickr", "com.bd.nproject")
        put(VIDEO_SHARING, "com.google.android.youtube", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "in.mohalla.video",
            "com.eterno.shortvideos", "com.vimeo.android.videoapp", "com.dailymotion.dailymotion", "com.roposo.android", "video.like", "io.chingari.app")
        put(AUDIOBOOKS, "com.audible.application", "com.radio.pocketfm", "com.vlv.aravali", "com.storytel", "com.blinkslabs.blinkist.android")
        put(MAGAZINES, "com.zinio.mobile.android.reader", "com.readly.client", "com.dci.magzter", "com.newspaperdirect.pressreader.android")
        put(EXAM_PREP, "com.ichi2.anki", "com.quizlet.quizletandroid", "com.testbook.tbapp", "com.unacademyapp", "xyz.penpencil.physicswala",
            "com.adda247.app", "co.gradeup.android", "com.embibe.embibemobile")
        put(PRINTING, "com.hp.printercontrol", "epson.print", "jp.co.canon.bsd.ad.pixmaprint", "com.brother.mfc.brprint", "com.dynamixsoftware.printershare")
        put(LIFESTYLE, "com.astrotalk")
    }
}
