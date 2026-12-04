package com.pythonplus

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Surface de dessin partagée entre Python (turtle, pygame, tkinter de Python Plus) et l'écran.
 * Python envoie des commandes texte séparées par des tabulations ; « present » publie l'image.
 */
class GfxSurface {
    sealed class Cmd
    class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val color: Int, val w: Float) : Cmd()
    class Shape(
        val oval: Boolean, val x: Float, val y: Float, val w: Float, val h: Float,
        val fill: Int?, val stroke: Int?, val sw: Float
    ) : Cmd()
    class Poly(val pts: FloatArray, val fill: Int?, val stroke: Int?, val sw: Float) : Cmd()
    class Label(
        val x: Float, val y: Float, val text: String, val color: Int,
        val size: Float, val anchor: String, val bold: Boolean
    ) : Cmd()

    @Volatile var width = 640
    @Volatile var height = 480
    @Volatile var bg: Int = Color.WHITE
    @Volatile var committed: List<Cmd> = emptyList()
    @Volatile var overlay: List<Cmd> = emptyList()
    @Volatile var onChange: (() -> Unit)? = null
    var onFirst: (() -> Unit)? = null

    val events = ConcurrentLinkedQueue<String>()

    private val lock = Any()
    private var pending = ArrayList<Cmd>()
    private var overlayPending = ArrayList<Cmd>()
    private val announced = AtomicBoolean(false)

    fun pushEvent(e: String) {
        if (events.size > 500) events.poll()
        events.add(e)
    }

    private fun color(s: String): Int? =
        if (s.isEmpty()) null else try {
            Color.parseColor(s)
        } catch (e: Exception) {
            null
        }

    private fun f(p: List<String>, i: Int): Float = p[i].toFloat()

    private fun pts(p: List<String>, from: Int): FloatArray =
        FloatArray(p.size - from) { p[from + it].toFloat() }

    fun apply(cmd: String) {
        var publish = false
        try {
            val p = cmd.split('\t')
            synchronized(lock) {
                when (p[0]) {
                    "size" -> {
                        width = f(p, 1).toInt().coerceAtLeast(1)
                        height = f(p, 2).toInt().coerceAtLeast(1)
                        publish = true
                    }
                    "bg" -> color(p[1])?.let { bg = it }
                    "clear" -> pending = ArrayList()
                    "line" -> pending.add(Line(f(p, 1), f(p, 2), f(p, 3), f(p, 4), color(p[5]) ?: Color.BLACK, f(p, 6)))
                    "rect" -> pending.add(Shape(false, f(p, 1), f(p, 2), f(p, 3), f(p, 4), color(p[5]), color(p[6]), f(p, 7)))
                    "oval" -> pending.add(Shape(true, f(p, 1), f(p, 2), f(p, 3), f(p, 4), color(p[5]), color(p[6]), f(p, 7)))
                    "poly" -> pending.add(Poly(pts(p, 4), color(p[1]), color(p[2]), f(p, 3)))
                    "text" -> pending.add(
                        Label(f(p, 1), f(p, 2), p[3], color(p[4]) ?: Color.BLACK, f(p, 5), p[6], p[7] == "1")
                    )
                    "ovclear" -> overlayPending = ArrayList()
                    "ovline" -> overlayPending.add(Line(f(p, 1), f(p, 2), f(p, 3), f(p, 4), color(p[5]) ?: Color.BLACK, f(p, 6)))
                    "ovpoly" -> overlayPending.add(Poly(pts(p, 4), color(p[1]), color(p[2]), f(p, 3)))
                    "present" -> {
                        committed = ArrayList(pending)
                        overlay = ArrayList(overlayPending)
                        publish = true
                    }
                    else -> {
                        // Commande inconnue : on l'ignore.
                    }
                }
            }
        } catch (e: Exception) {
            // commande mal formée : on l'ignore plutôt que d'arrêter le programme Python
        }
        if (announced.compareAndSet(false, true)) onFirst?.invoke()
        if (publish) onChange?.invoke()
    }
}

