package com.example.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.addon.HomeFeedCatalogs
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.WatchCategory

data class VistaStrings(
  val code: String,
  // Welcome & Onboarding
  val tagline: String,
  val getStarted: String,
  val haveAccount: String,
  val restoringVault: String,
  val notNow: String,
  val continueCta: String,
  val finishCta: String,
  val chooseLanguageTitle: String,
  val chooseLanguageSubtitle: String,
  val createProfileTitle: String,
  val createProfileSubtitle: String,
  val nameLabel: String,
  val namePlaceholder: String,
  val guestProfile: String,
  val vistaProfileSubtitle: String,
  val avatarInitial: String,
  val avatarPresets: String,
  val avatarPhoto: String,
  val makeItYoursTitle: String,
  val makeItYoursSubtitle: String,
  val frameLabel: String,
  val colorLabel: String,
  val nameEffectLabel: String,
  val coverLabel: String,
  val whatToWatchTitle: String,
  val whatToWatchSubtitle: String,
  val formatsLabel: String,
  val genresLabel: String,
  val settingThingsUpTitle: String,
  val settingThingsUpHoldStill: String,
  val statusSavingProfile: String,
  val statusCuratingHome: String,
  val statusAlmostReady: String,
  // Bottom Nav Tabs
  val tabHome: String,
  val tabLiveTv: String,
  val tabWatch: String,
  val tabLibrary: String,
  val tabDownloads: String,
  val tabGuide: String,
  val tabSearch: String,
  val tabSettings: String,
  val tabMore: String,
  // Home & Watch
  val playNow: String,
  val details: String,
  val myList: String,
  val continueWatching: String,
  val liveNow: String,
  val allTv: String,
  val catMovies: String,
  val catSeries: String,
  val catAnime: String,
  val catKids: String,
  val popularPrefix: String,
  // Settings & Profile
  val settingsTitle: String,
  val profileTitle: String,
  val editProfile: String,
  val saveProfile: String,
  val cancel: String,
  val languageSetting: String,
  val personaliseSection: String,
  val appearanceTitle: String,
  val homeHeroModeTitle: String,
  val heroCatalogTitle: String,
  val heroCatalogMixed: String,
  val uiScaleTitle: String,
  val dockBackgroundTitle: String,
  val playbackGesturesSection: String,
  val playerControlsTitle: String,
  val gesturesTitle: String,
  val playerSurfaceTitle: String,
  val homeFeedTitle: String,
  val tastesSummaryLabel: String,
  val vaultExportTitle: String,
  val vaultExportSubtitle: String,
  val vaultRestoreTitle: String,
  val vaultRestoreSubtitle: String,
  val replayOnboardingTitle: String,
  val replayOnboardingSubtitle: String,
) {
  fun tabLabel(tab: AppTab): String =
    when (tab) {
      AppTab.HOME -> tabHome
      AppTab.LIVE_TV -> tabLiveTv
      AppTab.WATCH -> tabWatch
      AppTab.LIBRARY -> tabLibrary
      AppTab.DOWNLOADS -> tabDownloads
      AppTab.GUIDE -> tabGuide
      AppTab.SEARCH -> tabSearch
      AppTab.SETTINGS -> tabSettings
      AppTab.MORE -> tabMore
    }

  fun watchCategoryLabel(cat: WatchCategory): String =
    when (cat) {
      WatchCategory.MOVIES -> catMovies
      WatchCategory.SERIES -> catSeries
      WatchCategory.ANIME -> catAnime
      WatchCategory.KIDS -> catKids
    }
}

