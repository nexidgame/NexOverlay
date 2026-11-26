package com.nex.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout

/**
 * Jendela melayang berisi WebView. Tarik tepi/sudut untuk mengubah ukuran
 * (tampilan browser ikut mengecil/membesar, tetap satu kolom). Seret bagian atas
 * (bilah, atau area atas bila bilah disembunyikan) untuk memindahkan jendela.
 * Selain itu, sentuhan satu jari masuk ke halaman (gulir/ketuk).
 */
@SuppressLint("ViewConstructor", "SetJavaScriptEnabled", "ClickableViewAccessibility")
class OverlayFrame(
    context: Context,
    private val wm: WindowManager,
    private val lp: WindowManager.LayoutParams,
    private var screenW: Int,
    private var screenH: Int
) : FrameLayout(context) {

    val web = WebView(context)

    private val dp = resources.displayMetrics.density
    private val edgeMax = (24 * dp).toInt()
    private val topEdgeMax = (12 * dp).toInt()
    private val moveEnd = (36 * dp).toInt()
    private var showBar = true
    private val minW = (64 * dp).toInt()
    private val minH = (16 * dp).toInt()
    private var radius = 14 * dp

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFEAF2FF.toInt()
        style = Paint.Style.FILL
    }

    private var mode = IDLE
    private var edges = 0
    private var lastX = 0f
    private var lastY = 0f

    init {
        setBackgroundColor(Color.WHITE)

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            setSupportZoom(false)
            builtInZoomControls = false
            // Satu kolom: lebar tata letak = lebar jendela, abaikan viewport lebar
            useWideViewPort = false
            loadWithOverviewMode = false
            layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }
        web.isHorizontalScrollBarEnabled = false
        web.overScrollMode = OVER_SCROLL_NEVER
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                fitColumn()
            }
        }
        web.webChromeClient = WebChromeClient()
        web.setBackgroundColor(Color.WHITE)
        addView(web, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        setShowBar(true)

        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
    }

    // ---------- tampilan satu kolom ----------

    /** Paksa halaman tetap satu kolom selebar jendela (tanpa geser ke samping). */
    private fun fitColumn() {
        web.evaluateJavascript(FIT_JS, null)
    }

    // ---------- ukuran & posisi ----------

    private fun applyLayout() {
        if (isAttachedToWindow) wm.updateViewLayout(this, lp)
    }

    fun initCompact() {
        lp.width = (screenW * 0.9f).toInt()
        lp.height = (screenH * 0.6f).toInt()
        lp.x = (screenW - lp.width) / 2
        lp.y = (screenH - lp.height) / 4
        applyLayout()
    }

    fun onScreenChanged(w: Int, h: Int) {
        screenW = w
        screenH = h
        lp.width = lp.width.coerceIn(minW, maxOf(minW, w))
        lp.height = lp.height.coerceIn(minH, maxOf(minH, h))
        lp.x = lp.x.coerceIn(0, maxOf(0, w - lp.width))
        lp.y = lp.y.coerceIn(0, maxOf(0, h - lp.height))
        applyLayout()
    }

    /** Tampilkan/sembunyikan bilah atas. Bila disembunyikan, halaman memenuhi jendela
     *  dan bagian atas tetap bisa diseret (tanpa tampilan bilah). */
    fun setShowBar(v: Boolean) {
        showBar = v
        (web.layoutParams as LayoutParams).topMargin = if (v) moveEnd else 0
        web.requestLayout()
        invalidate()
    }

    /** true = sudut agak membulat, false = sudut kotak. */
    fun setRounded(v: Boolean) {
        radius = if (v) 14 * dp else 0f
        invalidateOutline()
    }

    fun load(url: String) {
        web.loadUrl(url)
    }

    fun destroyWeb() {
        web.stopLoading()
        web.loadUrl("about:blank")
        removeView(web)
        web.destroy()
    }

    // ---------- sentuhan ----------

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            return edgeMask(ev.x, ev.y) != 0 || inMoveZone(ev.y)
        }
        return false
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                edges = edgeMask(e.x, e.y)
                mode = when {
                    edges != 0 -> RESIZE
                    inMoveZone(e.y) -> MOVE
                    else -> IDLE
                }
                lastX = e.rawX
                lastY = e.rawY
            }
            MotionEvent.ACTION_MOVE -> handleMove(e)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (mode == RESIZE) fitColumn()
                mode = IDLE
            }
        }
        return mode != IDLE
    }

    private fun handleMove(e: MotionEvent) {
        if (mode == IDLE) return
        val dx = (e.rawX - lastX).toInt()
        val dy = (e.rawY - lastY).toInt()
        if (dx == 0 && dy == 0) return
        lastX += dx
        lastY += dy
        if (mode == MOVE) moveBy(dx, dy) else resizeBy(dx, dy)
    }

    private fun moveBy(dx: Int, dy: Int) {
        lp.x = (lp.x + dx).coerceIn(0, maxOf(0, screenW - lp.width))
        lp.y = (lp.y + dy).coerceIn(0, maxOf(0, screenH - lp.height))
        applyLayout()
    }

    private fun resizeBy(dx: Int, dy: Int) {
        if (edges and EDGE_L != 0) {
            val d = dx.coerceIn(-lp.x, maxOf(0, lp.width - minW))
            lp.x += d
            lp.width -= d
        }
        if (edges and EDGE_R != 0) {
            lp.width = (lp.width + dx).coerceIn(minW, maxOf(minW, screenW - lp.x))
        }
        if (edges and EDGE_T != 0) {
            val d = dy.coerceIn(-lp.y, maxOf(0, lp.height - minH))
            lp.y += d
            lp.height -= d
        }
        if (edges and EDGE_B != 0) {
            lp.height = (lp.height + dy).coerceIn(minH, maxOf(minH, screenH - lp.y))
        }
        applyLayout()
    }

    private fun edgeMask(x: Float, y: Float): Int {
        // zona tepi mengecil otomatis pada jendela yang sangat kecil
        val ex = minOf(edgeMax, width / 4)
        val eb = minOf(edgeMax, height / 4)
        val et = minOf(topEdgeMax, height / 5)
        var m = 0
        if (x < ex) m = m or EDGE_L
        if (x > width - ex) m = m or EDGE_R
        // tepi atas hanya mengubah ukuran di sudut; bagian tengah atas = zona geser
        if (y < et && (x < ex || x > width - ex)) m = m or EDGE_T
        if (y > height - eb) m = m or EDGE_B
        return m
    }

    private fun inMoveZone(y: Float): Boolean = y < minOf(moveEnd, (height * 0.6f).toInt())

    // ---------- bilah atas (opsional) ----------

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (showBar) {
            canvas.drawRect(0f, 0f, width.toFloat(), moveEnd.toFloat(), barPaint)
        }
    }

    companion object {
        private const val IDLE = 0
        private const val MOVE = 2
        private const val RESIZE = 3
        private const val EDGE_L = 1
        private const val EDGE_T = 2
        private const val EDGE_R = 4
        private const val EDGE_B = 8

        private const val FIT_JS = "(function(){" +
            "var m=document.querySelector('meta[name=viewport]');" +
            "if(!m){m=document.createElement('meta');m.name='viewport';(document.head||document.documentElement).appendChild(m);}" +
            "m.content='width=device-width, initial-scale=1';" +
            "var s=document.getElementById('nx-fit');" +
            "if(!s){s=document.createElement('style');s.id='nx-fit';(document.head||document.documentElement).appendChild(s);}" +
            "s.textContent='html,body{max-width:100%!important;overflow-x:hidden!important}" +
            "img,video,iframe,canvas,table,pre,embed,object{max-width:100%!important}';" +
            "window.dispatchEvent(new Event('resize'));" +
            "})();"
    }
}
