package com.tomatik.blissos.ui

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import com.tomatik.blissos.data.FillMode
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.theme.LocalBliss

@Composable
fun WallpaperView(app: BlissApp) {
    val style = LocalBliss.current
    if (app.settings.wallpaper == "system") return
    Box(Modifier.fillMaxSize()) {
        style.wallpaper?.let { image ->
            when (app.settings.fill) {
                FillMode.TILE -> Box(Modifier.fillMaxSize().background(remember(image) {
                    ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated))
                }))
                else -> Image(image, null, Modifier.fillMaxSize().background(Color.Black), contentScale = when (app.settings.fill) {
                    FillMode.FIT -> ContentScale.Fit
                    FillMode.STRETCH -> ContentScale.FillBounds
                    FillMode.CENTER -> ContentScale.None
                    else -> ContentScale.Crop
                })
            }
        }
        style.videoUri?.let { key(it) { VideoWallpaper(it, app.visible) } }
    }
}

/** Видео по кругу без звука, обрезка по центру. */
private class LoopPlayer(private val view: TextureView, private val uri: Uri) : TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    var playing = true
        set(value) {
            field = value
            runCatching { player?.let { if (value) it.start() else it.pause() } }
        }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        val target = Surface(texture).also { surface = it }
        runCatching {
            player = MediaPlayer().apply {
                setDataSource(view.context, uri)
                setSurface(target)
                isLooping = true
                setVolume(0f, 0f)
                setOnVideoSizeChangedListener { _, w, h -> crop(w, h) }
                setOnPreparedListener { if (playing) it.start() }
                prepareAsync()
            }
        }.onFailure { release() }
    }

    private fun crop(videoW: Int, videoH: Int) {
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        if (videoW == 0 || videoH == 0 || w == 0f || h == 0f) return
        val scale = maxOf(w / videoW, h / videoH)
        view.setTransform(Matrix().apply { setScale(videoW * scale / w, videoH * scale / h, w / 2, h / 2) })
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {
        player?.let { crop(it.videoWidth, it.videoHeight) }
    }

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        release()
        return true
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    fun release() {
        player?.release()
        player = null
        surface?.release()
        surface = null
    }
}

@Composable
private fun VideoWallpaper(uri: String, visible: Boolean) {
    val context = LocalContext.current
    val view = remember { TextureView(context) }
    val loop = remember { LoopPlayer(view, Uri.parse(uri)).also { view.surfaceTextureListener = it } }
    SideEffect { loop.playing = visible }
    DisposableEffect(Unit) { onDispose { loop.release() } }
    AndroidView({ view }, Modifier.fillMaxSize())
}