private val EnglishStrings =
  VistaStrings(
    code = "en",
    tagline = "Live TV, movies, series & anime in one place.",
    getStarted = "Get started",
    haveAccount = "I have an account",
    restoringVault = "Restoring vault...",
    notNow = "Not now",
    continueCta = "Continue",
    finishCta = "Finish",
    chooseLanguageTitle = "Choose your language",
    chooseLanguageSubtitle = "Personalize titles, menus, and greetings",
    createProfileTitle = "Create your profile",
    createProfileSubtitle = "Add your name and choose an avatar style",
    nameLabel = "Name",
    namePlaceholder = "What should we call you?",
    guestProfile = "Guest profile",
    vistaProfileSubtitle = "Vista TV profile",
    avatarInitial = "Initial",
    avatarPresets = "Presets",
    avatarPhoto = "Photo",
    makeItYoursTitle = "Make it yours",
    makeItYoursSubtitle = "Style your frame, accent color, name effect, and cover",
    frameLabel = "Frame",
    colorLabel = "Color",
    nameEffectLabel = "Name effect",
    coverLabel = "Cover",
    whatToWatchTitle = "What do you like to watch?",
    whatToWatchSubtitle = "Choose at least one to personalize your Home catalogs",
    formatsLabel = "Formats",
    genresLabel = "Genres",
    settingThingsUpTitle = "Setting things up",
    settingThingsUpHoldStill = "Hold still, it won't take long.",
    statusSavingProfile = "Saving your profile...",
    statusCuratingHome = "Curating your Home catalogs...",
    statusAlmostReady = "Almost ready",
    tabHome = "Home",
    tabLiveTv = "Live TV",
    tabWatch = "Watch",
    tabLibrary = "Library",
    tabDownloads = "Downloads",
    tabGuide = "Guide",
    tabSearch = "Search",
    tabSettings = "Settings",
    tabMore = "More",
    playNow = "Play Now",
    details = "Details",
    myList = "My List",
    continueWatching = "Continue Watching",
    liveNow = "Live Now",
    allTv = "All TV",
    catMovies = "Movies",
    catSeries = "Series",
    catAnime = "Anime",
    catKids = "Kids",
    popularPrefix = "Popular",
    settingsTitle = "Settings",
    profileTitle = "Profile",
    editProfile = "Edit Profile",
    saveProfile = "Save Profile",
    cancel = "Cancel",
    languageSetting = "Language",
    personaliseSection = "Personalise",
    appearanceTitle = "Appearance",
    homeHeroModeTitle = "Home Hero Mode",
    heroCatalogTitle = "Hero Catalog",
    heroCatalogMixed = "Mixed Trending (5 Random)",
    uiScaleTitle = "UI Scale",
    dockBackgroundTitle = "Dock Background",
    playbackGesturesSection = "Playback & Gestures",
    playerControlsTitle = "Player & Controls",
    gesturesTitle = "Gestures",
    playerSurfaceTitle = "Player Surface",
    homeFeedTitle = "Home feed",
    tastesSummaryLabel = "Your tastes",
    vaultExportTitle = "Export .vault backup",
    vaultExportSubtitle = "Save profile, addons, and library locally",
    vaultRestoreTitle = "Restore from .vault",
    vaultRestoreSubtitle = "Load an existing local .vault backup",
    replayOnboardingTitle = "Replay onboarding wizard",
    replayOnboardingSubtitle = "Walk through setup steps again",
  )

