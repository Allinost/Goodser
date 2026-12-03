package com.goodser.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.goodser.app.util.ImageCacheManager
import com.goodser.app.util.LocalImageStore

class GoodserApp : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        LocalImageStore.init(this)
        ImageCacheManager.init(this)
    }

    override fun newImageLoader(): ImageLoader = ImageCacheManager.currentLoader(this)
}
