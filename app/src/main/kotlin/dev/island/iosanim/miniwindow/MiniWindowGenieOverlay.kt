package dev.island.iosanim.miniwindow

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.SurfaceControl
import android.view.View
import android.view.WindowManager
import dev.island.iosanim.hooks.SystemUiIslandRuntime
import java.lang.reflect.Method
import kotlin.math.abs

/**
 * Trusted, non-interactive overlay in SystemUI that renders either:
 * 1) a feathered hardware-blurred mini-window card (RenderEffect TileMode.DECAL) so the card,
 *    top/bottom controls, and outer edges blur smoothly into the sharp background, or
 * 2) the curved macOS-Genie S-curve suction funnel when tilted mode is enabled.
 */
internal class MiniWindowGenieOverlay(private val host: SystemUiIslandRuntime.Host) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var view: GenieCanvasView? = null
    private var wm: WindowManager? = null
    private var attached = false
    private var captureUnavailable = false
    private var shaderUnavailable = false

    private var captureLayersMethod: Method? = null
    private var builderCtor: java.lang.reflect.Constructor<*>? = null
    private var setFrameScaleMethod: Method? = null
    private var setSecureMethod: Method? = null
    private var buildArgsMethod: Method? = null
    private var asBitmapMethod: Method? = null

    fun captureLeash(leash: SurfaceControl): Bitmap? {
        if (captureUnavailable || Build.VERSION.SDK_INT < 34 || !leash.isValid) return null
        return runCatching {
            ensureCaptureApi()
            val builder = builderCtor!!.newInstance(leash)
            setFrameScaleMethod?.invoke(builder, 0.5f)
            setSecureMethod?.invoke(builder, true)
            val args = buildArgsMethod!!.invoke(builder)
            val hardwareBuffer = captureLayersMethod!!.invoke(null, args) ?: return null
            asBitmapMethod!!.invoke(hardwareBuffer) as? Bitmap
        }.onFailure {
            captureUnavailable = true
            host.log(Log.WARN, "Mini-window ScreenCapture unavailable, falling back to self-blur", it)
        }.getOrNull()
    }

    @Volatile
    private var drawnFrame = false

    fun isDrawn(): Boolean = drawnFrame

    fun showFrame(context: Context, bitmap: Bitmap, warp: MiniWindowEntryMotion.GenieWarp, blurPx: Float) {
        if (shaderUnavailable || Build.VERSION.SDK_INT < 33) return
        val appContext = context.applicationContext ?: context
        if (Looper.getMainLooper().isCurrentThread) {
            renderGenieOnMain(appContext, bitmap, warp, blurPx)
        } else {
            mainHandler.post { renderGenieOnMain(appContext, bitmap, warp, blurPx) }
        }
    }

    fun showFeatheredFrame(
        context: Context,
        bitmap: Bitmap,
        frame: MiniWindowEntryMotion.Frame,
        alpha: Float,
        blurPx: Float,
    ) {
        if (shaderUnavailable || Build.VERSION.SDK_INT < 31) return
        val appContext = context.applicationContext ?: context
        if (Looper.getMainLooper().isCurrentThread) {
            renderFeatheredOnMain(appContext, bitmap, frame, alpha, blurPx)
        } else {
            mainHandler.post { renderFeatheredOnMain(appContext, bitmap, frame, alpha, blurPx) }
        }
    }

    fun hide() {
        drawnFrame = false
        if (Looper.getMainLooper().isCurrentThread) {
            hideOnMain()
        } else {
            mainHandler.post { hideOnMain() }
        }
    }

    private fun ensureCaptureApi() {
        if (captureLayersMethod != null) return
        val scClass = Class.forName("android.window.ScreenCapture")
        val argsClass = Class.forName("android.window.ScreenCapture\$LayerCaptureArgs")
        val builderClass = Class.forName("android.window.ScreenCapture\$LayerCaptureArgs\$Builder")
        val shbClass = Class.forName("android.window.ScreenCapture\$ScreenshotHardwareBuffer")
        builderCtor = builderClass.getConstructor(SurfaceControl::class.java)
        setFrameScaleMethod = runCatching {
            builderClass.getMethod("setFrameScale", Float::class.javaPrimitiveType)
        }.getOrNull()
        setSecureMethod = runCatching {
            builderClass.getMethod("setCaptureSecureLayers", Boolean::class.javaPrimitiveType)
        }.getOrNull()
        buildArgsMethod = builderClass.getMethod("build")
        captureLayersMethod = scClass.getMethod("captureLayers", argsClass)
        asBitmapMethod = shbClass.getMethod("asBitmap")
    }

    private fun renderGenieOnMain(context: Context, bitmap: Bitmap, warp: MiniWindowEntryMotion.GenieWarp, blurPx: Float) {
        if (!ensureOverlayView(context)) return
        val v = view ?: return
        v.updateGenie(bitmap, warp, blurPx)
        if (v.visibility != View.VISIBLE) {
            v.visibility = View.VISIBLE
        }
    }

    private fun renderFeatheredOnMain(
        context: Context,
        bitmap: Bitmap,
        frame: MiniWindowEntryMotion.Frame,
        alpha: Float,
        blurPx: Float,
    ) {
        if (!ensureOverlayView(context)) return
        val v = view ?: return
        v.updateFeathered(bitmap, frame, alpha, blurPx)
        if (v.visibility != View.VISIBLE) {
            v.visibility = View.VISIBLE
        }
    }

    private fun hideOnMain() {
        val v = view ?: return
        v.clear()
        if (v.visibility != View.GONE) {
            v.visibility = View.GONE
        }
    }

    private fun ensureOverlayView(context: Context): Boolean {
        if (attached && view != null) return true
        val windowManager = wm ?: (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.also { wm = it }
            ?: return false
        return runCatching {
            val v = view ?: GenieCanvasView(context).also { view = it }
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
                title = "MiniWindowGenieOverlay"
            }
            // Mark TRUSTED_OVERLAY + NO_INPUT_CHANNEL + NO_MOVE_ANIMATION so this SystemUI
            // overlay never creates an input channel and can never trigger untrusted touch blocking.
            runCatching {
                val pf = WindowManager.LayoutParams::class.java.getField("privateFlags")
                pf.setInt(lp, pf.getInt(lp) or 0x20000000 or 0x00000040)
            }
            runCatching {
                val inf = WindowManager.LayoutParams::class.java.getField("inputFeatures")
                inf.setInt(lp, inf.getInt(lp) or 0x1)
            }
            v.visibility = View.GONE
            windowManager.addView(v, lp)
            attached = true
            true
        }.onFailure {
            shaderUnavailable = true
            host.log(Log.WARN, "Mini-window overlay window unavailable", it)
        }.getOrDefault(false)
    }

    private inner class GenieCanvasView(context: Context) : View(context) {
        private var shader: RuntimeShader? = null
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(42, 0, 0, 0)
        }
        private val clipPath = Path()
        private val cardRect = RectF()
        private var currentBitmap: Bitmap? = null
        private var bitmapShader: BitmapShader? = null
        private var warp: MiniWindowEntryMotion.GenieWarp? = null
        private var featheredFrame: MiniWindowEntryMotion.Frame? = null
        private var featheredAlpha = 0f
        private var appliedBlur = 0f

        init {
            setLayerType(LAYER_TYPE_HARDWARE, null)
        }

        fun updateGenie(bitmap: Bitmap, nextWarp: MiniWindowEntryMotion.GenieWarp, blurPx: Float) {
            featheredFrame = null
            if (Build.VERSION.SDK_INT >= 33 && shader == null) {
                shader = RuntimeShader(GENIE_AGSL)
            }
            if (currentBitmap !== bitmap) {
                currentBitmap = bitmap
                val bs = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                bitmapShader = bs
                shader?.setInputShader("uTex", bs)
            }
            warp = nextWarp
            alpha = 1f
            applyBlur(blurPx)
            invalidate()
        }

        fun updateFeathered(
            bitmap: Bitmap,
            frame: MiniWindowEntryMotion.Frame,
            cardAlpha: Float,
            blurPx: Float,
        ) {
            warp = null
            currentBitmap = bitmap
            featheredFrame = frame
            featheredAlpha = cardAlpha.coerceIn(0f, 1f)
            alpha = featheredAlpha
            applyBlur(blurPx)
            invalidate()
        }

        private fun applyBlur(blurPx: Float) {
            val target = if (blurPx > 0.5f) blurPx else 0f
            if (abs(target - appliedBlur) < 0.35f && (target == 0f) == (appliedBlur == 0f)) return
            appliedBlur = target
            if (Build.VERSION.SDK_INT >= 31) {
                setRenderEffect(
                    if (target > 0f) RenderEffect.createBlurEffect(target, target, Shader.TileMode.DECAL)
                    else null,
                )
            }
        }

        fun clear() {
            warp = null
            featheredFrame = null
            featheredAlpha = 0f
            currentBitmap = null
            bitmapShader = null
            alpha = 1f
            if (appliedBlur != 0f) {
                appliedBlur = 0f
                if (Build.VERSION.SDK_INT >= 31) setRenderEffect(null)
            }
        }

        override fun onDraw(canvas: Canvas) {
            val bmp = currentBitmap ?: return
            val f = featheredFrame
            if (f != null) {
                if (featheredAlpha <= 0.01f || f.width <= 1f || f.height <= 1f) return
                val left = f.x - f.width * 0.5f
                val top = f.y - f.height * 0.5f
                val right = f.x + f.width * 0.5f
                val bottom = f.y + f.height * 0.5f
                cardRect.set(left, top, right, bottom)
                val r = f.radius.coerceIn(0f, minOf(f.width, f.height) * 0.5f)
                // Draw a subtle outer drop-shadow halo that blurs together with the card edge.
                shadowPaint.alpha = (38f * featheredAlpha).toInt().coerceIn(0, 255)
                canvas.drawRoundRect(left - 6f, top - 2f, right + 6f, bottom + 10f, r + 6f, r + 6f, shadowPaint)
                clipPath.reset()
                clipPath.addRoundRect(cardRect, r, r, Path.Direction.CW)
                paint.shader = null
                paint.alpha = 255
                canvas.save()
                canvas.clipPath(clipPath)
                canvas.drawBitmap(bmp, null, cardRect, paint)
                canvas.restore()
                drawnFrame = true
                return
            }
            val w = warp ?: return
            val s = shader ?: return
            if (!w.active || w.alpha <= 0f || bitmapShader == null) return
            s.setFloatUniform("uTexSize", bmp.width.toFloat(), bmp.height.toFloat())
            s.setFloatUniform("uTopY", w.topY)
            s.setFloatUniform("uBotY", w.botY)
            s.setFloatUniform("uTopCX", w.topCenterX)
            s.setFloatUniform("uTopW", w.topWidth)
            s.setFloatUniform("uBotCX", w.botCenterX)
            s.setFloatUniform("uBotW", w.botWidth)
            s.setFloatUniform("uRadius", w.radius)
            s.setFloatUniform("uAlpha", w.alpha)
            s.setFloatUniform("uCropTop", w.cropTop)
            s.setFloatUniform("uCropH", w.cropH)
            paint.shader = s
            val left = (minOf(w.topCenterX - w.topWidth * .5f, w.botCenterX - w.botWidth * .5f) - 4f).coerceAtLeast(0f)
            val right = (maxOf(w.topCenterX + w.topWidth * .5f, w.botCenterX + w.botWidth * .5f) + 4f).coerceAtMost(width.toFloat())
            val top = (w.topY - 4f).coerceAtLeast(0f)
            val bottom = (w.botY + 4f).coerceAtMost(height.toFloat())
            if (right > left && bottom > top) {
                canvas.drawRect(left, top, right, bottom, paint)
                drawnFrame = true
            }
        }
    }

    companion object {
        private const val GENIE_AGSL = """
            uniform shader uTex;
            uniform float2 uTexSize;
            uniform float uTopY;
            uniform float uBotY;
            uniform float uTopCX;
            uniform float uTopW;
            uniform float uBotCX;
            uniform float uBotW;
            uniform float uRadius;
            uniform float uAlpha;
            uniform float uCropTop;
            uniform float uCropH;

            float roundedBoxSdf(float2 p, float2 b, float r) {
                float2 q = abs(p) - b + float2(r);
                return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
            }

            half4 main(float2 fragCoord) {
                float h = max(uBotY - uTopY, 1.0);
                float s = (fragCoord.y - uTopY) / h;
                if (s < 0.0 || s > 1.0) return half4(0.0);
                float profile = s * s * (3.0 - 2.0 * s);
                float cx = mix(uTopCX, uBotCX, profile);
                float w = max(mix(uTopW, uBotW, profile), 1.0);
                float halfW = w * 0.5;
                float u = (fragCoord.x - (cx - halfW)) / w;
                if (u < 0.0 || u > 1.0) return half4(0.0);

                float effR = min(uRadius, min(halfW, h * 0.5));
                float2 localP = float2(fragCoord.x - cx, fragCoord.y - (uTopY + h * 0.5));
                float dist = roundedBoxSdf(localP, float2(halfW, h * 0.5), effR);
                float mask = 1.0 - smoothstep(-0.75, 0.75, dist);
                if (mask <= 0.001) return half4(0.0);

                float v = uCropTop + s * uCropH;
                float2 texCoord = float2(clamp(u, 0.0, 1.0) * uTexSize.x, clamp(v, 0.0, 1.0) * uTexSize.y);
                half4 color = uTex.eval(texCoord);
                float a = mask * uAlpha;
                return half4(color.rgb * a, color.a * a);
            }
        """
    }
}