private val HindiStrings =
  VistaStrings(
    code = "hi",
    tagline = "लाइव टीवी, फ़िल्में, सीरीज़ और एनीमे एक ही जगह।",
    getStarted = "शुरू करें",
    haveAccount = "मेरा अकाउंट है",
    restoringVault = "वॉल्ट रीस्टोर हो रहा है...",
    notNow = "अभी नहीं",
    continueCta = "आगे बढ़ें",
    finishCta = "पूरा करें",
    chooseLanguageTitle = "अपनी भाषा चुनें",
    chooseLanguageSubtitle = "शीर्षक, मेन्यू और स्वागत संदेश अपनी भाषा में सेट करें",
    createProfileTitle = "अपनी प्रोफ़ाइल बनाएं",
    createProfileSubtitle = "अपना नाम लिखें और अवतार चुनें",
    nameLabel = "नाम",
    namePlaceholder = "हम आपको क्या बुलाएं?",
    guestProfile = "गेस्ट प्रोफ़ाइल",
    vistaProfileSubtitle = "Vista TV प्रोफ़ाइल",
    avatarInitial = "अक्षर",
    avatarPresets = "प्रीसेट",
    avatarPhoto = "फ़ोटो",
    makeItYoursTitle = "इसे अपना बनाएं",
    makeItYoursSubtitle = "फ़्रेम, रंग, नाम इफ़ेक्ट और कवर स्टाइल चुनें",
    frameLabel = "फ़्रेम",
    colorLabel = "रंग",
    nameEffectLabel = "नाम इफ़ेक्ट",
    coverLabel = "कवर",
    whatToWatchTitle = "आपको क्या देखना पसंद है?",
    whatToWatchSubtitle = "होम कैटलॉग सजाने के लिए कम से कम एक चुनें",
    formatsLabel = "श्रेणियाँ",
    genresLabel = "शैलियाँ",
    settingThingsUpTitle = "सब कुछ तैयार हो रहा है",
    settingThingsUpHoldStill = "थोड़ा रुकें, बस होने ही वाला है।",
    statusSavingProfile = "आपकी प्रोफ़ाइल सेव हो रही है...",
    statusCuratingHome = "आपके लिए होम कैटलॉग सज रहे हैं...",
    statusAlmostReady = "लगभग तैयार है",
    tabHome = "होम",
    tabLiveTv = "लाइव टीवी",
    tabWatch = "देखें",
    tabLibrary = "लाइब्रेरी",
    tabDownloads = "डाउनलोड",
    tabGuide = "गाइड",
    tabSearch = "खोजें",
    tabSettings = "सेटिंग्स",
    tabMore = "अधिक",
    playNow = "अभी चलाएं",
    details = "विवरण",
    myList = "मेरी सूची",
    continueWatching = "देखना जारी रखें",
    liveNow = "अभी लाइव",
    allTv = "सभी टीवी",
    catMovies = "फ़िल्में",
    catSeries = "सीरीज़",
    catAnime = "एनीमे",
    catKids = "किड्स",
    popularPrefix = "लोकप्रिय",
    settingsTitle = "सेटिंग्स",
    profileTitle = "प्रोफ़ाइल",
    editProfile = "प्रोफ़ाइल बदलें",
    saveProfile = "प्रोफ़ाइल सेव करें",
    cancel = "रद्द करें",
    languageSetting = "भाषा",
    personaliseSection = "पसंद के अनुसार",
    appearanceTitle = "दिखावट",
    homeHeroModeTitle = "होम हीरो स्टाइल",
    heroCatalogTitle = "हीरो कैटलॉग",
    heroCatalogMixed = "मिक्स्ड ट्रेंडिंग (5 रैंडम)",
    uiScaleTitle = "UI स्केल",
    dockBackgroundTitle = "डॉक बैकग्राउंड",
    playbackGesturesSection = "प्लेबैक और जेस्चर",
    playerControlsTitle = "प्लेयर और कंट्रोल",
    gesturesTitle = "जेस्चर",
    playerSurfaceTitle = "प्लेयर सरफ़ेस",
    homeFeedTitle = "होम फ़ीड",
    tastesSummaryLabel = "आपकी पसंद",
    vaultExportTitle = ".vault बैकअप एक्सपोर्ट करें",
    vaultExportSubtitle = "प्रोफ़ाइल, ऐडऑन और लाइब्रेरी सेव करें",
    vaultRestoreTitle = ".vault से रीस्टोर करें",
    vaultRestoreSubtitle = "मौजूदा .vault बैकअप लोड करें",
    replayOnboardingTitle = "ऑनबोर्डिंग फिर से चलाएं",
    replayOnboardingSubtitle = "सेटअप स्टेप्स दोबारा देखें",
  )

