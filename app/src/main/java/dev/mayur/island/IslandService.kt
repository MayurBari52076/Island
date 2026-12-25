package dev.mayur.island

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.content.*
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.text.TextUtils
import android.view.*
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityEvent
import android.widget.*
import androidx.datastore.preferences.core.Preferences
import androidx.dynamicanimation.animation.*
import kotlinx.coroutines.*
import kotlin.math.*

class IslandService : AccessibilityService() {
    private val scope = MainScope()
    private val main = Handler(Looper.getMainLooper())
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private var prefs: Preferences? = null
    private var root: LinearLayout? = null
    private var expanded = false
    private var index = 0
    private var topId: String? = null
    private var current: Live? = null
    private val bg = GradientDrawable().apply { setColor(Color.BLACK) }
    private val lp = LayoutParams(1, 1, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCH_MODAL or
            LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT)
    private var cx = 0
    private var shiftX = 0
    private val width = spring { place() }
    private val height = spring { place() }
    private val collapse = Runnable { expanded = false; render() }
    private val refresh = Runnable { render() }
    private val battery = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val level = getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            val title = if (i.action == Intent.ACTION_BATTERY_LOW) "Low battery" else "Charging"
            Hub.put(Live("battery", Kind.CHARGING, title, "$level%", progress = level, until = System.currentTimeMillis() + 5_000))
        }
    }

    private fun spring(update: () -> Unit): Pair<FloatValueHolder, SpringAnimation> {
        val v = FloatValueHolder()
        val a = SpringAnimation(v)
        a.spring = SpringForce().apply { stiffness = 500f; dampingRatio = 0.75f }
        a.addUpdateListener { _, _, _ -> update() }
        return v to a
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()
    private fun pref(d: Dial) = dp(prefs?.get(d.key) ?: d.default)

    override fun onServiceConnected() {
        registerReceiver(battery, IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED); addAction(Intent.ACTION_BATTERY_LOW) })
        Hub.onChange = { render() }
        scope.launch { store.data.collect { prefs = it; render() } }
    }

    private fun render() {
        val p = prefs ?: return
        main.removeCallbacks(refresh)
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (p[ENABLED] == false || landscape) return remove()
        val all = Hub.active(System.currentTimeMillis())
        all.minOfOrNull { it.until }?.takeIf { it != Long.MAX_VALUE }?.let {
            main.postDelayed(refresh, max(0, it - System.currentTimeMillis()) + 20) }
        // A new top-priority activity takes over from a swiped selection
        if (all.firstOrNull()?.id != topId) { topId = all.firstOrNull()?.id; index = 0 }
        val item = all.getOrNull(index.mod(max(1, all.size)))
        current = item
        if (item == null) expanded = false

        val metrics = wm.currentWindowMetrics
        val cam = metrics.windowInsets.displayCutout?.boundingRectTop?.takeUnless { it.isEmpty }
        cx = cam?.centerX() ?: (metrics.bounds.width() / 2)
        shiftX = pref(X)
        lp.gravity = Gravity.TOP or Gravity.LEFT
        lp.y = (cam?.centerY() ?: dp(20)) - pref(H) / 2 + pref(Y)
        lp.fitInsetsTypes = 0
        lp.layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS

        val view = root ?: create()
        bg.cornerRadius = if (expanded) dp(32).toFloat() else pref(CORNER).toFloat()
        bg.setStroke(if (p[GUIDE] == true) dp(2) else 0, Color.RED)
        view.removeAllViews()
        var w = pref(W)
        var h = pref(H)
        if (item != null && expanded) {
            w = metrics.bounds.width() - dp(24); h = dp(180); fillExpanded(view, item, p[PRIVACY] == true)
        } else if (item != null) {
            w = pref(W) + dp(180); fillCompact(view, item)
        }
        if (ValueAnimator.areAnimatorsEnabled() && width.first.value > 0) {
            width.second.animateToFinalPosition(w.toFloat()); height.second.animateToFinalPosition(h.toFloat())
            view.alpha = 0.3f; view.animate().alpha(1f).setStartDelay(40).setDuration(160).start()
        } else {
            width.second.cancel(); height.second.cancel()
            width.first.value = w.toFloat(); height.first.value = h.toFloat()
        }
        place()
    }

    private fun place() {
        val view = root ?: return
        lp.width = max(1, width.first.value.roundToInt())
        lp.height = max(1, height.first.value.roundToInt())
        lp.x = cx - lp.width / 2 + shiftX
        wm.updateViewLayout(view, lp)
    }

    private fun label(s: String, size: Float = 13f) = TextView(this).apply {
        text = s; textSize = size; setTextColor(Color.WHITE); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
    }

    private fun value(i: Live): View = if (i.since != null) Chronometer(this).apply {
        base = SystemClock.elapsedRealtime() + i.since - System.currentTimeMillis()
        isCountDown = i.countDown; setTextColor(Color.GREEN); textSize = 13f; start()
    } else label(i.progress?.let { "$it%" } ?: when (i.kind) { Kind.MEDIA -> "♫"; else -> "●" })

    private fun fillCompact(v: LinearLayout, i: Live) {
        v.orientation = LinearLayout.HORIZONTAL; v.gravity = Gravity.CENTER_VERTICAL
        v.setPadding(0, 0, 0, 0)
        v.addView(label(i.title).apply { setPadding(dp(10), 0, dp(4), 0) }, LinearLayout.LayoutParams(dp(90), -2))
        v.addView(Space(this), LinearLayout.LayoutParams(pref(W), 1))
        v.addView(FrameLayout(this).apply {
            addView(value(i), FrameLayout.LayoutParams(-2, -2, Gravity.END))
            setPadding(0, 0, dp(12), 0)
        }, LinearLayout.LayoutParams(dp(90), -2))
    }

    private fun fillExpanded(v: LinearLayout, i: Live, private: Boolean) {
        v.orientation = LinearLayout.VERTICAL; v.gravity = Gravity.NO_GRAVITY
        v.setPadding(dp(20), pref(H), dp(20), dp(8))
        v.addView(label(i.title, 17f))
        v.addView(label(if (private && i.kind == Kind.MESSAGE) "Message hidden" else i.text))
        if (i.since != null) v.addView(value(i))
        i.progress?.let { p -> v.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { progress = p }, -1, -2) }
        val row = LinearLayout(this)
        i.actions.forEach { a -> row.addView(Button(this).apply { text = a.label; maxLines = 1; setOnClickListener { a.run() } },
            LinearLayout.LayoutParams(0, -2, 1f)) }
        v.addView(row, -1, -2)
        main.removeCallbacks(collapse); main.postDelayed(collapse, 8_000)
    }

    private fun create(): LinearLayout {
        val view = LinearLayout(this).apply { background = bg; clipToOutline = true }
        val gestures = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onSingleTapUp(e: MotionEvent): Boolean { current?.open?.invoke(); return true }
            override fun onLongPress(e: MotionEvent) {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); expanded = true; render()
            }
            override fun onFling(a: MotionEvent?, b: MotionEvent, vx: Float, vy: Float): Boolean {
                if (abs(vx) > abs(vy)) index += if (vx < 0) 1 else -1 else expanded = vy > 0
                render(); return true
            }
        })
        view.setOnTouchListener { _, e -> gestures.onTouchEvent(e) }
        wm.addView(view, lp); root = view
        return view
    }

    private fun remove() { root?.let { wm.removeView(it) }; root = null }

    override fun onConfigurationChanged(newConfig: Configuration) { render() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() {
        Hub.onChange = {}; runCatching { unregisterReceiver(battery) }
        main.removeCallbacksAndMessages(null); scope.cancel()
        width.second.cancel(); height.second.cancel(); remove(); super.onDestroy()
    }
}
