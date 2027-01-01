package app.simple.felicity.preferences

import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import app.simple.felicity.manager.SharedPreferences.getSharedPreferences

/**
 * Preference store for the 白い熊 音楽 UI customization layer (fork-only).
 *
 * Two-tier color model (same concept as the sister forks denwa/messeji):
 * four foundation slots (background / text / accent / border) with hard
 * black-yellow defaults, and derived slots that inherit from the foundation
 * unless an explicit override is stored. [UNSET] marks "no override".
 */
object ShiroikumaPreferences {

    const val UNSET = Int.MIN_VALUE

    const val UI_ENABLED = "sk_ui_enabled"

    // Foundation slots
    const val BACKGROUND = "sk_background"
    const val TEXT = "sk_text"
    const val ACCENT = "sk_accent"
    const val BORDER = "sk_border"

    // Surface slots (ViewGroupTheme)
    const val HIGHLIGHT = "sk_highlight"
    const val SELECTED = "sk_selected"
    const val DIVIDER = "sk_divider"
    const val SPOT = "sk_spot"

    // Text slots (TextViewTheme)
    const val TEXT_HEADER = "sk_text_header"
    const val TEXT_PRIMARY = "sk_text_primary"
    const val TEXT_SECONDARY = "sk_text_secondary"
    const val TEXT_TERTIARY = "sk_text_tertiary"
    const val TEXT_QUATERNARY = "sk_text_quaternary"

    /**
     * The dim gold explanatory text on a settings page is drawn in — the descriptions
     * under a label and the thin rule down an item's left edge. A settable role rather
     * than a constant, so it follows a changed text colour instead of fighting it.
     */
    const val SETTINGS_NOTE = "sk_settings_note"

    // Icon slots (IconTheme)
    const val ICON_REGULAR = "sk_icon_regular"
    const val ICON_SECONDARY = "sk_icon_secondary"
    const val ICON_DISABLED = "sk_icon_disabled"

    // Accent slots
    const val ACCENT_PRIMARY = "sk_accent_primary"
    const val ACCENT_SECONDARY = "sk_accent_secondary"
    const val SWITCH_OFF = "sk_switch_off"

    /**
     * The dim, opaque yellow an outlined [app.simple.felicity.shiroikuma.SkSwitch] wears when
     * it is off. Separate from [SWITCH_OFF], which fills the track of the stock switches and
     * would be far too loud at this brightness.
     */
    const val SWITCH_OFF_DIM = "sk_switch_off_dim"

    // Button roles — every pill reads these three; a button that deletes lends BUTTON_DELETE
    // to its frame and label.
    const val BUTTON_TEXT = "sk_button_text"
    const val BUTTON_FRAME = "sk_button_frame"
    const val BUTTON_GROUND = "sk_button_ground"
    const val BUTTON_DELETE = "sk_button_delete"

    // Dialog roles, for the fork's own dialogs and for every one of upstream's
    const val DIALOG_GROUND = "sk_dialog_ground"
    const val DIALOG_FRAME = "sk_dialog_frame"
    const val DIALOG_TITLE = "sk_dialog_title"
    const val DIALOG_TEXT = "sk_dialog_text"
    const val DIALOG_NOTE = "sk_dialog_note"

    // Toasts — the brief flash messages of SkFlash.
    const val TOAST_GROUND = "sk_toast_ground"
    const val TOAST_FRAME = "sk_toast_frame"
    const val TOAST_TEXT = "sk_toast_text"

    // Switch roles — outline and dot, on and off. The off outline is SWITCH_OFF_DIM.
    const val SWITCH_ON_OUTLINE = "sk_switch_on_outline"
    const val SWITCH_ON_DOT = "sk_switch_on_dot"
    const val SWITCH_OFF_DOT = "sk_switch_off_dot"

    /** The tick inside a checked check box — a selection mark, never a switch. */
    const val CHECK_TICK = "sk_check_tick"

    // Menu roles
    const val MENU_LABEL = "sk_menu_label"
    const val MENU_ROW_FRAME = "sk_menu_row_frame"
    const val MENU_DIVIDER = "sk_menu_divider"
    const val MENU_ICON_CONNECT = "sk_menu_icon_connect"
    const val MENU_ICON_WRITE = "sk_menu_icon_write"
    const val MENU_ICON_PERSON = "sk_menu_icon_person"
    const val MENU_ICON_SHARE = "sk_menu_icon_share"
    const val MENU_ICON_VIEW = "sk_menu_icon_view"
    const val MENU_ICON_BLOCK = "sk_menu_icon_block"
    const val MENU_ICON_DELETE = "sk_menu_icon_delete"