/** Vue qui affiche une [GfxSurface] à la largeur de l'écran et renvoie les touches à Python. */
class GraphicsView(ctx: Context, private val s: GfxSurface) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val rectF = RectF()
    private var laidW = 0
    private var laidH = 0

    init {
        contentDescription = "Zone graphique"
        s.onChange = {
            if (s.width != laidW || s.height != laidH) {
                post {
                    requestLayout()
                    invalidate()
                }
            } else {
                postInvalidateOnAnimation()
            }
        }
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        val h = (w.toFloat() * s.height / s.width).toInt().coerceAtLeast(1)
        laidW = s.width
        laidH = s.height
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        val sc = width.toFloat() / s.width
        canvas.drawColor(s.bg)
        canvas.save()
        canvas.scale(sc, sc)
        for (c in s.committed) draw(canvas, c)
        for (c in s.overlay) draw(canvas, c)
        canvas.restore()
    }

    private fun draw(cv: Canvas, c: GfxSurface.Cmd) {
        when (c) {
            is GfxSurface.Line -> {
                paint.style = Paint.Style.STROKE
                paint.color = c.color
                paint.strokeWidth = c.w
                cv.drawLine(c.x1, c.y1, c.x2, c.y2, paint)
            }
            is GfxSurface.Shape -> {
                rectF.set(c.x, c.y, c.x + c.w, c.y + c.h)
                val fill = c.fill
                if (fill != null) {
                    paint.style = Paint.Style.FILL
                    paint.color = fill
                    if (c.oval) cv.drawOval(rectF, paint) else cv.drawRect(rectF, paint)
                }
                val stroke = c.stroke
                if (stroke != null && c.sw > 0) {
                    paint.style = Paint.Style.STROKE
                    paint.color = stroke
                    paint.strokeWidth = c.sw
                    if (c.oval) cv.drawOval(rectF, paint) else cv.drawRect(rectF, paint)
                }
            }
            is GfxSurface.Poly -> {
                if (c.pts.size < 4) return
                path.reset()
                path.moveTo(c.pts[0], c.pts[1])
                var i = 2
                while (i + 1 < c.pts.size) {
                    path.lineTo(c.pts[i], c.pts[i + 1])
                    i += 2
                }
                path.close()
                val fill = c.fill
                if (fill != null) {
                    paint.style = Paint.Style.FILL
                    paint.color = fill
                    cv.drawPath(path, paint)
                }
                val stroke = c.stroke
                if (stroke != null && c.sw > 0) {
                    paint.style = Paint.Style.STROKE
                    paint.color = stroke
                    paint.strokeWidth = c.sw
                    cv.drawPath(path, paint)
                }
            }
            is GfxSurface.Label -> drawLabel(cv, c)
        }
    }

    private fun drawLabel(cv: Canvas, c: GfxSurface.Label) {
        paint.style = Paint.Style.FILL
        paint.color = c.color
        paint.textSize = c.size
        paint.typeface = Fonts.ui(context, c.bold)
        val a = c.anchor
        val lines = c.text.split('\n')
        val fm = paint.fontMetrics
        val lh = fm.descent - fm.ascent
        val totalH = lh * lines.size
        val vCenter = a == "center" || a == "w" || a == "e"
        val firstBase = when {
            vCenter -> c.y - totalH / 2 - fm.ascent
            'n' in a -> c.y - fm.ascent
            else -> c.y - fm.descent - (lines.size - 1) * lh
        }
        val hCenter = a == "center" || a == "n" || a == "s"
        for ((i, line) in lines.withIndex()) {
            val w = paint.measureText(line)
            val x = when {
                hCenter -> c.x - w / 2
                'w' in a -> c.x
                else -> c.x - w
            }
            cv.drawText(line, x, firstBase + i * lh, paint)
        }
    }

    override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
        val sc = width.toFloat() / s.width
        val x = e.x / sc
        val y = e.y / sc
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                s.pushEvent("down\t$x\t$y")
            }
            MotionEvent.ACTION_MOVE -> s.pushEvent("move\t$x\t$y")
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> s.pushEvent("up\t$x\t$y")
        }
        return true
    }
}
