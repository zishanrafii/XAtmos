package com.atmosx.audio

import android.app.Activity
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.Context
import android.content.SharedPreferences

class MainActivity : Activity() {
    private val bg = Color.rgb(16, 18, 22)
    private val panel = Color.rgb(27, 31, 38)
    private val accent = Color.rgb(99, 215, 255)
    private val muted = Color.rgb(158, 169, 183)
    private lateinit var root: LinearLayout
    private lateinit var routeText: TextView
    private lateinit var trackText: TextView
    private lateinit var playButton: Button
    private lateinit var prefs: SharedPreferences
    private var player: MediaPlayer? = null
    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudness: LoudnessEnhancer? = null
    private var selectedUri: Uri? = null
    private var prepared = false
    private var audioManager: AudioManager? = null
    private var deviceCallback: AudioDeviceCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        prefs = getSharedPreferences("atmosx", Context.MODE_PRIVATE)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        buildUi()
        registerRouteWatcher()
        refreshRoute()
    }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(24))
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "AtmosX"
            textSize = 29f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val version = TextView(this).apply {
            text = "  AUDIO"
            textSize = 10f
            setTextColor(accent)
            letterSpacing = 0.18f
        }
        header.addView(brand)
        header.addView(version)
        root.addView(header)
        root.addView(label("A cleaner, richer listening experience", 13f, muted))
        root.addView(space(20))

        val routeCard = card()
        routeText = label("OUTPUT  •  Detecting audio route…", 12f, accent)
        routeCard.addView(routeText)
        root.addView(routeCard)
        root.addView(space(14))

        val playerCard = card()
        playerCard.addView(label("PLAYER", 11f, accent))
        trackText = label("No audio selected", 16f, Color.WHITE)
        trackText.setPadding(0, dp(10), 0, dp(14))
        playerCard.addView(trackText)
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val choose = button("Choose audio") { openAudioPicker() }
        playButton = button("Play") { togglePlayback() }
        controls.addView(choose, LinearLayout.LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(8) })
        controls.addView(playButton, LinearLayout.LayoutParams(0, dp(48), 1f))
        playerCard.addView(controls)
        root.addView(playerCard)
        root.addView(space(14))

        val presetCard = card()
        presetCard.addView(label("SOUND PRESETS", 11f, accent))
        val presets = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Balanced", "Bass", "Vocal").forEach { name ->
            presets.addView(button(name) { applyPreset(name) },
                LinearLayout.LayoutParams(0, dp(44), 1f).apply { rightMargin = dp(6) })
        }
        presetCard.addView(space(8))
        presetCard.addView(presets)
        root.addView(presetCard)
        root.addView(space(14))

        val eqCard = card()
        eqCard.addView(label("10-BAND EQUALIZER", 11f, accent))
        eqCard.addView(label("Adjust frequencies while audio is playing.", 12f, muted))
        val bands = listOf("60", "120", "230", "400", "1k", "2k", "4k", "8k", "12k", "16k")
        bands.forEachIndexed { index, band ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(label(band, 11f, muted), LinearLayout.LayoutParams(dp(42), dp(40)))
            val seek = SeekBar(this).apply {
                max = 100
                progress = 50
                isEnabled = false
            }
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) setBand(index, value)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
            row.addView(seek, LinearLayout.LayoutParams(0, dp(40), 1f))
            eqCard.addView(row)
            bandBars.add(seek)
        }
        root.addView(eqCard)
        root.addView(space(14))

        val effectsCard = card()
        effectsCard.addView(label("ENHANCEMENTS", 11f, accent))
        addEffectSlider(effectsCard, "Bass strength", 0, 100) { setBass(it) }
        addEffectSlider(effectsCard, "Virtual surround", 0, 100) { setVirtualizer(it) }
        addEffectSlider(effectsCard, "Output level", 0, 100) { setLoudness(it) }
        root.addView(effectsCard)
        root.addView(space(14))

        val note = label(
            "ROOTLESS MODE  •  Effects are applied to audio played inside AtmosX. " +
            "Android does not allow an ordinary app to process every other app’s audio system-wide. " +
            "Available effects depend on the phone’s audio driver.",
            12f, muted
        )
        note.setPadding(dp(4), dp(4), dp(4), dp(12))
        root.addView(note)
    }

    private val bandBars = mutableListOf<SeekBar>()

    private fun addEffectSlider(parent: LinearLayout, title: String, min: Int, max: Int, action: (Int) -> Unit) {
        parent.addView(space(8))
        parent.addView(label(title, 14f, Color.WHITE))
        val seek = SeekBar(this).apply { this.max = max; progress = 0 }
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, value: Int, fromUser: Boolean) { if (fromUser) action(value) }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        parent.addView(seek)
    }

    private fun openAudioPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
        }
        startActivityForResult(intent, 41)
    }

    @Deprecated("Legacy activity result for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 41 && resultCode == RESULT_OK) {
            data?.data?.let { uri ->
                selectedUri = uri
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                trackText.text = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected audio"
                startTrack(uri)
            }
        }
    }

    private fun startTrack(uri: Uri) {
        releaseAudio()
        prepared = false
        player = MediaPlayer().apply {
            setDataSource(this@MainActivity, uri)
            setOnPreparedListener {
                prepared = true
                attachEffects(it.audioSessionId)
                it.start()
                playButton.text = "Pause"
            }
            setOnCompletionListener { playButton.text = "Play" }
            setOnErrorListener { _, _, _ ->
                toast("Could not play this audio file.")
                true
            }
            prepareAsync()
        }
        toast("Loading audio…")
    }

    private fun togglePlayback() {
        val p = player
        if (p == null || !prepared) {
            selectedUri?.let { startTrack(it) } ?: openAudioPicker()
            return
        }
        if (p.isPlaying) {
            p.pause()
            playButton.text = "Play"
        } else {
            p.start()
            playButton.text = "Pause"
        }
    }

    private fun attachEffects(sessionId: Int) {
        try {
            equalizer = Equalizer(0, sessionId).apply { enabled = true }
            bass = BassBoost(0, sessionId).apply { enabled = true }
            virtualizer = Virtualizer(0, sessionId).apply { enabled = true }
            loudness = LoudnessEnhancer(sessionId).apply { enabled = true }
            bandBars.forEachIndexed { index, bar ->
                bar.isEnabled = equalizer != null && index < (equalizer?.numberOfBands ?: 0)
            }
            toast("Audio effects connected")
        } catch (_: Exception) {
            toast("Some effects are unavailable on this device.")
        }
    }

    private fun setBand(index: Int, value: Int) {
        val eq = equalizer ?: return
        try {
            if (index >= eq.numberOfBands) return
            val range = eq.bandLevelRange
            val level = (range[0] + (range[1] - range[0]) * value / 100).toShort()
            eq.setBandLevel(index.toShort(), level)
        } catch (_: Exception) { }
    }

    private fun setBass(value: Int) {
        try { bass?.setStrength((value * 10).toShort()) } catch (_: Exception) { }
    }
    private fun setVirtualizer(value: Int) {
        try { virtualizer?.setStrength((value * 10).toShort()) } catch (_: Exception) { }
    }
    private fun setLoudness(value: Int) {
        try { loudness?.setTargetGain((value * 25).toInt()) } catch (_: Exception) { }
    }

    private fun applyPreset(name: String) {
        val values = when (name) {
            "Bass" -> listOf(75, 72, 65, 55, 50, 48, 50, 53, 55, 55)
            "Vocal" -> listOf(42, 45, 48, 58, 68, 72, 68, 60, 55, 50)
            else -> List(10) { 50 }
        }
        values.forEachIndexed { i, v ->
            if (i < bandBars.size) bandBars[i].progress = v
            setBand(i, v)
        }
        setBass(if (name == "Bass") 38 else 18)
        setVirtualizer(if (name == "Vocal") 12 else 22)
        toast("$name preset selected")
    }

    private fun registerRouteWatcher() {
        deviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refreshRoute()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refreshRoute()
        }
        audioManager?.registerAudioDeviceCallback(deviceCallback, null)
    }

    private fun refreshRoute() {
        val devices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.toList() ?: emptyList()
        val external = devices.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (::routeText.isInitialized) routeText.text =
            if (external) "OUTPUT  •  HEADPHONES / EXTERNAL AUDIO"
            else "OUTPUT  •  PHONE SPEAKER"
    }

    private fun releaseAudio() {
        try { player?.stop() } catch (_: Exception) {}
        player?.release(); player = null
        equalizer?.release(); equalizer = null
        bass?.release(); bass = null
        virtualizer?.release(); virtualizer = null
        loudness?.release(); loudness = null
        prepared = false
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = rounded(panel, 18)
    }
    private fun label(text: String, size: Float, color: Int) = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(color)
    }
    private fun button(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text; isAllCaps = false; textSize = 13f
        setTextColor(Color.WHITE)
        background = rounded(Color.rgb(43, 57, 68), 14)
        setOnClickListener { action() }
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(height))
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        deviceCallback?.let { audioManager?.unregisterAudioDeviceCallback(it) }
        releaseAudio()
        super.onDestroy()
    }
}
