package com.bosguega.wallpaperer.wallpaper

import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

class ThunderstormWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = ThunderstormEngine()

    private inner class ThunderstormEngine : Engine() {
        private var renderer: ThunderstormRenderer? = null
        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            renderer?.stop()
            renderer = ThunderstormRenderer(holder, applicationContext).also { it.start() }
        }
        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            renderer?.resize(width, height)
        }
        override fun onOffsetsChanged(xOffset: Float, yOffset: Float, xStep: Float, yStep: Float, xPixels: Int, yPixels: Int) {
            super.onOffsetsChanged(xOffset, yOffset, xStep, yStep, xPixels, yPixels)
            renderer?.setOffset(xOffset)
        }
        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            if (visible) renderer?.resume() else renderer?.pause()
        }
        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            renderer?.stop(); renderer = null
            super.onSurfaceDestroyed(holder)
        }
        override fun onDestroy() {
            renderer?.stop(); renderer = null
            super.onDestroy()
        }
    }
}
