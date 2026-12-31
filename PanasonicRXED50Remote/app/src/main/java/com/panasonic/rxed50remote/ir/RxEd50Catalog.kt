package com.panasonic.rxed50remote.ir

import android.content.Context
import org.json.JSONObject

enum class ButtonCategory(val titleAr: String) {
    POWER_AUDIO("الطاقة والصوت"),
    SOURCES("المصادر"),
    TAPE("الكاسيت (Deck)"),
    RADIO("الراديو (Tuner)"),
    CD("الأسطوانات (CD)"),
    NUMBERS("الأرقام والمحطات")
}

data class RemoteButton(
    val id: String,
    val label: String,
    val labelAr: String,
    val category: ButtonCategory,
    val defaultDevice: Int,
    val defaultSubdevice: Int,
    val defaultCommand: Int
)

/**
 * Panasonic RX-ED50 (EUR644864 / EUR644861) full remote button map.
 * Uses Panasonic Kaseikyo 48-bit Audio device (0xA0 / 160) with user-customizable
 * overrides so any button can be fine-tuned via the built-in Code Finder.
 */
object RxEd50Catalog {

    private const val PREFS_NAME = "rx_ed50_ir_overrides"
    private const val KEY_OVERRIDES = "overrides_json"

    val buttons: List<RemoteButton> = listOf(
        // Power & Audio
        RemoteButton("power", "POWER", "تشغيل / إيقاف", ButtonCategory.POWER_AUDIO, 0xA0, 0x00, 0x3D),
        RemoteButton("vol_up", "VOL +", "رفع الصوت +", ButtonCategory.POWER_AUDIO, 0xA0, 0x00, 0x20),
        RemoteButton("vol_dn", "VOL -", "خفض الصوت -", ButtonCategory.POWER_AUDIO, 0xA0, 0x00, 0x21),
        RemoteButton("mute", "MUTING", "كتم الصوت", ButtonCategory.POWER_AUDIO, 0xA0, 0x00, 0x32),
        RemoteButton("eq", "EQ", "المعادل (EQ)", ButtonCategory.POWER_AUDIO, 0xA0, 0x00, 0x62),
        RemoteButton("virtualizer", "S.VIRTUALIZER", "الصوت المحيطي", ButtonCategory.POWER_AUDIO, 0xA0, 0x00, 0x65),
        RemoteButton("display", "DISPLAY", "الشاشة", ButtonCategory.POWER_AUDIO, 0xA0, 0x00, 0x55),
        RemoteButton("sleep", "SLEEP", "مؤقت النوم", ButtonCategory.POWER_AUDIO, 0xA0, 0x00, 0xEB),
        RemoteButton("timer_fader", "TIMER FADER", "المؤقت", ButtonCategory.POWER_AUDIO, 0xA0, 0x00, 0xEC),

        // Sources
        RemoteButton("src_tuner", "TUNER", "الراديو", ButtonCategory.SOURCES, 0xA0, 0x00, 0x92),
        RemoteButton("src_cd", "CD", "الأسطوانة CD", ButtonCategory.SOURCES, 0xA0, 0x00, 0x94),
        RemoteButton("src_deck1", "DECK 1", "كاسيت 1", ButtonCategory.SOURCES, 0xA0, 0x00, 0x96),
        RemoteButton("src_deck2", "DECK 2", "كاسيت 2", ButtonCategory.SOURCES, 0xA0, 0x00, 0x97),
        RemoteButton("src_aux", "AUX", "مدخل AUX", ButtonCategory.SOURCES, 0xA0, 0x00, 0x9A),

        // Cassette / Tape
        RemoteButton("tape_play", "PLAY ▶", "تشغيل الكاسيت", ButtonCategory.TAPE, 0xA0, 0x00, 0x0A),
        RemoteButton("tape_stop", "STOP ■", "إيقاف الكاسيت", ButtonCategory.TAPE, 0xA0, 0x00, 0x00),
        RemoteButton("tape_rew", "REW ◀◀", "ترجيع", ButtonCategory.TAPE, 0xA0, 0x00, 0x02),
        RemoteButton("tape_ff", "FF ▶▶", "تقديم", ButtonCategory.TAPE, 0xA0, 0x00, 0x03),
        RemoteButton("tape_rev_mode", "REV MODE", "اتجاه الشريط", ButtonCategory.TAPE, 0xA0, 0x00, 0x0E),
        RemoteButton("tape_c_reset", "C-RESET", "تصفير العداد", ButtonCategory.TAPE, 0xA0, 0x00, 0x0F),

        // Radio / Tuner
        RemoteButton("tune_dn", "◀ TUNE -", "توليف لأسفل", ButtonCategory.RADIO, 0xA0, 0x04, 0x35),
        RemoteButton("tune_up", "TUNE + ▶", "توليف لأعلى", ButtonCategory.RADIO, 0xA0, 0x04, 0x34),
        RemoteButton("fm_mode", "FM MODE / BP", "وضع FM", ButtonCategory.RADIO, 0xA0, 0x04, 0x38),
        RemoteButton("program_mem", "PROGRAM / MEM", "حفظ محطة", ButtonCategory.RADIO, 0xA0, 0x04, 0x82),
        RemoteButton("band", "FM / AM", "تغيير الموجة", ButtonCategory.RADIO, 0xA0, 0x04, 0x92),

        // CD Player
        RemoteButton("cd_play", "CD ▶/❚❚", "تشغيل/إيقاف مؤقت", ButtonCategory.CD, 0xA0, 0x0A, 0x0A),
        RemoteButton("cd_stop", "CD ■/CLEAR", "إيقاف / مسح", ButtonCategory.CD, 0xA0, 0x0A, 0x00),
        RemoteButton("cd_prev", "◀◀ SKIP", "المقطع السابق", ButtonCategory.CD, 0xA0, 0x0A, 0x4A),
        RemoteButton("cd_next", "SKIP ▶▶", "المقطع التالي", ButtonCategory.CD, 0xA0, 0x0A, 0x49),
        RemoteButton("cd_play_mode", "PLAY MODE", "وضع التكرار", ButtonCategory.CD, 0xA0, 0x0A, 0x45),

        // Numbers
        RemoteButton("num_1", "1", "1", ButtonCategory.NUMBERS, 0xA0, 0x00, 0x10),
        RemoteButton("num_2", "2", "2", ButtonCategory.NUMBERS, 0xA0, 0x00, 0x11),
        RemoteButton("num_3", "3", "3", ButtonCategory.NUMBERS, 0xA0, 0x00, 0x12),
        RemoteButton("num_4", "4", "4", ButtonCategory.NUMBERS, 0xA0, 0x00, 0x13),
        RemoteButton("num_5", "5", "5", ButtonCategory.NUMBERS, 0xA0, 0x00, 0x14),
        RemoteButton("num_6", "6", "6", ButtonCategory.NUMBERS, 0xA0, 0x00, 0x15),
        RemoteButton("num_7", "7", "7", ButtonCategory.NUMBERS, 0xA0, 0x00, 0x16),
        RemoteButton("num_8", "8", "8", ButtonCategory.NUMBERS, 0xA0, 0x00, 0x17),
        RemoteButton("num_9", "9", "9", ButtonCategory.NUMBERS, 0xA0, 0x00, 0x18),
        RemoteButton("num_0", "0 / 10", "0 / 10", ButtonCategory.NUMBERS, 0xA0, 0x00, 0x19),
        RemoteButton("num_10plus", "≥ 10", "أكبر من 10", ButtonCategory.NUMBERS, 0xA0, 0x00, 0x84)
    )