private val SpanishStrings =
  VistaStrings(
    code = "es",
    tagline = "TV en vivo, películas, series y anime en un solo lugar.",
    getStarted = "Comenzar",
    haveAccount = "Ya tengo una cuenta",
    restoringVault = "Restaurando bóveda...",
    notNow = "Ahora no",
    continueCta = "Continuar",
    finishCta = "Finalizar",
    chooseLanguageTitle = "Elige tu idioma",
    chooseLanguageSubtitle = "Personaliza títulos, menús y saludos",
    createProfileTitle = "Crea tu perfil",
    createProfileSubtitle = "Añade tu nombre y elige un avatar",
    nameLabel = "Nombre",
    namePlaceholder = "¿Cómo deberíamos llamarte?",
    guestProfile = "Perfil de invitado",
    vistaProfileSubtitle = "Perfil de Vista TV",
    avatarInitial = "Inicial",
    avatarPresets = "Estilos",
    avatarPhoto = "Foto",
    makeItYoursTitle = "Hazlo tuyo",
    makeItYoursSubtitle = "Elige marco, color, efecto de nombre y portada",
    frameLabel = "Marco",
    colorLabel = "Color",
    nameEffectLabel = "Efecto de nombre",
    coverLabel = "Portada",
    whatToWatchTitle = "¿Qué te gusta ver?",
    whatToWatchSubtitle = "Elige al menos uno para personalizar tu inicio",
    formatsLabel = "Formatos",
    genresLabel = "Géneros",
    settingThingsUpTitle = "Preparando todo",
    settingThingsUpHoldStill = "Espera un momento, no tardará mucho.",
    statusSavingProfile = "Guardando tu perfil...",
    statusCuratingHome = "Organizando tus catálogos...",
    statusAlmostReady = "Casi listo",
    tabHome = "Inicio",
    tabLiveTv = "TV en vivo",
    tabWatch = "Explorar",
    tabLibrary = "Biblioteca",
    tabDownloads = "Descargas",
    tabGuide = "Guía",
    tabSearch = "Buscar",
    tabSettings = "Ajustes",
    tabMore = "Más",
    playNow = "Reproducir",
    details = "Detalles",
    myList = "Mi lista",
    continueWatching = "Seguir viendo",
    liveNow = "En vivo ahora",
    allTv = "Toda la TV",
    catMovies = "Películas",
    catSeries = "Series",
    catAnime = "Anime",
    catKids = "Infantil",
    popularPrefix = "Popular",
    settingsTitle = "Ajustes",
    profileTitle = "Perfil",
    editProfile = "Editar perfil",
    saveProfile = "Guardar perfil",
    cancel = "Cancelar",
    languageSetting = "Idioma",
    personaliseSection = "Personalizar",
    appearanceTitle = "Apariencia",
    homeHeroModeTitle = "Estilo del Hero",
    heroCatalogTitle = "Catálogo del Hero",
    heroCatalogMixed = "Tendencias mixtas (5 al azar)",
    uiScaleTitle = "Escala de interfaz",
    dockBackgroundTitle = "Fondo de barra",
    playbackGesturesSection = "Reproducción y gestos",
    playerControlsTitle = "Reproductor y controles",
    gesturesTitle = "Gestos",
    playerSurfaceTitle = "Superficie del reproductor",
    homeFeedTitle = "Catálogos de inicio",
    tastesSummaryLabel = "Tus gustos",
    vaultExportTitle = "Exportar copia .vault",
    vaultExportSubtitle = "Guarda perfil, addons y biblioteca localmente",
    vaultRestoreTitle = "Restaurar desde .vault",
    vaultRestoreSubtitle = "Carga una copia de seguridad .vault",
    replayOnboardingTitle = "Repetir bienvenida",
    replayOnboardingSubtitle = "Volver a los pasos de configuración",
  )

