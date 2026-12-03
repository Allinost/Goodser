package com.goodser.app.data.model

import android.graphics.Bitmap
import java.util.UUID

/**
 * 编辑后的本地图片，仅存在于内存中；入库提交时才上传。
 */
class LocalImage(
    val id: String = UUID.randomUUID().toString(),
    val bitmap: Bitmap
)
