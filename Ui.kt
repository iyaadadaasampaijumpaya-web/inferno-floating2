package com.inferno.floating

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.ViewGroup

object Ui {
    val BG = 0xFF0A0000.toInt()
    val CARD = 0xFF150404.toInt()
    val RED = 0xFFD71920.toInt()
    val RED_GLOW = 0xFFFF3B3B.toInt()
    val TEXT = 0xFFFFFFFF.toInt()
    val SUB = 0xFFB8B8B8.toInt()

    const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    fun dp(ctx: Context, v: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics
        ).toInt()

    fun rounded(
        fill: Int,
        stroke: Int,
        radiusDp: Float,
        ctx: Context,
        strokeDp: Int = 1
    ): GradientDrawable = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = radiusDp * ctx.resources.displayMetrics.density
        setStroke(dp(ctx, strokeDp), stroke)
    }
}