    data class CodeTriple(val device: Int, val subdevice: Int, val command: Int)

    fun getCode(context: Context, button: RemoteButton): CodeTriple {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_OVERRIDES, null) ?: return CodeTriple(
            button.defaultDevice,
            button.defaultSubdevice,
            button.defaultCommand
        )
        return try {
            val root = JSONObject(raw)
            val obj = root.optJSONObject(button.id) ?: return CodeTriple(
                button.defaultDevice,
                button.defaultSubdevice,
                button.defaultCommand
            )
            CodeTriple(
                obj.optInt("device", button.defaultDevice),
                obj.optInt("subdevice", button.defaultSubdevice),
                obj.optInt("command", button.defaultCommand)
            )
        } catch (_: Exception) {
            CodeTriple(button.defaultDevice, button.defaultSubdevice, button.defaultCommand)
        }
    }

    fun saveOverride(context: Context, buttonId: String, device: Int, subdevice: Int, command: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val root = try {
            JSONObject(prefs.getString(KEY_OVERRIDES, "{}") ?: "{}")
        } catch (_: Exception) {
            JSONObject()
        }
        val obj = JSONObject().apply {
            put("device", device and 0xFF)
            put("subdevice", subdevice and 0x0F)
            put("command", command and 0xFF)
        }
        root.put(buttonId, obj)
        prefs.edit().putString(KEY_OVERRIDES, root.toString()).apply()
    }
}
