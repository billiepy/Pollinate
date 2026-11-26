package org.thoughtcrime.securesms.util

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.LinearLayout
import android.widget.RelativeLayout
import androidx.annotation.ColorInt
import kotlin.math.roundToInt
import network.loki.messenger.R

interface GlowView {
    var mainColor: Int
    var sessionShadowColor: Int
}

object GlowViewUtilities {

    fun animateColorChange(view: GlowView, @ColorInt startColor: Int, @ColorInt endColor: Int) {
        val animation = ValueAnimator.ofObject(ArgbEvaluator(), startColor, endColor)
        animation.duration = 250
        animation.addUpdateListener { animator ->
            val color = animator.animatedValue as Int
            view.mainColor = color
        }
        animation.start()
    }

    fun animateShadowColorChange(
        view: GlowView,
        @ColorInt startColor: Int,
        @ColorInt endColor: Int,
        duration: Long = 250
    ) {
        val animation = ValueAnimator.ofObject(ArgbEvaluator(), startColor, endColor)
        animation.duration = duration
        animation.interpolator = AccelerateDecelerateInterpolator()
        animation.addUpdateListener { animator ->
            val color = animator.animatedValue as Int
            view.sessionShadowColor = color
        }
        animation.start()
    }
}

class PNModeView : LinearLayout, GlowView {
    @ColorInt override var mainColor: Int = 0
        set(newValue) { field = newValue; paint.color = newValue }
    @ColorInt var strokeColor: Int = 0
        set(newValue) { field = newValue; strokePaint.color = newValue }
    @ColorInt override var sessionShadowColor: Int = 0
        set(newValue) { field = newValue; paint.setShadowLayer(toPx(4, resources).toFloat(), 0.0f, 0.0f, newValue) }

    private val paint: Paint by lazy {
        val result = Paint()
        result.style = Paint.Style.FILL
        result.isAntiAlias = true
        result
    }

    private val strokePaint: Paint by lazy {
        val result = Paint()
        result.style = Paint.Style.STROKE
        result.isAntiAlias = true
        result.strokeWidth = toPx(1, resources).toFloat()
        result
    }

    // region Lifecycle
    constructor(context: Context) : super(context) { }
    constructor(context: Context, attrs: AttributeSet) : super(context, attrs) { }
    constructor(context: Context, attrs: AttributeSet, defStyleAttr: Int) : super(context, attrs, defStyleAttr) { }

    init {
        setWillNotDraw(false)
    }
    // endregion

    // region Updating
    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = resources.getDimension(R.dimen.pn_option_corner_radius)
        c.drawRoundRect(0.0f, 0.0f, w, h, r, r, paint)
        c.drawRoundRect(0.0f, 0.0f, w, h, r, r, strokePaint)
        super.onDraw(c)
    }
    // endregion
}

class StartConversationButtonImageView : androidx.appcompat.widget.AppCompatImageView, GlowView {
    @ColorInt override var mainColor: Int = 0
    set(newValue) { field = newValue; paint.color = newValue }
    @ColorInt override var sessionShadowColor: Int = 0
    set(newValue) { field = newValue; paint.setShadowLayer(toPx(6, resources).toFloat(), 0.0f, 0.0f, newValue) }

    private val paint: Paint by lazy {
        val result = Paint()
        result.style = Paint.Style.FILL
        result.isAntiAlias = true
        result
    }

    // region Lifecycle
    constructor(context: Context) : super(context) { }
    constructor(context: Context, attrs: AttributeSet) : super(context, attrs) { }
    constructor(context: Context, attrs: AttributeSet, defStyleAttr: Int) : super(context, attrs, defStyleAttr) { }

    init {
        setWillNotDraw(false)
    }
    // endregion

    // region Updating
    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        c.drawCircle(w / 2, h / 2, w / 2, paint)
        super.onDraw(c)
    }
    // endregion
}

class PathDotView : View, GlowView {
    @ColorInt override var mainColor: Int = 0
        set(newValue) { field = newValue; paint.color = newValue }
    @ColorInt override var sessionShadowColor: Int = 0
        set(newValue) { field = newValue; paint.setShadowLayer(toPx(4, resources).toFloat(), 0.0f, 0.0f, newValue) }

