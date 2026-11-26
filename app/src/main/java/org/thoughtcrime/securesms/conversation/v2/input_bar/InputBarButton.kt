package org.thoughtcrime.securesms.conversation.v2.input_bar

import android.animation.PointFEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.PointF
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.widget.ImageView
import android.widget.RelativeLayout
import androidx.annotation.DrawableRes
import network.loki.messenger.R
import org.session.libsession.utilities.getColorFromAttr
import org.thoughtcrime.securesms.util.GlowViewUtilities
import org.thoughtcrime.securesms.util.InputBarButtonImageViewContainer
import org.thoughtcrime.securesms.util.animateSizeChange
import org.thoughtcrime.securesms.util.getAccentColor
import org.thoughtcrime.securesms.util.toPx
import java.util.Date

class InputBarButton : RelativeLayout {
    private val gestureHandler = Handler(Looper.getMainLooper())
    private var isSendButton = false
    private var isMicButton = false
    private var hasOpaqueBackground = false
    private var customSizeDp: Int = 0
    @DrawableRes private var iconID = 0
    private var longPressCallback: Runnable? = null
    private var onDownTimestamp = 0L
    var onPress: (() -> Unit)? = null
    var onMove: ((MotionEvent) -> Unit)? = null
    var onCancel: ((MotionEvent) -> Unit)? = null
    var onUp: ((MotionEvent) -> Unit)? = null
    var onLongPress: (() -> Unit)? = null

    companion object {
        const val animationDuration = 200.toLong()
        const val longPressDurationThreshold = 250L // ms
    }

    private val expandedImageViewPosition by lazy { PointF(0.0f, 0.0f) }
    private val collapsedImageViewPosition by lazy { PointF((expandedSize - collapsedSize) / 2, (expandedSize - collapsedSize) / 2) }

    val expandedSize by lazy {
        if (customSizeDp > 0) toPx(customSizeDp, resources).toFloat()
        else resources.getDimension(R.dimen.input_bar_button_expanded_size)
    }
    val collapsedSize by lazy {
        if (customSizeDp > 0) toPx(customSizeDp, resources).toFloat()
        else resources.getDimension(R.dimen.input_bar_button_collapsed_size)
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)