    // Section icons of the UI page — seven colours, each with one meaning
    const val SECTION_BASE = "sk_section_base"
    const val SECTION_CONTROLS = "sk_section_controls"
    const val SECTION_WORDS = "sk_section_words"
    const val SECTION_FRAME = "sk_section_frame"
    const val SECTION_REACH = "sk_section_reach"
    const val SECTION_WARNING = "sk_section_warning"
    const val SECTION_FLASH = "sk_section_flash"

    // The UI page's chip index
    const val CHIP_TEXT = "sk_chip_text"
    const val CHIP_FRAME = "sk_chip_frame"

    // Player slots
    const val VISUALIZER = "sk_visualizer"
    const val LYRICS_CURRENT = "sk_lyrics_current"
    const val LYRICS_OTHER = "sk_lyrics_other"
    const val VOLUME_LEVEL = "sk_volume_level"
    const val VOLUME_BOOSTED = "sk_volume_boosted"

    // The volume swipe at the right edge of the player, and the boost above 100 %
    const val VOLUME_SWIPE = "sk_volume_swipe"
    const val VOLUME_BOOST = "sk_volume_boost"
    const val VOLUME_BOOST_MAX = "sk_volume_boost_max"
    const val DEFAULT_VOLUME_BOOST_MAX = 200
    const val MIN_VOLUME_BOOST_MAX = 100
    const val MAX_VOLUME_BOOST_MAX = 200
    const val MIN_VOLUME_GAIN = 0.02F

    // Filter roles — the chips, tokens and the fold button of a narrowed list.
    const val FILTER_KIND = "sk_filter_kind"
    const val FILTER_BASE = "sk_filter_base"
    const val FILTER_BADGE = "sk_filter_badge"
    const val FILTER_FRAME_ON = "sk_filter_frame_on"
    const val FILTER_FRAME_OFF = "sk_filter_frame_off"
    const val FILTER_GLOW = "sk_filter_glow"
    const val DEFAULT_FILTER_FRAME_ON = 3F
    const val DEFAULT_FILTER_FRAME_OFF = 1.25F
    const val DEFAULT_FILTER_GLOW = 6F
    const val FILTER_BADGE_SIZE = "sk_filter_badge_size"
    const val DEFAULT_FILTER_BADGE_SIZE = 15F
    const val MIN_FILTER_BADGE_SIZE = 10F
    const val MAX_FILTER_BADGE_SIZE = 24F
    const val MAX_FILTER_FRAME = 5F
    const val MAX_FILTER_GLOW = 12F
    private const val FILTER_ORDER_PREFIX = "sk_filter_order_"
    private const val FILTER_PINS_PREFIX = "sk_filter_pins_"

    // The file dialog: what stands in it, the field of a name or a search, and what a search finds.
    const val FILE_SURROUND = "sk_file_surround"
    const val FILE_SAVE = "sk_file_save"
    const val FILE_OPEN = "sk_file_open"
    const val FILE_DIRECTORY = "sk_file_directory"
    const val FILE_NAME = "sk_file_name"
    const val FILE_BOX_FRAME = "sk_file_box_frame"
    const val FILE_MARK = "sk_file_mark"
    const val FILE_BACK = "sk_file_back"
    const val FILE_TOOL = "sk_file_tool"
    const val FILE_ROW_LINE = "sk_file_row_line"
    const val FILE_GRIP = "sk_file_grip"
    const val FILE_ROOM = "sk_file_room"
    const val FILE_ROOM_TRACK = "sk_file_room_track"
    const val FILE_WARNING = "sk_file_warning"
    const val FILE_FIELD_TEXT = "sk_file_field_text"
    const val FILE_FIELD_FRAME = "sk_file_field_frame"
    const val FILE_FIELD_SELECTION = "sk_file_field_selection"
    const val FILE_SEARCH_NAME = "sk_file_search_name"
    const val FILE_SEARCH_TAGS = "sk_file_search_tags"
    const val FILE_SEARCH_REGEX = "sk_file_search_regex"
    const val FILE_SEARCH_HOW = "sk_file_search_how"
    const val FILE_FOUND_KINDS = "sk_file_found_kinds"
    const val FILE_FOUND_CODES = "sk_file_found_codes"
    const val FILE_FOUND_YEARS = "sk_file_found_years"
    const val FILE_FOUND_DIRECTORIES = "sk_file_found_directories"
    const val FILE_FOUND_PICTURES = "sk_file_found_pictures"
    const val FILE_FOUND_VIDEOS = "sk_file_found_videos"
    const val FILE_FOUND_AUDIO = "sk_file_found_audio"
    const val FILE_FOUND_DOCUMENTS = "sk_file_found_documents"
    const val FILE_FOUND_ARCHIVES = "sk_file_found_archives"
    const val FILE_FOUND_APPS = "sk_file_found_apps"
    const val FILE_FOUND_OTHER = "sk_file_found_other"

