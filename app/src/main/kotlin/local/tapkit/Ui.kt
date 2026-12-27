package local.tapkit

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.TextView
import kotlin.math.roundToInt

internal val ink = 0xff153935.toInt()
internal val green = 0xff08745f.toInt()
internal val mint = 0xffaef9bb.toInt()
internal val muted = 0xff516b63.toInt()
internal val pale = 0xffe5eee7.toInt()
internal val red = 0xffbc3240.toInt()

internal fun Context.dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

internal fun Context.box(color: Int, radius: Int) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radius).toFloat()
}

internal fun Context.label(value: String, size: Int, color: Int = ink, bold: Boolean = false) =
    TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        typeface = Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
        gravity = Gravity.CENTER_VERTICAL
    }
