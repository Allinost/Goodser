# Android 无真机测试

## 运行

```bash
cd Goodser/android
./gradlew :app:testDebugUnitTest
```

Windows：

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

报告：`app/build/reports/tests/testDebugUnitTest/index.html`

这组测试是纯 JVM 测试，不需要真机、模拟器或 Android SDK 设备。

## 覆盖范围

| 测试 | 覆盖 |
|---|---|
| `RecognitionModelsTest` | 解析真实后端识别响应：顶层 `items`、`alternatives`、`item_ids`、`_id` 兼容、候选名回退 |
| `RecognitionReviewViewModelTest` | 加载复核数据、过滤无商品候选、选择候选确认、数量下限、apply 请求体、apply 失败 |
| `ScanViewModelTest` | 未选库存拦截、识别成功、识别失败 |
| `ExportViewModelTest` | 加载商品、多选/全选、数量、样式选项、提交请求体、结果链接 |

## 设计说明

- ViewModel 通过构造函数注入 Repository（`@JvmOverloads` 保留无参构造，Compose `viewModel()` 不受影响）。
- Repository 为 `open class`，测试用内存 Fake 覆盖网络调用，不依赖后端。
- `MainDispatcherRule` 把 `Dispatchers.Main` 换成测试调度器，`viewModelScope` 可在 JVM 上同步执行。

## 真机测试前

真机联调仍需要：
- 后端地址（设置页配置）；
- 视觉服务可达（`POST /recognitions`）；
- 相机权限。

无真机阶段建议先跑上面的 JVM 测试，再接真机做拍照、上传、导出的人工回归。