    // The share dialog and the editor of its pills.
    const val SHARE_FRAME = "sk_share_frame"
    const val SHARE_LABEL = "sk_share_label"
    const val SHARE_ADD = "sk_share_add"
    const val SHARE_COUNT = "sk_share_count"
    const val SHARE_COUNT_GROUND = "sk_share_count_ground"
    const val SHARE_GRIP = "sk_share_grip"
    const val SHARE_TRACK = "sk_share_track"
    const val SHARE_TILE = "sk_share_tile"
    const val SHARE_CAUTION = "sk_share_caution"

    /** Further sources of timed lyrics, asked beside LRCLIB. */
    const val LYRICS_NETEASE = "sk_lyrics_source_netease"
    const val LYRICS_KUGOU = "sk_lyrics_source_kugou"
    const val LYRICS_NEVER = "sk_lyrics_never"
    const val LYRICS_NOT_FOUND = "sk_lyrics_not_found"
    const val LYRICS_NOT_FOUND_DAYS = 30L

    // UI page arrangement: section order and which sections are open. Plain sk_ keys, so they
    // travel in the UI export with the colours.
    const val UI_SECTION_ORDER = "sk_ui_section_order"
    const val UI_SECTIONS_OPEN = "sk_ui_sections_open"

    // Player behavior
    const val KEEP_SCREEN_ON = "sk_keep_screen_on"

    // Sizes
    const val BORDER_WIDTH = "sk_border_width"
    const val TEXT_SCALE = "sk_text_scale"
    const val FONT_WEIGHT_DELTA = "sk_font_weight_delta"

    const val RECENT_COLORS = "sk_recent_colors"

    const val PALETTE_BLACK = 0xFF000000.toInt()
    const val PALETTE_YELLOW = 0xFFFFFF00.toInt()
    const val PALETTE_BLUE = 0xFF0000FF.toInt() // PowerAmp-style visualizer blue

    // Colours that carry meaning — the settled defaults of the menu and section icon roles.
    const val PALETTE_GREEN = 0xFF00A550.toInt()
    const val PALETTE_HEAVY_BLUE = 0xFF0066FF.toInt()
    const val PALETTE_LIGHT_BLUE = 0xFF00B0FF.toInt()
    const val PALETTE_ORANGE = 0xFFFF8000.toInt()
    const val PALETTE_ROSE = 0xFFFF3D7F.toInt()
    const val PALETTE_RED = 0xFFFF0000.toInt()

    const val DEFAULT_BORDER_WIDTH = 1F
    const val MAX_BORDER_WIDTH = 8F
    const val DEFAULT_TEXT_SCALE = 1F
    const val MIN_TEXT_SCALE = 0.5F
    const val MAX_TEXT_SCALE = 2F
    const val MAX_FONT_WEIGHT_DELTA = 300
    const val MAX_RECENT_COLORS = 8

