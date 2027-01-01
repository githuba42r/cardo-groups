package com.a42r.cardogroups

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat

/**
 * The PACKTALK EDGE photo with the controls for a step marked: a pulsing ring and name on each button or the wheel,
 * an arrow for a wheel roll, and a badge such as "Hold 2 s". The photo sits on a light panel so the dark unit shows
 * up in both light and dark themes.
 */
class GuideDiagramView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private var layout: DeviceLayout? = null
    private var photo: android.graphics.drawable.Drawable? = null
    private val density = resources.displayMetrics.density
    private val teal = ContextCompat.getColor(context, R.color.teal)
    private val panel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE9EFEE.toInt() }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3 * density; color = teal }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * density; color = teal }
    private val chip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF10262A.toInt() }
    private val chipText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); textSize = 12 * density; isFakeBoldText = true; textAlign = Paint.Align.CENTER
    }
    private val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = teal }
    private val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.on_teal); textSize = 15 * density; isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val arrow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = teal }

    private var controls: Set<Control> = emptySet()
    private var badge: String? = null
    private var roll: WheelRoll? = null
    private var pulse = 0f
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1_300
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { pulse = it.animatedValue as Float; invalidate() }
    }

    fun show(action: GuideAction, layout: DeviceLayout) {
        this.layout = layout
        photo = ContextCompat.getDrawable(context, layout.photo)
        controls = action.controls
        badge = action.badge
        roll = action.roll
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRoundRect(0f, 0f, w, h, 16 * density, 16 * density, panel)

        val photo = photo ?: return
        val iw = photo.intrinsicWidth.toFloat()
        val ih = photo.intrinsicHeight.toFloat()
        val scale = minOf(w * 0.84f / iw, h * 0.70f / ih)
        val pw = iw * scale
        val ph = ih * scale
        val left = (w - pw) / 2
        val top = (h - ph) / 2 - 2 * density
        photo.setBounds(left.toInt(), top.toInt(), (left + pw).toInt(), (top + ph).toInt())
        photo.draw(canvas)
        val image = RectF(left, top, left + pw, top + ph)

        controls.forEach { c -> layout?.points?.get(c)?.let { drawControl(canvas, c, it, image) } }
        roll?.let { drawRoll(canvas, it, image) }
        badge?.let { drawBadge(canvas, it) }
    }

    private fun drawControl(canvas: Canvas, control: Control, point: ControlPoint, image: RectF) {
        val cx = image.left + point.x * image.width()
        val cy = image.top + point.y * image.height()
        val r = (if (controls.size > 3) 8 else 13) * density
        fill.color = (teal and 0x00FFFFFF) or 0x55000000
        canvas.drawCircle(cx, cy, r, fill)
        canvas.drawCircle(cx, cy, r, ring)
        val p = pulse
        ring.alpha = ((1f - p) * 200).toInt()
        canvas.drawCircle(cx, cy, r + (if (controls.size > 3) 8 else 16) * density * p, ring)
        ring.alpha = 255

        // A name tag joined to the control by a line, kept inside the panel.
        val tx = (image.left + point.labelX * image.width()).coerceIn(48 * density, width - 48 * density)
        val ty = image.top + point.labelY * image.height()
        val tw = chipText.measureText(control.label) + 16 * density
        val rect = RectF(tx - tw / 2, ty - 11 * density, tx + tw / 2, ty + 11 * density)
        canvas.drawLine(cx, cy, tx, ty, line)
        canvas.drawRoundRect(rect, 11 * density, 11 * density, chip)
        canvas.drawText(control.label, tx, ty + 4 * density, chipText)
    }

    private fun drawRoll(canvas: Canvas, roll: WheelRoll, image: RectF) {
        val wheel = layout?.points?.get(Control.WHEEL) ?: return
        val cx = image.left + wheel.x * image.width()
        val cy = image.top + wheel.y * image.height()
        val dir = if (roll == WheelRoll.LEFT) -1f else 1f
        val slide = 6 * density * pulse * dir
        val path = Path().apply {
            moveTo(cx + dir * 30 * density + slide, cy)
            lineTo(cx + dir * 14 * density + slide, cy - 11 * density)
            lineTo(cx + dir * 14 * density + slide, cy + 11 * density)
            close()
        }
        canvas.drawPath(path, arrow)
    }

    private fun drawBadge(canvas: Canvas, text: String) {
        val tw = badgeText.measureText(text) + 28 * density
        val rect = RectF(12 * density, 12 * density, 12 * density + tw, 12 * density + 34 * density)
        canvas.drawRoundRect(rect, 17 * density, 17 * density, badgeFill)
        canvas.drawText(text, rect.centerX(), rect.centerY() + 5 * density, badgeText)
    }
}