private val JapaneseStrings =
  VistaStrings(
    code = "ja",
    tagline = "ライブTV、映画、ドラマ、アニメをひとつの場所に。",
    getStarted = "はじめる",
    haveAccount = "アカウントをお持ちの方",
    restoringVault = "Vaultを復元中...",
    notNow = "あとで",
    continueCta = "続ける",
    finishCta = "完了",
    chooseLanguageTitle = "言語を選択",
    chooseLanguageSubtitle = "タイトル、メニュー、挨拶をカスタマイズ",
    createProfileTitle = "プロフィールを作成",
    createProfileSubtitle = "名前とアバタースタイルを選びましょう",
    nameLabel = "名前",
    namePlaceholder = "お名前を入力してください",
    guestProfile = "ゲスト",
    vistaProfileSubtitle = "Vista TV プロフィール",
    avatarInitial = "イニシャル",
    avatarPresets = "プリセット",
    avatarPhoto = "写真",
    makeItYoursTitle = "自分らしくカスタマイズ",
    makeItYoursSubtitle = "フレーム、カラー、名前エフェクト、カバーを選択",
    frameLabel = "フレーム",
    colorLabel = "カラー",
    nameEffectLabel = "名前エフェクト",
    coverLabel = "カバー",
    whatToWatchTitle = "何を見るのが好きですか？",
    whatToWatchSubtitle = "ホーム画面を最適化するため1つ以上選択してください",
    formatsLabel = "フォーマット",
    genresLabel = "ジャンル",
    settingThingsUpTitle = "準備しています",
    settingThingsUpHoldStill = "そのままお待ちください、もうすぐ完了します。",
    statusSavingProfile = "プロフィールを保存中...",
    statusCuratingHome = "ホームカタログを作成中...",
    statusAlmostReady = "まもなく完了",
    tabHome = "ホーム",
    tabLiveTv = "ライブTV",
    tabWatch = "視聴",
    tabLibrary = "ライブラリ",
    tabDownloads = "保存済み",
    tabGuide = "番組表",
    tabSearch = "検索",
    tabSettings = "設定",
    tabMore = "その他",
    playNow = "今すぐ再生",
    details = "詳細",
    myList = "マイリスト",
    continueWatching = "視聴を続ける",
    liveNow = "放送中",
    allTv = "すべて",
    catMovies = "映画",
    catSeries = "シリーズ",
    catAnime = "アニメ",
    catKids = "キッズ",
    popularPrefix = "人気",
    settingsTitle = "設定",
    profileTitle = "プロフィール",
    editProfile = "プロフィールを編集",
    saveProfile = "プロフィールを保存",
    cancel = "キャンセル",
    languageSetting = "言語",
    personaliseSection = "パーソナライズ",
    appearanceTitle = "外観",
    homeHeroModeTitle = "ホームヒーロー表示",
    heroCatalogTitle = "ヒーローカタログ",
    heroCatalogMixed = "ミックストレンド (ランダム5件)",
    uiScaleTitle = "UIスケール",
    dockBackgroundTitle = "ドック背景",
    playbackGesturesSection = "再生とジェスチャー",
    playerControlsTitle = "プレイヤー設定",
    gesturesTitle = "ジェスチャー",
    playerSurfaceTitle = "プレイヤー表示",
    homeFeedTitle = "ホームフィード",
    tastesSummaryLabel = "好みのジャンル",
    vaultExportTitle = ".vault バックアップを書き出す",
    vaultExportSubtitle = "プロフィールやアドオンを端末に保存",
    vaultRestoreTitle = ".vault から復元",
    vaultRestoreSubtitle = "保存済みの .vault バックアップを読み込む",
    replayOnboardingTitle = "初期設定をやり直す",
    replayOnboardingSubtitle = "セットアップ画面をもう一度開く",
  )