    val colorKeys = listOf(
            BACKGROUND, TEXT, ACCENT, BORDER,
            HIGHLIGHT, SELECTED, DIVIDER, SPOT,
            TEXT_HEADER, TEXT_PRIMARY, TEXT_SECONDARY, TEXT_TERTIARY, TEXT_QUATERNARY,
            ICON_REGULAR, ICON_SECONDARY, ICON_DISABLED,
            ACCENT_PRIMARY, ACCENT_SECONDARY, SWITCH_OFF, SWITCH_OFF_DIM, VISUALIZER,
            LYRICS_CURRENT, LYRICS_OTHER, VOLUME_LEVEL, VOLUME_BOOSTED,
            FILTER_KIND, FILTER_BASE, FILTER_BADGE,
            SETTINGS_NOTE,
            BUTTON_TEXT, BUTTON_FRAME, BUTTON_GROUND, BUTTON_DELETE,
            DIALOG_GROUND, DIALOG_FRAME, DIALOG_TITLE, DIALOG_TEXT, DIALOG_NOTE,
            TOAST_GROUND, TOAST_FRAME, TOAST_TEXT,
            SWITCH_ON_OUTLINE, SWITCH_ON_DOT, SWITCH_OFF_DOT, CHECK_TICK,
            MENU_LABEL, MENU_ROW_FRAME, MENU_DIVIDER,
            MENU_ICON_CONNECT, MENU_ICON_WRITE, MENU_ICON_PERSON, MENU_ICON_SHARE,
            MENU_ICON_VIEW, MENU_ICON_BLOCK, MENU_ICON_DELETE,
            SECTION_BASE, SECTION_CONTROLS, SECTION_WORDS, SECTION_FRAME,
            SECTION_REACH, SECTION_WARNING, SECTION_FLASH,
            CHIP_TEXT, CHIP_FRAME,
            FILE_SURROUND, FILE_SAVE, FILE_OPEN, FILE_DIRECTORY, FILE_NAME,
            FILE_BOX_FRAME, FILE_MARK, FILE_BACK, FILE_TOOL, FILE_ROW_LINE,
            FILE_GRIP, FILE_ROOM, FILE_ROOM_TRACK, FILE_WARNING, FILE_FIELD_TEXT,
            FILE_FIELD_FRAME, FILE_FIELD_SELECTION, FILE_SEARCH_NAME, FILE_SEARCH_TAGS, FILE_SEARCH_REGEX,
            FILE_SEARCH_HOW, FILE_FOUND_KINDS, FILE_FOUND_CODES, FILE_FOUND_YEARS, FILE_FOUND_DIRECTORIES,
            FILE_FOUND_PICTURES, FILE_FOUND_VIDEOS, FILE_FOUND_AUDIO, FILE_FOUND_DOCUMENTS, FILE_FOUND_ARCHIVES,
            FILE_FOUND_APPS, FILE_FOUND_OTHER, SHARE_FRAME, SHARE_LABEL, SHARE_ADD,
            SHARE_COUNT, SHARE_COUNT_GROUND, SHARE_GRIP, SHARE_TRACK, SHARE_TILE,
            SHARE_CAUTION)

    /** Removes every stored colour, so each role shows its default again. */
    fun resetAllColors() {
        getSharedPreferences().edit { colorKeys.forEach { remove(it) } }
    }

    // ---------------------------------------------------------------------------------------------------------- //

    fun getSectionOrder(): List<String> {
        return getSharedPreferences().getString(UI_SECTION_ORDER, null)?.split(',')?.filter { it.isNotEmpty() } ?: emptyList()
    }

    fun setSectionOrder(order: List<String>) {
        getSharedPreferences().edit { putString(UI_SECTION_ORDER, order.joinToString(",")) }
    }

    fun clearSectionOrder() {
        getSharedPreferences().edit { remove(UI_SECTION_ORDER) }
    }

    fun getOpenSections(): Set<String> {
        return getSharedPreferences().getString(UI_SECTIONS_OPEN, null)?.split(',')?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()
    }

    fun setOpenSections(open: Set<String>) {
        getSharedPreferences().edit { putString(UI_SECTIONS_OPEN, open.joinToString(",")) }
    }

    // ---------------------------------------------------------------------------------------------------------- //

    fun isEnabled(): Boolean {
        return getSharedPreferences().getBoolean(UI_ENABLED, true)
    }

    fun setEnabled(enabled: Boolean) {
        getSharedPreferences().edit { putBoolean(UI_ENABLED, enabled) }
    }

    // ---------------------------------------------------------------------------------------------------------- //

    /** Whether the screen is kept awake while music is playing and the app is in the foreground. */
    fun isKeepScreenOnEnabled(): Boolean {
        return getSharedPreferences().getBoolean(KEEP_SCREEN_ON, true)
    }

    fun setKeepScreenOnEnabled(enabled: Boolean) {
        getSharedPreferences().edit { putBoolean(KEEP_SCREEN_ON, enabled) }
    }

    // ---------------------------------------------------------------------------------------------------------- //

    fun getStoredColor(key: String): Int {
        return getSharedPreferences().getInt(key, UNSET)
    }

    fun setColor(key: String, color: Int) {
        getSharedPreferences().edit { putInt(key, color) }
    }

    fun clearColor(key: String) {
        getSharedPreferences().edit { remove(key) }
    }

    fun isOverridden(key: String): Boolean {
        return getStoredColor(key) != UNSET
    }

