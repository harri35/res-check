package com.harrikirik.rescheck.util

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import timber.log.Timber

/**
 * Lightweight offscreen EGL14 probe that queries GPU renderer, vendor, driver version,
 * and max texture size on a background thread without attaching to any UI surface.
 *
 * Intentionally avoids calling [EGL14.eglTerminate] on [EGL14.EGL_DEFAULT_DISPLAY] because
 * the default display is shared process-wide with HWUI / RenderThread on Android.
 */
internal object GpuPlatformProbe {

    private const val COLOR_CHANNEL_BITS = 8
    private const val GLES_CLIENT_VERSION = 2
    private const val PBUFFER_SIZE = 1

    private val PRIMARY_CONFIG_ATTRIBS = intArrayOf(
        EGL14.EGL_SURFACE_TYPE,
        EGL14.EGL_PBUFFER_BIT,
        EGL14.EGL_RENDERABLE_TYPE,
        EGL14.EGL_OPENGL_ES2_BIT,
        EGL14.EGL_RED_SIZE,
        COLOR_CHANNEL_BITS,
        EGL14.EGL_GREEN_SIZE,
        COLOR_CHANNEL_BITS,
        EGL14.EGL_BLUE_SIZE,
        COLOR_CHANNEL_BITS,
        EGL14.EGL_NONE,
    )

    private val FALLBACK_CONFIG_ATTRIBS = intArrayOf(
        EGL14.EGL_SURFACE_TYPE,
        EGL14.EGL_PBUFFER_BIT,
        EGL14.EGL_RENDERABLE_TYPE,
        EGL14.EGL_OPENGL_ES2_BIT,
        EGL14.EGL_NONE,
    )

    private val MINIMAL_CONFIG_ATTRIBS = intArrayOf(
        EGL14.EGL_SURFACE_TYPE,
        EGL14.EGL_PBUFFER_BIT,
        EGL14.EGL_NONE,
    )

    private val PBUFFER_ATTRIBS = intArrayOf(
        EGL14.EGL_WIDTH,
        PBUFFER_SIZE,
        EGL14.EGL_HEIGHT,
        PBUFFER_SIZE,
        EGL14.EGL_NONE,
    )

    private val CONTEXT_ATTRIBS = intArrayOf(
        EGL14.EGL_CONTEXT_CLIENT_VERSION,
        GLES_CLIENT_VERSION,
        EGL14.EGL_NONE,
    )

    fun probe(): GpuSpecCollector.RawGpuInfo? = runCatching {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) return null

        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) return null

        val config = chooseConfig(display) ?: return null
        queryWithOffscreenContext(display, config)
    }.onFailure { error ->
        Timber.w(error, "GpuPlatformProbe -> offscreen EGL probe failed")
    }.getOrNull()

    private fun chooseConfig(display: EGLDisplay): EGLConfig? {
        val candidates = listOf(PRIMARY_CONFIG_ATTRIBS, FALLBACK_CONFIG_ATTRIBS, MINIMAL_CONFIG_ATTRIBS)
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        for (attribs in candidates) {
            val ok = EGL14.eglChooseConfig(display, attribs, 0, configs, 0, configs.size, numConfigs, 0)
            if (ok && numConfigs[0] > 0 && configs[0] != null) {
                return configs[0]
            }
        }
        return null
    }

    private fun queryWithOffscreenContext(
        display: EGLDisplay,
        config: EGLConfig,
    ): GpuSpecCollector.RawGpuInfo? {
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        return try {
            surface = EGL14.eglCreatePbufferSurface(display, config, PBUFFER_ATTRIBS, 0)
            context = if (surface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, CONTEXT_ATTRIBS, 0)
            } else {
                EGL14.EGL_NO_CONTEXT
            }
            if (surface != EGL14.EGL_NO_SURFACE &&
                context != EGL14.EGL_NO_CONTEXT &&
                EGL14.eglMakeCurrent(display, surface, surface, context)
            ) {
                readGpuStrings()
            } else {
                null
            }
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (surface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(display, surface)
            }
            if (context != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(display, context)
            }
            EGL14.eglReleaseThread()
        }
    }

    private fun readGpuStrings(): GpuSpecCollector.RawGpuInfo? {
        val renderer = GLES20.glGetString(GLES20.GL_RENDERER)?.trim()?.takeIf { it.isNotEmpty() }
        val vendor = GLES20.glGetString(GLES20.GL_VENDOR)?.trim()?.takeIf { it.isNotEmpty() }
        val glVersion = GLES20.glGetString(GLES20.GL_VERSION)?.trim()?.takeIf { it.isNotEmpty() }
        val maxTexture = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxTexture, 0)
        val maxTextureSize = maxTexture[0].takeIf { it > 0 }

        if (renderer == null && vendor == null) return null
        return GpuSpecCollector.RawGpuInfo(
            renderer = renderer,
            vendor = vendor,
            glVersion = glVersion,
            maxTextureSize = maxTextureSize,
        )
    }
}
