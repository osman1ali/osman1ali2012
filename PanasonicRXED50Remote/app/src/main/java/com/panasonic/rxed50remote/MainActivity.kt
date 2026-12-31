package com.panasonic.rxed50remote

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.tabs.TabLayout
import com.panasonic.rxed50remote.ir.ButtonCategory
import com.panasonic.rxed50remote.ir.IrTransmitter
import com.panasonic.rxed50remote.ir.KaseikyoProtocol
import com.panasonic.rxed50remote.ir.RemoteButton
import com.panasonic.rxed50remote.ir.RxEd50Catalog
import com.panasonic.rxed50remote.ir.TransmitMode

class MainActivity : AppCompatActivity() {

    private lateinit var transmitter: IrTransmitter
    private var currentMode: TransmitMode = TransmitMode.PREVIEW_ONLY

    private lateinit var tvStatusBadge: TextView
    private lateinit var tvHardwareNotice: TextView
    private lateinit var tvTelemetryTitle: TextView
    private lateinit var tvTelemetryDetail: TextView
    private lateinit var pageContainer: LinearLayout

    private var activeTabIndex = 0
    private var finderDevice = 0xA0
    private var finderSubdevice = 0x00
    private var finderCommand = 0x3D

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        transmitter = IrTransmitter(this)
        currentMode = if (transmitter.hasBuiltInIr) {
            TransmitMode.BUILTIN_IR
        } else {
            TransmitMode.AUDIO_IR_STEREO
        }

        setContentView(buildRootView())
        renderActiveTab()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun color(resId: Int): Int = ContextCompat.getColor(this, resId)