    private val paint: Paint by lazy {
        val result = Paint()
        result.style = Paint.Style.FILL
        result.isAntiAlias = true
        result
    }

    // region Lifecycle
    constructor(context: Context) : super(context) { }
    constructor(context: Context, attrs: AttributeSet) : super(context, attrs) { }
    constructor(context: Context, attrs: AttributeSet, defStyleAttr: Int) : super(context, attrs, defStyleAttr) { }

    init {
        setWillNotDraw(false)
    }
    // endregion

    // region Updating
    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        c.drawCircle(w / 2, h / 2, w / 2, paint)
        super.onDraw(c)
    }
    // endregion
}

class InputBarButtonImageViewContainer : RelativeLayout, GlowView {
    @ColorInt override var mainColor: Int = 0
        set(newValue) { field = newValue; fillPaint.color = newValue }
    @ColorInt var strokeColor: Int = 0
        set(newValue) { field = newValue; strokePaint.color = newValue }
    @ColorInt override var sessionShadowColor: Int = 0 // Unused

    private val fillPaint: Paint by lazy {
        val result = Paint()
        result.style = Paint.Style.FILL
        result.isAntiAlias = true
        result
    }

    private val strokePaint: Paint by lazy {
        val result = Paint()
        result.style = Paint.Style.STROKE
        result.isAntiAlias = true
        result.strokeWidth = 1.0f
        result.alpha = (255 * 0.2f).roundToInt()
        result
    }

    // region Lifecycle
    constructor(context: Context) : super(context) { }
    constructor(context: Context, attrs: AttributeSet) : super(context, attrs) { }
    constructor(context: Context, attrs: AttributeSet, defStyleAttr: Int) : super(context, attrs, defStyleAttr) { }

    init {
        setWillNotDraw(false)
    }
    // endregion

    // region Updating
    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        c.drawCircle(w / 2, h / 2, w / 2, fillPaint)
        if (strokeColor != 0) {
            // Adjust radius to account for stroke width
            c.drawCircle(w / 2, h / 2, w / 2 - strokePaint.strokeWidth / 2, strokePaint)
        }
        super.onDraw(c)
    }
    // endregion
}

class MessageBubbleView : androidx.constraintlayout.widget.ConstraintLayout, GlowView {
    @ColorInt override var mainColor: Int = 0
        set(newValue) { field = newValue; paint.color = newValue }
    @ColorInt override var sessionShadowColor: Int = 0
        set(newValue) {
            field = newValue
            shadowPaint.setShadowLayer(toPx(10, resources).toFloat(), 0.0f, 0.0f, newValue)

            if (numShadowRenders == 0) {
                numShadowRenders = 1
            }

            invalidate()
        }
    var cornerRadius: Float = 0f
    var numShadowRenders: Int = 0
    var isOutgoing: Boolean = false
    var isStartOfCluster: Boolean = true
    var isEndOfCluster: Boolean = true

    private val bubblePath = android.graphics.Path()

    private val paint: Paint by lazy {
        val result = Paint()
        result.style = Paint.Style.FILL
        result.isAntiAlias = true
        result
    }

    private val shadowPaint: Paint by lazy {
        val result = Paint()
        result.style = Paint.Style.FILL
        result.isAntiAlias = true
        result
    }

    // region Lifecycle
    constructor(context: Context) : super(context) { }
    constructor(context: Context, attrs: AttributeSet) : super(context, attrs) { }
    constructor(context: Context, attrs: AttributeSet, defStyleAttr: Int) : super(context, attrs, defStyleAttr) { }

    init {
        setWillNotDraw(false)
    }
    // endregion

    // region Updating
    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val rBase = if (cornerRadius > 0f) cornerRadius else toPx(18, resources).toFloat()
        val tailW = toPx(6, resources).toFloat()
        val bodyLeft = if (isOutgoing) 0f else tailW
        val bodyRight = if (isOutgoing) w - tailW else w
        val bodyW = (bodyRight - bodyLeft).coerceAtLeast(1f)
        val r = rBase.coerceAtMost(minOf(bodyW / 2f, h / 2f))