        setIconTintColour()
    }

    private val imageViewContainer by lazy {
        val result = InputBarButtonImageViewContainer(context)
        val size = collapsedSize.toInt()
        result.layoutParams = LayoutParams(size, size)
        result.setBackgroundResource(R.drawable.input_bar_button_background)
        result.mainColor = when {
            isSendButton -> android.graphics.Color.parseColor("#0A84FF")
            isMicButton -> android.graphics.Color.TRANSPARENT
            hasOpaqueBackground -> android.graphics.Color.parseColor("#1C1C1E")
            else -> android.graphics.Color.parseColor("#26252A")
        }
        if (hasOpaqueBackground || (!isSendButton && !isMicButton)) {
            result.strokeColor = android.graphics.Color.parseColor("#38383A")
        }
        result
    }

    private val imageView by lazy {
        val result = ImageView(context)
        val iconDp = if (customSizeDp in 1..36) 18 else 20
        val size = toPx(iconDp, resources)
        result.layoutParams = LayoutParams(size, size)
        result.scaleType = ImageView.ScaleType.CENTER_INSIDE
        result.setImageResource(iconID)
        result
    }

    constructor(context: Context) : super(context) { throw IllegalAccessException("Use InputBarButton(context:iconID:) instead.") }
    constructor(context: Context, attrs: AttributeSet) : super(context, attrs) { throw IllegalAccessException("Use InputBarButton(context:iconID:) instead.") }
    constructor(context: Context, attrs: AttributeSet, defStyleAttr: Int) : super(context, attrs, defStyleAttr) { throw IllegalAccessException("Use InputBarButton(context:iconID:) instead.") }

    constructor(context: Context,
                @DrawableRes iconID: Int,
                isSendButton: Boolean = false,
                hasOpaqueBackground: Boolean = false,
                isMicButton: Boolean = false,
                sizeDp: Int = 0
    ) : super(context) {
        this.isSendButton = isSendButton
        this.isMicButton = isMicButton
        this.iconID = iconID
        this.hasOpaqueBackground = hasOpaqueBackground
        this.customSizeDp = sizeDp
        val size = expandedSize.toInt()
        val layoutParams = LayoutParams(size, size)
        this.layoutParams = layoutParams
        addView(imageViewContainer)
        imageViewContainer.x = collapsedImageViewPosition.x
        imageViewContainer.y = collapsedImageViewPosition.y
        imageViewContainer.addView(imageView)
        val imageViewLayoutParams = imageView.layoutParams as LayoutParams
        imageViewLayoutParams.addRule(RelativeLayout.CENTER_IN_PARENT)
        imageView.layoutParams = imageViewLayoutParams
        gravity = Gravity.TOP or Gravity.LEFT // Intentionally not Gravity.START
        isHapticFeedbackEnabled = true
        this.isEnabled = isSendButton // Only enable the send button by default
    }

    fun getIconID() = iconID

    fun expand() {
        val backgroundFromColor = when {
            isSendButton -> android.graphics.Color.parseColor("#0A84FF")
            isMicButton -> android.graphics.Color.TRANSPARENT
            else -> android.graphics.Color.parseColor("#26252A")
        }
        val backgroundToColor = when {
            isSendButton -> android.graphics.Color.parseColor("#0070F3")
            isMicButton -> android.graphics.Color.parseColor("#2C2C2E")
            else -> android.graphics.Color.parseColor("#3A3A3C")
        }
        GlowViewUtilities.animateColorChange(imageViewContainer, backgroundFromColor, backgroundToColor)
        if (customSizeDp == 0) {
            imageViewContainer.animateSizeChange(R.dimen.input_bar_button_collapsed_size, R.dimen.input_bar_button_expanded_size, animationDuration)
            animateImageViewContainerPositionChange(collapsedImageViewPosition, expandedImageViewPosition)
        }
    }

    fun collapse() {
        val backgroundFromColor = when {
            isSendButton -> android.graphics.Color.parseColor("#0070F3")
            isMicButton -> android.graphics.Color.parseColor("#2C2C2E")
            else -> android.graphics.Color.parseColor("#3A3A3C")
        }
        val backgroundToColor = when {
            isSendButton -> android.graphics.Color.parseColor("#0A84FF")
            isMicButton -> android.graphics.Color.TRANSPARENT
            else -> android.graphics.Color.parseColor("#26252A")
        }
        GlowViewUtilities.animateColorChange(imageViewContainer, backgroundFromColor, backgroundToColor)
        if (customSizeDp == 0) {
            imageViewContainer.animateSizeChange(R.dimen.input_bar_button_expanded_size, R.dimen.input_bar_button_collapsed_size, animationDuration)
            animateImageViewContainerPositionChange(expandedImageViewPosition, collapsedImageViewPosition)
        }
    }

    private fun animateImageViewContainerPositionChange(startPosition: PointF, endPosition: PointF) {
        val animation = ValueAnimator.ofObject(PointFEvaluator(), startPosition, endPosition)
        animation.duration = animationDuration
        animation.addUpdateListener { animator ->
            val point = animator.animatedValue as PointF
            imageViewContainer.x = point.x
            imageViewContainer.y = point.y
        }
        animation.start()
    }

    // Tint the button icon the appropriate colour for the user's theme
    private fun setIconTintColour() {
        val color = when {
            !isEnabled -> android.graphics.Color.parseColor("#48484A")
            isSendButton -> android.graphics.Color.WHITE
            isMicButton -> android.graphics.Color.parseColor("#8E8E93")
            else -> android.graphics.Color.parseColor("#E5E5EA")
        }
        imageView.imageTintList = ColorStateList.valueOf(color)
    }


    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Ensure disabled buttons don't respond to events.
        // Caution: We MUST return false here to propagate the event through to any other
        // clickable elements such as avatar icons or media elements we might want to click on.
        if (!this.isEnabled) return false

        when (event.action) {
            MotionEvent.ACTION_DOWN -> onDown(event)
            MotionEvent.ACTION_MOVE -> onMove(event)
            MotionEvent.ACTION_UP -> onUp(event)
            MotionEvent.ACTION_CANCEL -> onCancel(event)
        }
        return true
    }

    private fun onDown(event: MotionEvent) {
        expand()
        performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)

        longPressCallback?.let { gestureHandler.removeCallbacks(it) }
        val newLongPressCallback = Runnable { onLongPress?.invoke() }
        this.longPressCallback = newLongPressCallback
        gestureHandler.postDelayed(newLongPressCallback, longPressDurationThreshold)
        onDownTimestamp = Date().time
    }

    private fun onMove(event: MotionEvent) {
        onMove?.invoke(event)
    }

    private fun onCancel(event: MotionEvent) {
        onCancel?.invoke(event)
        collapse()
        longPressCallback?.let { gestureHandler.removeCallbacks(it) }
    }

    private fun onUp(event: MotionEvent) {
        onUp?.invoke(event)
        collapse()
        if ((Date().time - onDownTimestamp) < longPressDurationThreshold) {
            longPressCallback?.let { gestureHandler.removeCallbacks(it) }
            onPress?.invoke()
        }
    }
}