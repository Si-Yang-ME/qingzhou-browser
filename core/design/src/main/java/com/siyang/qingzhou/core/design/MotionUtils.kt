package com.siyang.qingzhou.core.design

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.view.animation.AnimationSet
import android.view.animation.DecelerateInterpolator
import android.view.animation.LayoutAnimationController
import android.view.animation.TranslateAnimation
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.recyclerview.widget.RecyclerView
import com.siyang.qingzhou.core.data.Prefs

/**
 * 1.3.0: unified motion layer. iOS-like decelerating transitions, spring press feedback and
 * staggered list entrances, all gated by the user's motion preference and system duration scale.
 */
object MotionUtils {

    private const val DUR_FAST = 160L
    private const val DUR_MEDIUM = 260L
    private const val DUR_SLOW = 340L

    /** True when motion should run; honors both the in-app toggle and system animation scale. */
    @JvmStatic
    fun enabled(context: Context): Boolean {
        if (!Prefs(context).animationsEnabled()) return false
        return try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        } catch (_: Exception) {
            true
        }
    }

    private fun duration(context: Context, base: Long): Long {
        if (!enabled(context)) return 0L
        val scale = try {
            Settings.Global.getFloat(
                context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
            )
        } catch (_: Exception) {
            1f
        }
        return (base * scale.coerceIn(0.25f, 2f)).toLong()
    }

    @JvmStatic
    @JvmOverloads
    fun fadeIn(view: View?, duration: Long = DUR_MEDIUM) {
        if (view == null) return
        val d = duration(view.context, duration)
        if (d == 0L) {
            view.alpha = 1f
            view.animate().cancel()
            return
        }
        view.alpha = 0f
        view.animate().cancel()
        view.animate().alpha(1f).setDuration(d)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    @JvmStatic
    fun fadeOut(view: View?, onEnd: (() -> Unit)? = null) {
        if (view == null) {
            onEnd?.invoke()
            return
        }
        val d = duration(view.context, DUR_FAST)
        if (d == 0L) {
            view.alpha = 0f
            onEnd?.invoke()
            return
        }
        view.animate().cancel()
        view.animate().alpha(0f).setDuration(d).setInterpolator(DecelerateInterpolator())
            .withEndAction { onEnd?.invoke() }.start()
    }

    /** Slide + fade entrance for panels, find bar, banners and error cards. */
    @JvmStatic
    @JvmOverloads
    fun showPanel(view: View?, fromBottom: Boolean = true, offsetDp: Float = 18f) {
        if (view == null) return
        val d = duration(view.context, DUR_MEDIUM)
        if (d == 0L) {
            view.alpha = 1f
            view.translationY = 0f
            view.visibility = View.VISIBLE
            return
        }
        view.visibility = View.VISIBLE
        view.alpha = 0f
        view.translationY = if (fromBottom) UiUtils.dp(view.context, offsetDp).toFloat()
        else -UiUtils.dp(view.context, offsetDp).toFloat()
        view.animate().cancel()
        view.animate().alpha(1f).translationY(0f).setDuration(d)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    @JvmStatic
    fun hidePanel(view: View?, toBottom: Boolean = true, onEnd: (() -> Unit)? = null) {
        if (view == null) {
            onEnd?.invoke()
            return
        }
        val d = duration(view.context, DUR_FAST)
        if (d == 0L) {
            view.visibility = View.GONE
            view.alpha = 1f
            view.translationY = 0f
            onEnd?.invoke()
            return
        }
        view.animate().cancel()
        view.animate().alpha(0f)
            .translationY(if (toBottom) UiUtils.dp(view.context, 12f).toFloat()
            else -UiUtils.dp(view.context, 12f).toFloat())
            .setDuration(d).setInterpolator(DecelerateInterpolator())
            .withEndAction {
                view.visibility = View.GONE
                view.alpha = 1f
                view.translationY = 0f
                onEnd?.invoke()
            }.start()
    }

    /** Smooth crossfade + micro-scale when switching WebViews or tabs. */
    @JvmStatic
    fun crossfade(container: FrameLayout?, from: View?, to: View?) {
        if (container == null || to == null) return
        val d = duration(container.context, DUR_MEDIUM)
        if (from != null && from !== to && from.parent === container) {
            container.removeView(from)
        }
        if (to.parent !== container) {
            container.addView(to, 0, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            ))
        }
        if (d == 0L) {
            to.alpha = 1f
            to.scaleX = 1f
            to.scaleY = 1f
            return
        }
        to.alpha = 0f
        to.scaleX = 0.985f
        to.scaleY = 0.985f
        to.animate().cancel()
        to.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(d)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    /** Spring-like tactile feedback for star toggle, refresh and badge changes. */
    @JvmStatic
    fun pulse(view: View?) {
        if (view == null || !enabled(view.context)) return
        view.animate().cancel()
        view.scaleX = 0.86f
        view.scaleY = 0.86f
        SpringAnimation(view, DynamicAnimation.SCALE_X, 1f).apply {
            spring = SpringForce(1f)
                .setDampingRatio(SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY)
                .setStiffness(SpringForce.STIFFNESS_MEDIUM)
            start()
        }
        SpringAnimation(view, DynamicAnimation.SCALE_Y, 1f).apply {
            spring = SpringForce(1f)
                .setDampingRatio(SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY)
                .setStiffness(SpringForce.STIFFNESS_MEDIUM)
            start()
        }
    }

    /** Interpolates the thin loading bar instead of jumping between discrete values. */
    @JvmStatic
    fun animateProgress(bar: ProgressBar?, progress: Int) {
        if (bar == null) return
        val target = progress.coerceIn(0, 100)
        val d = duration(bar.context, DUR_FAST)
        if (d == 0L || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            bar.progress = target
            return
        }
        bar.animate().cancel()
        val animator = android.animation.ObjectAnimator.ofInt(bar, "progress", bar.progress, target)
        animator.duration = d
        animator.interpolator = DecelerateInterpolator()
        animator.start()
    }

    /** Staggered entrance for the library and tabs lists. */
    @JvmStatic
    fun animateList(recycler: RecyclerView?) {
        if (recycler == null) return
        val d = duration(recycler.context, DUR_MEDIUM)
        if (d == 0L) {
            recycler.layoutAnimation = null
            return
        }
        val alpha = AlphaAnimation(0f, 1f).apply { duration = d }
        val translate = TranslateAnimation(0f, 0f, UiUtils.dp(recycler.context, 10f).toFloat(), 0f)
            .apply { duration = d }
        val set = AnimationSet(false).apply {
            interpolator = DecelerateInterpolator()
            addAnimation(alpha)
            addAnimation(translate)
        }
        recycler.layoutAnimation = LayoutAnimationController(set, 0.06f).apply {
            order = LayoutAnimationController.ORDER_NORMAL
        }
    }

    /** Fades the pull-to-refresh indicator proportionally to the pull distance. */
    @JvmStatic
    fun updatePullIndicator(view: View?, distancePx: Int, thresholdPx: Int) {
        if (view == null) return
        val ratio = (distancePx.toFloat() / thresholdPx.coerceAtLeast(1)).coerceIn(0f, 1f)
        view.alpha = if (enabled(view.context)) ratio else 0f
        view.translationY = (ratio * UiUtils.dp(view.context, 16f)).coerceAtMost(
            UiUtils.dp(view.context, 16f).toFloat()
        )
    }
}
