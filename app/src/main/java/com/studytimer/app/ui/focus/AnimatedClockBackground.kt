package com.studytimer.app.ui.focus

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Movie
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.ImageView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.withScale
import androidx.core.graphics.withTranslation
import com.studytimer.app.data.os.ClockAnimation

@Composable
internal fun AnimatedClockBackground(animation: ClockAnimation, modifier: Modifier) {
    when (animation) {
        is ClockAnimation.Drawable -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            AndroidView(
                modifier = modifier,
                factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
                update = { it.setImageDrawable(animation.image) },
            )
            DisposableEffect(animation) {
                animation.image.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                animation.image.start()
                onDispose { animation.image.stop() }
            }
        }
        is ClockAnimation.Legacy -> AndroidView(
            modifier = modifier,
            factory = { LegacyGifView(it, animation.movie) },
        )
    }
}

@SuppressLint("ViewConstructor")
@Suppress("DEPRECATION")
private class LegacyGifView(context: Context, private val movie: Movie) : View(context) {
    private val startedAt = SystemClock.uptimeMillis()

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scale = maxOf(width.toFloat() / movie.width(), height.toFloat() / movie.height())
        val x = (width - movie.width() * scale) / 2
        val y = (height - movie.height() * scale) / 2
        val elapsed = (SystemClock.uptimeMillis() - startedAt) % movie.duration().coerceAtLeast(1)
        movie.setTime(elapsed.toInt())
        canvas.withTranslation(x, y) {
            withScale(scale, scale) { movie.draw(this, 0f, 0f) }
        }
        if (windowVisibility == VISIBLE && isShown) postInvalidateDelayed(32)
    }
}