    private fun cardBackground(fillRes: Int = R.color.surface_card, strokeRes: Int = R.color.stroke_subtle, radiusDp: Int = 16): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color(fillRes))
            setStroke(dp(1), color(strokeRes))
            cornerRadius = dp(radiusDp).toFloat()
        }
    }

    private fun buildRootView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(color(R.color.bg_dark))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }

        // Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(10))
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = "Panasonic RX-ED50"
            setTextColor(color(R.color.text_primary))
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
        })
        titleCol.addView(TextView(this).apply {
            text = "ريموت الكاسيت والراديو والأسطوانات • ${Build.MODEL}"
            setTextColor(color(R.color.text_secondary))
            textSize = 12f
        })
        header.addView(titleCol)

        tvStatusBadge = TextView(this).apply {
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }
        updateStatusBadge()
        header.addView(tvStatusBadge)
        root.addView(header)

        // Hardware Notice + Mode Selector Card
        val hwCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBackground()
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        tvHardwareNotice = TextView(this).apply {
            textSize = 12f
            setTextColor(if (transmitter.hasBuiltInIr) color(R.color.accent_green) else color(R.color.accent_amber))
            text = if (transmitter.hasBuiltInIr) {
                "✓ الهاتف يدعم IR داخلي (${transmitter.getSupportedFrequenciesSummary()}) — جاهز للتشغيل المباشر."
            } else {
                "تنبيه لـ ${Build.MODEL}: الهاتف لا يحتوي على مرسل IR داخلي، والكاميرا/الفلاش لا يمكنهما إرسال IR.\n" +
                    "للتشغيل الفعلي: وصّل قطعة IR LED بمنفذ USB-C (محول صوت 3.5mm) واختر «محول صوت 2-LED»."
            }
        }
        hwCard.addView(tvHardwareNotice)

        val chipGroup = ChipGroup(this).apply {
            isSingleSelection = true
            isSelectionRequired = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }

        val modes = listOf(
            TransmitMode.BUILTIN_IR to "IR داخلي",
            TransmitMode.AUDIO_IR_STEREO to "محول صوت 2-LED",
            TransmitMode.AUDIO_IR_MONO to "محول صوت 1-LED",
            TransmitMode.PREVIEW_ONLY to "معاينة فقط"
        )
        modes.forEach { (mode, label) ->
            val chip = Chip(this).apply {
                text = label
                isCheckable = true
                isChecked = (mode == currentMode)
                textSize = 11.5f
                setTextColor(color(R.color.text_primary))
                chipBackgroundColor = ColorStateList.valueOf(color(R.color.surface_elevated))
                chipStrokeColor = ColorStateList.valueOf(color(R.color.stroke_subtle))
                chipStrokeWidth = dp(1).toFloat()
                setOnClickListener {
                    currentMode = mode
                    updateStatusBadge()
                }
            }
            chipGroup.addView(chip)
        }
        hwCard.addView(chipGroup)

        val helperRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        helperRow.addView(makeActionButton("رفع الصوت 100%", null, R.color.surface_elevated) {
            val ok = transmitter.maximizeMediaVolume()
            tvTelemetryTitle.text = if (ok) {
                "✓ تم رفع صوت الوسائط إلى 100% لتشغيل قطعة IR"
            } else {
                "⚠ تعذر تعديل الصوت تلقائياً — ارفعه يدوياً إلى 100%"
            }
        })
        helperRow.addView(makeActionButton("دليل توصيل IR", null, R.color.accent_cyan) {
            showWiringGuideDialog()
        })
        hwCard.addView(helperRow)

        root.addView(hwCard)

        // Tabs
        val tabs = TabLayout(this).apply {
            setBackgroundColor(color(R.color.surface_card))
            setTabTextColors(color(R.color.text_secondary), color(R.color.accent_cyan))
            setSelectedTabIndicatorColor(color(R.color.accent_cyan))
            addTab(newTab().setText("الرئيسي والراديو"))
            addTab(newTab().setText("الكاسيت و CD"))
            addTab(newTab().setText("كاشف الأكواد"))
            addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
                override fun onTabSelected(tab: TabLayout.Tab) {
                    activeTabIndex = tab.position
                    renderActiveTab()
                }
                override fun onTabUnselected(tab: TabLayout.Tab) {}
                override fun onTabReselected(tab: TabLayout.Tab) {}
            })
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        root.addView(tabs)

        // Scrollable Body
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isVerticalScrollBarEnabled = false
        }
        pageContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        scroll.addView(pageContainer)
        root.addView(scroll)

        // Bottom Live Telemetry Bar
        val telemetryBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBackground(R.color.surface_elevated, R.color.accent_cyan, 12)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        tvTelemetryTitle = TextView(this).apply {
            text = "جاهز — اضغط على أي زر لإرسال إشارة Kaseikyo (36.7 kHz)"
            setTextColor(color(R.color.accent_cyan))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
        }
        tvTelemetryDetail = TextView(this).apply {
            text = "البروتوكول: Panasonic Kaseikyo 48-bit • الجهاز: 0xA0"
            setTextColor(color(R.color.text_secondary))
            textSize = 11f
        }
        telemetryBar.addView(tvTelemetryTitle)
        telemetryBar.addView(tvTelemetryDetail)
        root.addView(telemetryBar)

        return root
    }

    private fun updateStatusBadge() {
        val (text, bgColor) = when (currentMode) {
            TransmitMode.BUILTIN_IR -> if (transmitter.hasBuiltInIr) "IR متصل" to R.color.accent_green else "لا يوجد IR" to R.color.accent_red
            TransmitMode.AUDIO_IR_STEREO -> "Audio 2-LED" to R.color.accent_cyan
            TransmitMode.AUDIO_IR_MONO -> "Audio 1-LED" to R.color.accent_cyan
            TransmitMode.PREVIEW_ONLY -> "معاينة" to R.color.accent_amber
        }
        tvStatusBadge.text = text
        tvStatusBadge.setTextColor(color(R.color.bg_dark))
        tvStatusBadge.background = GradientDrawable().apply {
            setColor(color(bgColor))
            cornerRadius = dp(12).toFloat()
        }
    }

    private fun renderActiveTab() {
        pageContainer.removeAllViews()
        when (activeTabIndex) {
            0 -> renderMainAndRadioTab()
            1 -> renderTapeAndCdTab()
            2 -> renderCodeFinderTab()
        }
    }

    private fun renderMainAndRadioTab() {
        // Power + System row
        addSectionCard("التشغيل والنظام") {
            addButtonRow(
                listOf("power", "mute", "display"),
                accentMap = mapOf("power" to R.color.accent_red)
            )
            addButtonRow(listOf("sleep", "timer_fader"))
        }

        // Volume & Sound
        addSectionCard("الصوت والمعادل") {
            addButtonRow(
                listOf("vol_dn", "vol_up"),
                accentMap = mapOf("vol_up" to R.color.accent_cyan, "vol_dn" to R.color.accent_cyan)
            )
            addButtonRow(listOf("eq", "virtualizer"))
        }

        // Sources
        addSectionCard("اختيار المصدر (Source)") {
            addButtonRow(listOf("src_tuner", "src_cd", "src_aux"))
            addButtonRow(listOf("src_deck1", "src_deck2"))
        }

        // Radio / Tuner
        addSectionCard("الراديو (Tuner FM / AM)") {
            addButtonRow(listOf("tune_dn", "tune_up"))
            addButtonRow(listOf("band", "fm_mode", "program_mem"))
        }
    }

    private fun renderTapeAndCdTab() {
        // Cassette Deck
        addSectionCard("الكاسيت (Cassette Deck)") {
            addButtonRow(
                listOf("tape_rew", "tape_play", "tape_ff"),
                accentMap = mapOf("tape_play" to R.color.accent_green)
            )
            addButtonRow(
                listOf("tape_stop", "tape_rev_mode", "tape_c_reset"),
                accentMap = mapOf("tape_stop" to R.color.accent_red)
            )
        }

        // CD Player
        addSectionCard("مشغل الأسطوانات (CD)") {
            addButtonRow(
                listOf("cd_prev", "cd_play", "cd_next"),
                accentMap = mapOf("cd_play" to R.color.accent_green)
            )
            addButtonRow(
                listOf("cd_stop", "cd_play_mode"),
                accentMap = mapOf("cd_stop" to R.color.accent_red)
            )
        }

        // Number Pad
        addSectionCard("الأرقام (محطات الراديو / مقاطع CD)") {
            addButtonRow(listOf("num_1", "num_2", "num_3"))
            addButtonRow(listOf("num_4", "num_5", "num_6"))
            addButtonRow(listOf("num_7", "num_8", "num_9"))
            addButtonRow(listOf("num_0", "num_10plus"))
        }
    }

    private fun renderCodeFinderTab() {
        addSectionCard("كاشف الأكواد (Signal Tester)") {
            addView(TextView(this@MainActivity).apply {
                text = "إذا احتجت تجربة كود بديل لأي زر، اختر الزر ثم جرّب الأوامر (0x00–0xFF) واضغط حفظ عند استجابة الكاسيت."
                setTextColor(color(R.color.text_secondary))
                textSize = 12f
                setPadding(dp(4), 0, dp(4), dp(8))
            })
        }

        val finderCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBackground()
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }

        val spinner = Spinner(this).apply {
            val labels = RxEd50Catalog.buttons.map { "${it.label} — ${it.labelAr}" }
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, labels)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        finderCard.addView(spinner)

        val tvCodeReadout = TextView(this).apply {
            setTextColor(color(R.color.accent_cyan))
            textSize = 13f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(10))
        }

        fun refreshReadout() {
            val hex = KaseikyoProtocol.formatHex(finderDevice, finderSubdevice, finderCommand)
            tvCodeReadout.text = "Dev: 0x%02X | Sub: 0x%02X | Cmd: 0x%02X\nFrame: %s".format(
                finderDevice, finderSubdevice, finderCommand, hex
            )
        }
        refreshReadout()
        finderCard.addView(tvCodeReadout)

        // Subdevice switcher
        val subRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        subRow.addView(makeActionButton("Sub -", null, R.color.surface_elevated) {
            finderSubdevice = (finderSubdevice - 1) and 0x0F
            refreshReadout()
        })
        subRow.addView(makeActionButton("Sub +", null, R.color.surface_elevated) {
            finderSubdevice = (finderSubdevice + 1) and 0x0F
            refreshReadout()
        })
        finderCard.addView(subRow)

        // Command sweep row
        val cmdRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        cmdRow.addView(makeActionButton("◀ الأمر -", null, R.color.surface_elevated) {
            finderCommand = (finderCommand - 1) and 0xFF
            refreshReadout()
            sendRawCode("اختبار 0x%02X".format(finderCommand), finderDevice, finderSubdevice, finderCommand)
        })
        cmdRow.addView(makeActionButton("إرسال الاختبار", null, R.color.accent_cyan) {
            sendRawCode("اختبار 0x%02X".format(finderCommand), finderDevice, finderSubdevice, finderCommand)
        })
        cmdRow.addView(makeActionButton("الأمر + ▶", null, R.color.surface_elevated) {
            finderCommand = (finderCommand + 1) and 0xFF
            refreshReadout()
            sendRawCode("اختبار 0x%02X".format(finderCommand), finderDevice, finderSubdevice, finderCommand)
        })
        finderCard.addView(cmdRow)

        // Save override button
        val saveRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        saveRow.addView(makeActionButton("حفظ الكود للزر المختار", null, R.color.accent_green) {
            val selectedBtn = RxEd50Catalog.buttons[spinner.selectedItemPosition]
            RxEd50Catalog.saveOverride(this, selectedBtn.id, finderDevice, finderSubdevice, finderCommand)
            tvTelemetryTitle.text = "✓ تم حفظ الكود للزر: ${selectedBtn.label}"
            tvTelemetryDetail.text = "Dev 0x%02X / Sub 0x%02X / Cmd 0x%02X".format(
                finderDevice, finderSubdevice, finderCommand
            )
        })
        finderCard.addView(saveRow)

        pageContainer.addView(finderCard)
    }

    private fun addSectionCard(title: String, builder: LinearLayout.() -> Unit) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBackground()
            setPadding(dp(10), dp(10), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        card.addView(TextView(this).apply {
            text = title
            setTextColor(color(R.color.text_secondary))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(4), 0, dp(4), dp(8))
        })
        card.builder()
        pageContainer.addView(card)
    }

    private fun LinearLayout.addButtonRow(
        buttonIds: List<String>,
        accentMap: Map<String, Int> = emptyMap()
    ) {
        val row = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        buttonIds.forEach { id ->
            val btnData = RxEd50Catalog.buttons.first { it.id == id }
            val tintRes = accentMap[id] ?: R.color.surface_elevated
            row.addView(makeActionButton(btnData.label, btnData.labelAr, tintRes) {
                sendRemoteButton(btnData)
            })
        }
        addView(row)
    }

    private fun makeActionButton(
        title: String,
        subtitle: String?,
        bgRes: Int,
        onClick: (View) -> Unit
    ): MaterialButton {
        val isDarkText = bgRes == R.color.accent_cyan || bgRes == R.color.accent_green || bgRes == R.color.accent_amber
        val display = if (subtitle != null && subtitle != title) "$title\n$subtitle" else title
        return MaterialButton(this).apply {
            text = display
            isAllCaps = false
            textSize = if (subtitle != null) 11.5f else 13f
            setTextColor(color(if (isDarkText) R.color.bg_dark else R.color.text_primary))
            backgroundTintList = ColorStateList.valueOf(color(bgRes))
            strokeColor = ColorStateList.valueOf(color(R.color.stroke_subtle))
            strokeWidth = dp(1)
            cornerRadius = dp(12)
            minHeight = dp(52)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            }
            setOnClickListener { view ->
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick(view)
            }
        }
    }

    private fun sendRemoteButton(button: RemoteButton) {
        val code = RxEd50Catalog.getCode(this, button)
        sendRawCode("${button.label} (${button.labelAr})", code.device, code.subdevice, code.command)
    }

    private fun sendRawCode(label: String, device: Int, subdevice: Int, command: Int) {
        val pattern = KaseikyoProtocol.encodeMicros(device, subdevice, command)
        val hex = KaseikyoProtocol.formatHex(device, subdevice, command)
        val result = transmitter.transmit(
            mode = currentMode,
            carrierHz = KaseikyoProtocol.CARRIER_FREQUENCY_HZ,
            patternMicros = pattern
        )
        tvTelemetryTitle.text = "${if (result.success) "✓" else "⚠"} $label — ${result.message}"
        tvTelemetryDetail.text = "Kaseikyo 48-bit: [$hex] • ${KaseikyoProtocol.CARRIER_FREQUENCY_HZ / 1000.0} kHz"
    }

    private fun showWiringGuideDialog() {
        val message = """
            بما أن هاتف OnePlus 11 لا يحتوي على مرسل IR داخلي (والكاميرا أو الفلاش لا يمكنهما إرسال إشارات IR)، يمكنك تشغيل كاسيت Panasonic RX-ED50 بسهولة بإحدى طريقتين:

            1) استخدام قطعة 3.5mm Audio-IR جاهزة:
            • وصّل محول (USB-C إلى 3.5mm) في الهاتف.
            • وصّل قطعة الـ IR في منفذ 3.5mm.
            • اختر وضع «محول صوت 2-LED» واضغط «رفع الصوت 100%».
            • وجّه القطعة نحو حساس الكاسيت من مسافة قريبة.

            2) صنع قطعة IR يدوياً بـ 2 LED (من أي ريموت قديم):
            • أحضر 2 دايود أشعة تحت حمراء (IR LED 940nm).
            • وصّلهما معاً عكسياً على التوازي: موجب الأول مع سالب الثاني، وسالب الأول مع موجب الثاني.
            • وصّل أحد الطرفين بسلك Left (L) والطرف الآخر بسلك Right (R) في جاك 3.5mm (بدون استخدام الأرضي GND).
            • وصّل الجاك بمحول USB-C إلى 3.5mm واختر «محول صوت 2-LED» وارفع الصوت 100%.

            ملاحظة: إذا كنت تستخدم هاتفاً آخر يدعم IR داخلي (مثل OnePlus 11R أو 12)، اختر «IR داخلي» مباشرة.
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("دليل توصيل IR لهاتف OnePlus 11")
            .setMessage(message)
            .setPositiveButton("فهمت", null)
            .show()
    }
}