    /**
     * Effective color of a slot: the stored override if present, otherwise the
     * value derived from the foundation slots (which themselves default to the
     * black-yellow palette).
     */
    fun getEffectiveColor(key: String): Int {
        val stored = getStoredColor(key)
        if (stored != UNSET) return stored

        val background = getStoredColor(BACKGROUND).takeIf { it != UNSET } ?: PALETTE_BLACK
        val text = getStoredColor(TEXT).takeIf { it != UNSET } ?: PALETTE_YELLOW
        val accent = getStoredColor(ACCENT).takeIf { it != UNSET } ?: PALETTE_YELLOW

        return when (key) {
            BACKGROUND -> background
            TEXT -> text
            ACCENT -> accent
            BORDER -> accent
            HIGHLIGHT -> ColorUtils.blendARGB(background, text, 0.10F)
            SELECTED -> ColorUtils.blendARGB(background, text, 0.18F)
            DIVIDER -> withAlpha(text, 0x3C)
            SPOT -> withAlpha(text, 0x1E)
            TEXT_HEADER -> text
            TEXT_PRIMARY -> text
            TEXT_SECONDARY -> withAlpha(text, 0xC8)
            TEXT_TERTIARY -> withAlpha(text, 0x96)
            TEXT_QUATERNARY -> withAlpha(text, 0x64)
            // 0.784 of the way from the background to the text: #C8C800 on black-yellow.
            SETTINGS_NOTE -> ColorUtils.blendARGB(background, text, 0.784F)
            ICON_REGULAR -> text
            ICON_SECONDARY -> withAlpha(text, 0xAA)
            ICON_DISABLED -> withAlpha(text, 0x55)
            ACCENT_PRIMARY -> accent
            ACCENT_SECONDARY -> ColorUtils.blendARGB(accent, 0xFFFFFFFF.toInt(), 0.25F)
            SWITCH_OFF -> ColorUtils.blendARGB(background, text, 0.25F)
            // 0.55 of the way from the background to the text: #8C8C00 on black-yellow.
            SWITCH_OFF_DIM -> ColorUtils.blendARGB(background, text, 0.55F)
            VISUALIZER -> PALETTE_BLUE
            LYRICS_CURRENT -> accent
            // The lines that are not sung now: the dim yellow of a switch that is off.
            LYRICS_OTHER -> getEffectiveColor(SWITCH_OFF_DIM)
            VOLUME_LEVEL -> accent
            VOLUME_BOOSTED -> PALETTE_ORANGE
            FILTER_KIND -> getEffectiveColor(SECTION_REACH)
            FILTER_BASE -> accent
            FILTER_BADGE -> accent
            BUTTON_TEXT, BUTTON_FRAME -> accent
            BUTTON_GROUND -> background
            BUTTON_DELETE -> PALETTE_RED
            DIALOG_GROUND -> background
            DIALOG_FRAME -> accent
            DIALOG_TITLE, DIALOG_TEXT -> text
            DIALOG_NOTE -> getEffectiveColor(TEXT_SECONDARY)
            // Each follows the role toasts used before they had their own, until it is set.
            TOAST_GROUND -> background
            TOAST_FRAME -> getEffectiveColor(BORDER)
            TOAST_TEXT -> getEffectiveColor(TEXT_PRIMARY)
            SWITCH_ON_OUTLINE, SWITCH_ON_DOT -> accent
            SWITCH_OFF_DOT -> getEffectiveColor(SWITCH_OFF_DIM)
            CHECK_TICK -> background
            MENU_LABEL -> text
            MENU_ROW_FRAME -> accent
            // 0.7 of the way from the background to the accent: #B3B300 on black-yellow.
            MENU_DIVIDER -> ColorUtils.blendARGB(background, accent, 0.7F)
            MENU_ICON_CONNECT -> PALETTE_GREEN
            MENU_ICON_WRITE -> PALETTE_HEAVY_BLUE
            MENU_ICON_PERSON -> PALETTE_LIGHT_BLUE
            MENU_ICON_SHARE -> PALETTE_ORANGE
            MENU_ICON_VIEW -> accent
            MENU_ICON_BLOCK -> PALETTE_ROSE
            MENU_ICON_DELETE -> PALETTE_RED
            SECTION_BASE -> accent
            SECTION_CONTROLS -> PALETTE_GREEN
            SECTION_WORDS -> PALETTE_LIGHT_BLUE
            SECTION_FRAME -> PALETTE_HEAVY_BLUE
            SECTION_REACH -> PALETTE_ORANGE
            SECTION_WARNING -> PALETTE_RED
            SECTION_FLASH -> PALETTE_ROSE
            CHIP_TEXT, CHIP_FRAME -> accent
            FILE_SURROUND -> withAlpha(background, 0xB3)
            FILE_SAVE -> PALETTE_ORANGE
            FILE_OPEN -> PALETTE_LIGHT_BLUE
            FILE_DIRECTORY -> PALETTE_HEAVY_BLUE
            FILE_NAME -> PALETTE_LIGHT_BLUE
            FILE_BOX_FRAME -> ColorUtils.blendARGB(background, accent, 0.7F)
            FILE_MARK -> accent
            FILE_BACK -> ColorUtils.blendARGB(background, accent, 0.55F)
            FILE_TOOL -> accent
            FILE_ROW_LINE -> ColorUtils.blendARGB(background, accent, 0.3F)
            FILE_GRIP -> accent
            FILE_ROOM -> accent
            FILE_ROOM_TRACK -> ColorUtils.blendARGB(background, accent, 0.35F)
            FILE_WARNING -> getEffectiveColor(BUTTON_DELETE)
            FILE_FIELD_TEXT -> getEffectiveColor(DIALOG_TEXT)
            FILE_FIELD_FRAME -> accent
            FILE_FIELD_SELECTION -> withAlpha(accent, 0x66)
            FILE_SEARCH_NAME -> PALETTE_ROSE
            FILE_SEARCH_TAGS -> PALETTE_LIGHT_BLUE
            FILE_SEARCH_REGEX -> PALETTE_ORANGE
            FILE_SEARCH_HOW -> PALETTE_HEAVY_BLUE
            FILE_FOUND_KINDS -> PALETTE_HEAVY_BLUE
            FILE_FOUND_CODES -> accent
            FILE_FOUND_YEARS -> PALETTE_ORANGE
            FILE_FOUND_DIRECTORIES -> 0xFFFFFFFF.toInt()
            FILE_FOUND_PICTURES -> PALETTE_LIGHT_BLUE
            FILE_FOUND_VIDEOS -> PALETTE_ROSE
            FILE_FOUND_AUDIO -> PALETTE_ORANGE
            FILE_FOUND_DOCUMENTS -> accent
            FILE_FOUND_ARCHIVES -> getEffectiveColor(SWITCH_OFF_DIM)
            FILE_FOUND_APPS -> PALETTE_RED
            FILE_FOUND_OTHER -> 0xFF9E9E9E.toInt()
            SHARE_FRAME -> getEffectiveColor(MENU_ROW_FRAME)
            SHARE_LABEL -> getEffectiveColor(MENU_LABEL)
            SHARE_ADD -> getEffectiveColor(MENU_ICON_SHARE)
            SHARE_COUNT -> getEffectiveColor(SETTINGS_NOTE)
            SHARE_COUNT_GROUND -> getEffectiveColor(DIALOG_GROUND)
            SHARE_GRIP -> accent
            SHARE_TRACK -> ColorUtils.blendARGB(background, accent, 0.35F)
            SHARE_TILE -> ColorUtils.blendARGB(background, accent, 0.55F)
            SHARE_CAUTION -> PALETTE_ORANGE
            else -> text
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return (color and 0x00FFFFFF) or (alpha shl 24)
    }

    // ---------------------------------------------------------------------------------------------------------- //

    /** Whether a vertical swipe at the right edge of the player changes the volume. */
    fun isVolumeSwipeEnabled(): Boolean {
        return getSharedPreferences().getBoolean(VOLUME_SWIPE, true)
    }

    fun setVolumeSwipeEnabled(enabled: Boolean) {
        getSharedPreferences().edit { putBoolean(VOLUME_SWIPE, enabled) }
    }

    /** The highest volume the swipe reaches, in per cent; 100 switches the boost off. */
    fun getVolumeBoostMax(): Int {
        return getSharedPreferences().getInt(VOLUME_BOOST_MAX, DEFAULT_VOLUME_BOOST_MAX)
            .coerceIn(MIN_VOLUME_BOOST_MAX, MAX_VOLUME_BOOST_MAX)
    }

    fun setVolumeBoostMax(percent: Int) {
        val max = percent.coerceIn(MIN_VOLUME_BOOST_MAX, MAX_VOLUME_BOOST_MAX)
        getSharedPreferences().edit { putInt(VOLUME_BOOST_MAX, max) }
        if (getVolumeBoost() > max / 100F) setVolumeBoost(max / 100F)
    }

    /**
     * The engine's own gain, linear: above 1.0 it is the boost (never above the stored ceiling),
     * below 1.0 it is the fine step between two steps of the system volume, so that the swipe
     * can move by 1 %.
     */
    fun getVolumeBoost(): Float {
        return getSharedPreferences().getFloat(VOLUME_BOOST, 1F)
            .coerceIn(MIN_VOLUME_GAIN, getVolumeBoostMax() / 100F)
    }

    fun setVolumeBoost(gain: Float) {
        getSharedPreferences().edit {
            putFloat(VOLUME_BOOST, gain.coerceIn(MIN_VOLUME_GAIN, getVolumeBoostMax() / 100F))
        }
    }

    fun isLyricsNetEaseEnabled(): Boolean = getSharedPreferences().getBoolean(LYRICS_NETEASE, true)

    fun setLyricsNetEaseEnabled(enabled: Boolean) {
        getSharedPreferences().edit { putBoolean(LYRICS_NETEASE, enabled) }
    }

    // ---- Songs the lyrics download leaves alone ----
    // Both lists are plain strings under sk_ keys, so they travel in the UI export. A song is
    // named by artist, title and length, not by its path, so that a list is still good on
    // another device or after the files have moved.

    /** The name a song has in the two lists below. */
    fun lyricsKey(artist: String?, title: String?, durationMs: Long): String =
        listOf(artist.orEmpty(), title.orEmpty()).joinToString("|") {
            it.trim().lowercase().replace(Regex("[|\\t\\n\\r]"), " ")
        } + "|" + (durationMs / 1000L)

    /** The songs marked as having no lyrics: never asked for, by the run or by the player. */
    fun lyricsNever(): Set<String> =
        getSharedPreferences().getString(LYRICS_NEVER, "").orEmpty().split('\n').filter { it.isNotEmpty() }.toSet()

    fun isLyricsNever(key: String): Boolean = key in lyricsNever()

    fun setLyricsNever(key: String, never: Boolean) {
        val all = lyricsNever().toMutableSet()
        if (never) all.add(key) else all.remove(key)
        getSharedPreferences().edit { putString(LYRICS_NEVER, all.joinToString("\n")) }
    }

    private fun lyricsNotFoundAll(): Map<String, Long> =
        getSharedPreferences().getString(LYRICS_NOT_FOUND, "").orEmpty().split('\n').mapNotNull { line ->
            val at = line.indexOf('\t')
            val day = if (at > 0) line.substring(0, at).toLongOrNull() else null
            if (day == null) null else line.substring(at + 1) to day
        }.toMap()

    private fun today(): Long = System.currentTimeMillis() / 86_400_000L

    /** The songs no source had lyrics for within the last [LYRICS_NOT_FOUND_DAYS] days. */
    fun lyricsNotFoundRecently(): Set<String> {
        val from = today() - LYRICS_NOT_FOUND_DAYS
        return lyricsNotFoundAll().filterValues { it >= from }.keys
    }

    /** Remembers that nothing was found for the song today; older entries are dropped on the way. */
    fun markLyricsNotFound(key: String) {
        val from = today() - LYRICS_NOT_FOUND_DAYS
        val all = lyricsNotFoundAll().filterValues { it >= from }.toMutableMap()
        all[key] = today()
        getSharedPreferences().edit { putString(LYRICS_NOT_FOUND, all.entries.joinToString("\n") { "${it.value}\t${it.key}" }) }
    }

    fun clearLyricsNotFound() {
        getSharedPreferences().edit { remove(LYRICS_NOT_FOUND) }
    }

    fun isLyricsKugouEnabled(): Boolean = getSharedPreferences().getBoolean(LYRICS_KUGOU, true)

    fun setLyricsKugouEnabled(enabled: Boolean) {
        getSharedPreferences().edit { putBoolean(LYRICS_KUGOU, enabled) }
    }

    fun getFilterFrameOn(): Float =
        getSharedPreferences().getFloat(FILTER_FRAME_ON, DEFAULT_FILTER_FRAME_ON).coerceIn(1F, MAX_FILTER_FRAME)

    fun setFilterFrameOn(dp: Float) {
        getSharedPreferences().edit { putFloat(FILTER_FRAME_ON, dp.coerceIn(1F, MAX_FILTER_FRAME)) }
    }

    fun getFilterFrameOff(): Float =
        getSharedPreferences().getFloat(FILTER_FRAME_OFF, DEFAULT_FILTER_FRAME_OFF).coerceIn(0.5F, MAX_FILTER_FRAME)

    fun setFilterFrameOff(dp: Float) {
        getSharedPreferences().edit { putFloat(FILTER_FRAME_OFF, dp.coerceIn(0.5F, MAX_FILTER_FRAME)) }
    }

    fun getFilterGlow(): Float =
        getSharedPreferences().getFloat(FILTER_GLOW, DEFAULT_FILTER_GLOW).coerceIn(0F, MAX_FILTER_GLOW)

    fun setFilterGlow(dp: Float) {
        getSharedPreferences().edit { putFloat(FILTER_GLOW, dp.coerceIn(0F, MAX_FILTER_GLOW)) }
    }

    /** The badge of the fold button, across, in dp. */
    fun getFilterBadgeSize(): Float =
        getSharedPreferences().getFloat(FILTER_BADGE_SIZE, DEFAULT_FILTER_BADGE_SIZE)
            .coerceIn(MIN_FILTER_BADGE_SIZE, MAX_FILTER_BADGE_SIZE)

    fun setFilterBadgeSize(dp: Float) {
        getSharedPreferences().edit { putFloat(FILTER_BADGE_SIZE, dp.coerceIn(MIN_FILTER_BADGE_SIZE, MAX_FILTER_BADGE_SIZE)) }
    }

    /** The order 白い熊 dragged the chips of [group] on [screen] into; empty = the default order. */
    fun getFilterOrder(screen: String, group: String): List<String> =
        getSharedPreferences().getString("$FILTER_ORDER_PREFIX${screen}_$group", null)
            ?.split(',')?.filter { it.isNotEmpty() } ?: emptyList()

    fun setFilterOrder(screen: String, group: String, order: List<String>) {
        getSharedPreferences().edit { putString("$FILTER_ORDER_PREFIX${screen}_$group", order.joinToString(",")) }
    }

    /** The filters pinned up into the row of [screen], in their order; null = the default pins. */
    fun getFilterPins(screen: String): List<String>? =
        getSharedPreferences().getString("$FILTER_PINS_PREFIX$screen", null)?.split(',')?.filter { it.isNotEmpty() }

    fun setFilterPins(screen: String, pins: List<String>) {
        getSharedPreferences().edit { putString("$FILTER_PINS_PREFIX$screen", pins.joinToString(",")) }
    }

    /** Every screen's chip order and pins go back to the default. */
    fun resetFilterOrder() {
        val prefs = getSharedPreferences()
        val keys = prefs.all.keys.filter { 
            it.startsWith(FILTER_ORDER_PREFIX) || it.startsWith(FILTER_PINS_PREFIX) ||
                    // the filters of the file dialog's search
                    it.startsWith("sk_filter.") && (it.endsWith(".groups") || it.endsWith(".pins") || ".chips." in it)
        }
        prefs.edit { keys.forEach { remove(it) } }
    }

    /** The filter fold-under of [screen]: open or folded, and one line per group or every chip in view. */
    fun isFilterFoldOpen(screen: String): Boolean = getSharedPreferences().getBoolean("sk_filter_open_$screen", false)

    fun setFilterFoldOpen(screen: String, open: Boolean) {
        getSharedPreferences().edit { putBoolean("sk_filter_open_$screen", open) }
    }

    fun isFilterFoldWrapped(screen: String): Boolean = getSharedPreferences().getBoolean("sk_filter_wrapped_$screen", false)

    fun setFilterFoldWrapped(screen: String, wrapped: Boolean) {
        getSharedPreferences().edit { putBoolean("sk_filter_wrapped_$screen", wrapped) }
    }

    fun getBorderWidth(): Float {
        return getSharedPreferences().getFloat(BORDER_WIDTH, DEFAULT_BORDER_WIDTH)
    }

    fun setBorderWidth(width: Float) {
        getSharedPreferences().edit { putFloat(BORDER_WIDTH, width.coerceIn(0F, MAX_BORDER_WIDTH)) }
    }

    fun getTextScale(): Float {
        return getSharedPreferences().getFloat(TEXT_SCALE, DEFAULT_TEXT_SCALE)
    }

    fun setTextScale(scale: Float) {
        getSharedPreferences().edit { putFloat(TEXT_SCALE, scale.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE)) }
    }