        bubblePath.reset()

        if (!isEndOfCluster) {
            bubblePath.addRoundRect(bodyLeft, 0f, bodyRight, h, r, r, android.graphics.Path.Direction.CW)
        } else if (isOutgoing) {
            val tailH = toPx(13, resources).toFloat().coerceAtMost(h * 0.55f)
            val bottomJoinX = (bodyRight - r).coerceAtLeast(bodyLeft + r)
            // Start at top-left after corner
            bubblePath.moveTo(bodyLeft + r, 0f)
            // Top edge + top-right corner
            bubblePath.lineTo(bodyRight - r, 0f)
            bubblePath.quadTo(bodyRight, 0f, bodyRight, r)
            // Right edge down to tail start
            bubblePath.lineTo(bodyRight, (h - tailH).coerceAtLeast(r))
            // Outer tail curve sweeping down-right to the tip at (w, h)
            bubblePath.cubicTo(
                bodyRight, h - tailH * 0.42f,
                bodyRight + tailW * 0.18f, h - tailH * 0.10f,
                w, h
            )
            // Inner underside of tail sweeping up-left into flat bottom edge
            bubblePath.cubicTo(
                w - tailW * 0.55f, h,
                bodyRight - tailW * 0.25f, h - tailH * 0.16f,
                bodyRight - tailW * 0.65f, h - tailH * 0.28f
            )
            bubblePath.cubicTo(
                bodyRight - tailW * 0.95f, h - tailH * 0.10f,
                bodyRight - r * 0.65f, h,
                bottomJoinX, h
            )
            // Bottom edge + bottom-left corner + left edge + top-left corner
            bubblePath.lineTo(bodyLeft + r, h)
            bubblePath.quadTo(bodyLeft, h, bodyLeft, h - r)
            bubblePath.lineTo(bodyLeft, r)
            bubblePath.quadTo(bodyLeft, 0f, bodyLeft + r, 0f)
            bubblePath.close()
        } else {
            val tailH = toPx(13, resources).toFloat().coerceAtMost(h * 0.55f)
            val bottomJoinX = (bodyLeft + r).coerceAtMost(bodyRight - r)
            // Start at top-left after corner
            bubblePath.moveTo(bodyLeft + r, 0f)
            // Top edge + top-right corner + right edge + bottom-right corner
            bubblePath.lineTo(bodyRight - r, 0f)
            bubblePath.quadTo(bodyRight, 0f, bodyRight, r)
            bubblePath.lineTo(bodyRight, h - r)
            bubblePath.quadTo(bodyRight, h, bodyRight - r, h)
            // Bottom edge to tail inner join
            bubblePath.lineTo(bottomJoinX, h)
            // Inner underside of tail sweeping to tip at (0, h)
            bubblePath.cubicTo(
                bodyLeft + r * 0.65f, h,
                bodyLeft + tailW * 0.95f, h - tailH * 0.10f,
                bodyLeft + tailW * 0.65f, h - tailH * 0.28f
            )
            bubblePath.cubicTo(
                bodyLeft + tailW * 0.25f, h - tailH * 0.16f,
                tailW * 0.55f, h,
                0f, h
            )
            // Outer tail curve sweeping up to left edge
            bubblePath.cubicTo(
                bodyLeft - tailW * 0.18f, h - tailH * 0.10f,
                bodyLeft, h - tailH * 0.42f,
                bodyLeft, (h - tailH).coerceAtLeast(r)
            )
            // Left edge up to top-left corner
            bubblePath.lineTo(bodyLeft, r)
            bubblePath.quadTo(bodyLeft, 0f, bodyLeft + r, 0f)
            bubblePath.close()
        }

        (0 until numShadowRenders).forEach {
            c.drawPath(bubblePath, shadowPaint)
        }

        c.drawPath(bubblePath, paint)
        super.onDraw(c)
    }
    // endregion
}