private val PortugueseStrings =
  VistaStrings(
    code = "pt",
    tagline = "TV ao vivo, filmes, séries e anime em um só lugar.",
    getStarted = "Começar",
    haveAccount = "Já tenho uma conta",
    restoringVault = "Restaurando cofre...",
    notNow = "Agora não",
    continueCta = "Continuar",
    finishCta = "Concluir",
    chooseLanguageTitle = "Escolha seu idioma",
    chooseLanguageSubtitle = "Personalize títulos, menus e saudações",
    createProfileTitle = "Crie seu perfil",
    createProfileSubtitle = "Adicione seu nome e escolha um avatar",
    nameLabel = "Nome",
    namePlaceholder = "Como devemos chamar você?",
    guestProfile = "Perfil convidado",
    vistaProfileSubtitle = "Perfil Vista TV",
    avatarInitial = "Inicial",
    avatarPresets = "Estilos",
    avatarPhoto = "Foto",
    makeItYoursTitle = "Deixe com a sua cara",
    makeItYoursSubtitle = "Escolha moldura, cor, efeito no nome e capa",
    frameLabel = "Moldura",
    colorLabel = "Cor",
    nameEffectLabel = "Efeito no nome",
    coverLabel = "Capa",
    whatToWatchTitle = "O que você gosta de assistir?",
    whatToWatchSubtitle = "Escolha ao menos um para personalizar seu Início",
    formatsLabel = "Formatos",
    genresLabel = "Gêneros",
    settingThingsUpTitle = "Preparando tudo",
    settingThingsUpHoldStill = "Aguarde um instante, não vai demorar.",
    statusSavingProfile = "Salvando seu perfil...",
    statusCuratingHome = "Montando seus catálogos...",
    statusAlmostReady = "Quase pronto",
    tabHome = "Início",
    tabLiveTv = "TV ao vivo",
    tabWatch = "Explorar",
    tabLibrary = "Biblioteca",
    tabDownloads = "Downloads",
    tabGuide = "Guia",
    tabSearch = "Buscar",
    tabSettings = "Ajustes",
    tabMore = "Mais",
    playNow = "Assistir",
    details = "Detalhes",
    myList = "Minha lista",
    continueWatching = "Continuar assistindo",
    liveNow = "Ao vivo agora",
    allTv = "Toda a TV",
    catMovies = "Filmes",
    catSeries = "Séries",
    catAnime = "Anime",
    catKids = "Infantil",
    popularPrefix = "Popular",
    settingsTitle = "Ajustes",
    profileTitle = "Perfil",
    editProfile = "Editar perfil",
    saveProfile = "Salvar perfil",
    cancel = "Cancelar",
    languageSetting = "Idioma",
    personaliseSection = "Personalizar",
    appearanceTitle = "Aparência",
    homeHeroModeTitle = "Modo Hero inicial",
    heroCatalogTitle = "Catálogo do Hero",
    heroCatalogMixed = "Em alta misto (5 aleatórios)",
    uiScaleTitle = "Escala da interface",
    dockBackgroundTitle = "Fundo da barra",
    playbackGesturesSection = "Reprodução e gestos",
    playerControlsTitle = "Player e controles",
    gesturesTitle = "Gestos",
    playerSurfaceTitle = "Superfície do player",
    homeFeedTitle = "Feed inicial",
    tastesSummaryLabel = "Seus gostos",
    vaultExportTitle = "Exportar backup .vault",
    vaultExportSubtitle = "Salvar perfil, addons e biblioteca localmente",
    vaultRestoreTitle = "Restaurar de .vault",
    vaultRestoreSubtitle = "Carregar um backup .vault existente",
    replayOnboardingTitle = "Refazer introdução",
    replayOnboardingSubtitle = "Passar novamente pela configuração inicial",
  )

fun vistaStringsFor(languageCode: String?): VistaStrings =
  when (languageCode?.trim()?.lowercase()) {
    "hi" -> HindiStrings
    "es" -> SpanishStrings
    "ja" -> JapaneseStrings
    "pt" -> PortugueseStrings
    else -> EnglishStrings
  }

