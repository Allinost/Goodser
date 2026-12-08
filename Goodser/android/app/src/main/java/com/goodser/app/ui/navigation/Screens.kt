package com.goodser.app.ui.navigation

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector? = null) {
    object Login : Screen("login", "登录")
    object Register : Screen("register", "注册")
    object Inventory : Screen("inventory", "库存", Icons.Filled.Inventory2)
    object ProductDetail : Screen("product_detail/{productId}", "商品详情") {
        fun createRoute(productId: String) = "product_detail/$productId"
    }
    object ProductEdit : Screen("product_edit/{productId}", "编辑商品") {
        fun createRoute(productId: String) = "product_edit/$productId"
        const val NEW_FLAG = "new"
    }
    object Outbound : Screen("outbound", "出库", Icons.AutoMirrored.Filled.Logout)
    object InboundLogDetail : Screen("inbound_log_detail/{logId}", "入库单详情") {
        fun createRoute(logId: String) = "inbound_log_detail/$logId"
    }
    object OutboundDetail : Screen("outbound_detail/{orderId}", "出库单详情") {
        fun createRoute(orderId: String) = "outbound_detail/$orderId"
    }
    object Returns : Screen("returns", "退货单")
    object CreateOutbound : Screen("create_outbound", "新建出库单")
    object OutboundBundle : Screen("outbound_bundle", "按捆出库")
    object OutboundCombo : Screen("outbound_combo", "按组合包出库")
    object CreateReserve : Screen("create_reserve", "新建预留单")
    object Inbound : Screen("inbound", "入库", Icons.AutoMirrored.Filled.Assignment)
    object InboundSingle : Screen("inbound_single", "单独入库")
    object InboundBatch : Screen("inbound_batch", "批量入库")
    object InboundSearch : Screen("inbound_search", "搜索导入")
    object InboundLogs : Screen("inbound_logs", "入库记录")
    object Settings : Screen("settings", "设置", Icons.Filled.Settings)
    object Tags : Screen("tags", "标签管理")
    object StatusCodes : Screen("status_codes", "状态编码管理")
    object Dictionaries : Screen("dictionaries", "字典管理")
    object ServerConfig : Screen("server_config", "服务器配置")
    object Scan : Screen("scan", "拍照识别")
    object RecognitionReview : Screen("recognition_review/{jobId}", "识别复核") {
        fun createRoute(jobId: String) = "recognition_review/$jobId"
    }
    object Export : Screen("export_flatlay", "导出平铺图")
    object Series : Screen("series", "系列视图")
    object SeriesDetail : Screen("series_detail/{seriesId}?name={name}", "系列详情") {
        fun createRoute(seriesId: String, name: String) =
            "series_detail/$seriesId?name=${Uri.encode(name)}"
    }
    object Catalogs : Screen("catalogs", "电子图鉴")
    object CatalogDetail : Screen("catalog_detail/{catalogId}?name={name}", "图鉴详情") {
        fun createRoute(catalogId: String, name: String) =
            "catalog_detail/$catalogId?name=${Uri.encode(name)}"
    }
    object Combos : Screen("combos", "组合包")
    object ComboEdit : Screen("combo_edit/{comboId}", "组合包编辑") {
        const val NEW_FLAG = "new"
        fun createRoute(comboId: String?) = "combo_edit/${comboId ?: NEW_FLAG}"
    }
    object Bundles : Screen("bundles", "捆")
    object BundleEdit : Screen("bundle_edit/{bundleId}", "捆编辑") {
        const val NEW_FLAG = "new"
        fun createRoute(bundleId: String?) = "bundle_edit/${bundleId ?: NEW_FLAG}"
    }
    object BundlePools : Screen("bundle_pools", "捆池管理")
    object BundlePoolEdit : Screen("bundle_pool_edit/{poolId}", "捆池编辑") {
        const val NEW_FLAG = "new"
        fun createRoute(poolId: String?) = "bundle_pool_edit/${poolId ?: NEW_FLAG}"
    }
    object Stats : Screen("stats", "统计")
    object Maintenance : Screen("maintenance", "识别与运维")
}

data class BottomNavItem(
    val screen: Screen,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val label: String
)

val bottomNavItems = listOf(
    BottomNavItem(Screen.Inventory, Icons.Filled.Inventory2, Icons.Outlined.Inventory2, "库存"),
    BottomNavItem(Screen.Outbound, Icons.AutoMirrored.Filled.Logout, Icons.AutoMirrored.Outlined.Logout, "出库"),
    BottomNavItem(Screen.Inbound, Icons.AutoMirrored.Filled.Assignment, Icons.AutoMirrored.Outlined.Assignment, "入库"),
    BottomNavItem(Screen.Settings, Icons.Filled.Settings, Icons.Outlined.Settings, "设置")
)