    fun getFontWeightDelta(): Int {
        return getSharedPreferences().getInt(FONT_WEIGHT_DELTA, 0)
    }

    fun setFontWeightDelta(delta: Int) {
        getSharedPreferences().edit { putInt(FONT_WEIGHT_DELTA, delta.coerceIn(-MAX_FONT_WEIGHT_DELTA, MAX_FONT_WEIGHT_DELTA)) }
    }

    /**
     * Writes the shared corner-radius preference without the 1F floor that
     * [AppearancePreferences.setCornerRadius] applies, so the border/corner
     * sliders can go all the way to zero.
     */
    fun setCornerRadiusExact(radius: Float) {
        getSharedPreferences().edit { putFloat(AppearancePreferences.APP_CORNER_RADIUS, radius.coerceIn(0F, AppearancePreferences.MAX_CORNER_RADIUS)) }
    }

    // ---------------------------------------------------------------------------------------------------------- //

    fun getRecentColors(): List<Int> {
        val raw = getSharedPreferences().getString(RECENT_COLORS, null) ?: return emptyList()
        return raw.split(',').mapNotNull { it.toLongOrNull()?.toInt() }
    }

    fun addRecentColor(color: Int) {
        val list = (listOf(color) + getRecentColors().filter { it != color }).take(MAX_RECENT_COLORS)
        getSharedPreferences().edit { putString(RECENT_COLORS, list.joinToString(",") { it.toLong().toString() }) }
    }
}