fun VistaStrings.localizedCatalogTitle(rowId: String, fallbackTitle: String): String {
  if (code == "en") return fallbackTitle
  return when (code) {
    "hi" ->
      when (rowId) {
        HomeFeedCatalogs.ROW_TOP_10_WEEK -> "इस सप्ताह के टॉप 10"
        HomeFeedCatalogs.ROW_IN_THEATERS -> "सिनेमाघरों में"
        HomeFeedCatalogs.ROW_BOLLYWOOD_HITS -> "बॉलीवुड हिट्स"
        HomeFeedCatalogs.ROW_NEW_ON_DIGITAL -> "डिजिटल पर नया"
        HomeFeedCatalogs.ROW_SOUTH_INDIAN_MOVIES -> "साउथ इंडियन फ़िल्में"
        HomeFeedCatalogs.ROW_COMING_SOON -> "जल्द आ रही हैं"
        HomeFeedCatalogs.ROW_NEW_EPISODES_TODAY -> "आज के नए एपिसोड"
        HomeFeedCatalogs.ROW_KOREAN_DRAMAS -> "कोरियन ड्रामा"
        HomeFeedCatalogs.ROW_POPULAR_SERIES -> "लोकप्रिय सीरीज़"
        HomeFeedCatalogs.ROW_ANIME_HITS -> "लोकप्रिय एनीमे"
        HomeFeedCatalogs.ROW_ACTION_MOVIES -> "एक्शन फ़िल्में"
        HomeFeedCatalogs.ROW_COMEDY_MOVIES -> "कॉमेडी फ़िल्में"
        HomeFeedCatalogs.ROW_THRILLERS -> "थ्रिलर"
        HomeFeedCatalogs.ROW_POPULAR_MOVIES -> "लोकप्रिय फ़िल्में"
        HomeFeedCatalogs.ROW_SCIFI_MOVIES -> "साइ-फ़ाई फ़िल्में"
        HomeFeedCatalogs.ROW_HORROR_MOVIES -> "हॉरर फ़िल्में"
        HomeFeedCatalogs.ROW_ROMANCE_MOVIES -> "रोमांस फ़िल्में"
        HomeFeedCatalogs.ROW_CRIME_SERIES -> "क्राइम सीरीज़"
        HomeFeedCatalogs.ROW_DRAMA_SERIES -> "ड्रामा सीरीज़"
        HomeFeedCatalogs.ROW_FANTASY_ADVENTURE -> "फैंटेसी और एडवेंचर"
        HomeFeedCatalogs.ROW_SPORTS_ACTION -> "स्पोर्ट्स स्पेशल"
        HomeFeedCatalogs.ROW_TOP_RATED_MOVIES -> "टॉप रेटेड फ़िल्में"
        else -> fallbackTitle
      }
    "es" ->
      when (rowId) {
        HomeFeedCatalogs.ROW_TOP_10_WEEK -> "Top 10 de esta semana"
        HomeFeedCatalogs.ROW_IN_THEATERS -> "En cines"
        HomeFeedCatalogs.ROW_NEW_ON_DIGITAL -> "Nuevo en digital"
        HomeFeedCatalogs.ROW_COMING_SOON -> "Próximamente"
        HomeFeedCatalogs.ROW_NEW_EPISODES_TODAY -> "Nuevos episodios hoy"
        HomeFeedCatalogs.ROW_KOREAN_DRAMAS -> "Dramas coreanos"
        HomeFeedCatalogs.ROW_POPULAR_SERIES -> "Series populares"
        HomeFeedCatalogs.ROW_ANIME_HITS -> "Anime destacado"
        HomeFeedCatalogs.ROW_ACTION_MOVIES -> "Películas de acción"
        HomeFeedCatalogs.ROW_COMEDY_MOVIES -> "Películas de comedia"
        HomeFeedCatalogs.ROW_THRILLERS -> "Suspenso y thrillers"
        HomeFeedCatalogs.ROW_POPULAR_MOVIES -> "Películas populares"
        HomeFeedCatalogs.ROW_SCIFI_MOVIES -> "Ciencia ficción"
        HomeFeedCatalogs.ROW_HORROR_MOVIES -> "Terror"
        HomeFeedCatalogs.ROW_ROMANCE_MOVIES -> "Romance"
        HomeFeedCatalogs.ROW_CRIME_SERIES -> "Series de crimen"
        HomeFeedCatalogs.ROW_DRAMA_SERIES -> "Series de drama"
        HomeFeedCatalogs.ROW_FANTASY_ADVENTURE -> "Fantasía y aventura"
        HomeFeedCatalogs.ROW_SPORTS_ACTION -> "Deportes"
        HomeFeedCatalogs.ROW_TOP_RATED_MOVIES -> "Mejor valoradas"
        else -> fallbackTitle
      }
    "ja" ->
      when (rowId) {
        HomeFeedCatalogs.ROW_TOP_10_WEEK -> "今週のトップ10"
        HomeFeedCatalogs.ROW_IN_THEATERS -> "劇場公開中"
        HomeFeedCatalogs.ROW_NEW_ON_DIGITAL -> "最新配信作品"
        HomeFeedCatalogs.ROW_COMING_SOON -> "近日公開"
        HomeFeedCatalogs.ROW_NEW_EPISODES_TODAY -> "今日の新着エピソード"
        HomeFeedCatalogs.ROW_KOREAN_DRAMAS -> "韓国ドラマ"
        HomeFeedCatalogs.ROW_POPULAR_SERIES -> "人気シリーズ"
        HomeFeedCatalogs.ROW_ANIME_HITS -> "人気アニメ"
        HomeFeedCatalogs.ROW_ACTION_MOVIES -> "アクション映画"
        HomeFeedCatalogs.ROW_COMEDY_MOVIES -> "コメディ映画"
        HomeFeedCatalogs.ROW_THRILLERS -> "スリラー"
        HomeFeedCatalogs.ROW_POPULAR_MOVIES -> "人気映画"
        HomeFeedCatalogs.ROW_SCIFI_MOVIES -> "SF映画"
        HomeFeedCatalogs.ROW_HORROR_MOVIES -> "ホラー映画"
        HomeFeedCatalogs.ROW_ROMANCE_MOVIES -> "ロマンス"
        HomeFeedCatalogs.ROW_CRIME_SERIES -> "クライムドラマ"
        HomeFeedCatalogs.ROW_DRAMA_SERIES -> "ドラマシリーズ"
        HomeFeedCatalogs.ROW_FANTASY_ADVENTURE -> "ファンタジー＆アドベンチャー"
        HomeFeedCatalogs.ROW_SPORTS_ACTION -> "スポーツ"
        HomeFeedCatalogs.ROW_TOP_RATED_MOVIES -> "高評価映画"
        else -> fallbackTitle
      }
    "pt" ->
      when (rowId) {
        HomeFeedCatalogs.ROW_TOP_10_WEEK -> "Top 10 da semana"
        HomeFeedCatalogs.ROW_IN_THEATERS -> "Nos cinemas"
        HomeFeedCatalogs.ROW_NEW_ON_DIGITAL -> "Novo no digital"
        HomeFeedCatalogs.ROW_COMING_SOON -> "Em breve"
        HomeFeedCatalogs.ROW_NEW_EPISODES_TODAY -> "Novos episódios hoje"
        HomeFeedCatalogs.ROW_KOREAN_DRAMAS -> "Doramas coreanos"
        HomeFeedCatalogs.ROW_POPULAR_SERIES -> "Séries populares"
        HomeFeedCatalogs.ROW_ANIME_HITS -> "Animes em alta"
        HomeFeedCatalogs.ROW_ACTION_MOVIES -> "Filmes de ação"
        HomeFeedCatalogs.ROW_COMEDY_MOVIES -> "Comédias"
        HomeFeedCatalogs.ROW_THRILLERS -> "Suspense e thrillers"
        HomeFeedCatalogs.ROW_POPULAR_MOVIES -> "Filmes populares"
        HomeFeedCatalogs.ROW_SCIFI_MOVIES -> "Ficção científica"
        HomeFeedCatalogs.ROW_HORROR_MOVIES -> "Terror"
        HomeFeedCatalogs.ROW_ROMANCE_MOVIES -> "Romance"
        HomeFeedCatalogs.ROW_CRIME_SERIES -> "Séries policiais"
        HomeFeedCatalogs.ROW_DRAMA_SERIES -> "Séries de drama"
        HomeFeedCatalogs.ROW_FANTASY_ADVENTURE -> "Fantasia e aventura"
        HomeFeedCatalogs.ROW_SPORTS_ACTION -> "Esportes"
        HomeFeedCatalogs.ROW_TOP_RATED_MOVIES -> "Mais bem avaliados"
        else -> fallbackTitle
      }
    else -> fallbackTitle
  }
}

val LocalVistaStrings = staticCompositionLocalOf { EnglishStrings }
