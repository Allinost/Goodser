package com.goodser.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.goodser.app.util.ImageCacheManager

class GoodserApp : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        ImageCacheManager.init(this)
    }

    override fun newImageLoader(): ImageLoader = ImageCacheManager.currentLoader(this)
}
