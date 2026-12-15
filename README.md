# FLight Traffic

面向珠海的原生 Android 公交查询应用。支持查询线路、站点、附近公交、换乘方案，以及管理收藏、搜索历史和缓存。首末班与行程估算仅供参考，不提供车辆实时位置或到站倒计时。

## 在 Android Studio 运行

1. 打开包含 `settings.gradle.kts` 的仓库根目录，使用项目自带的 Gradle Wrapper。安装 Android SDK Platform 37，选择 API 26 或更高版本的设备。
2. 等待 Gradle Sync 完成，选择 `app` 和 Debug 变体。未配置调试 Key 时默认使用本地缓存，新安装的离线版没有预置公交数据。
3. 需要查看示例时，连接一台测试设备，在项目根目录使用 PowerShell 运行以下命令。演示版使用独立包名和标注的测试数据。

```powershell
.\gradlew.bat -Pdemo=true :app:installDebug
```

## 构建选择

| 用途 | Gradle 参数及任务 | 包名 |
|---|---|---|
| 强制离线 | `-PwithAmap=false :app:assembleDebug` | `com.flight.traffic` |
| 高德调试 | `-PwithAmap=true :app:checkAmapDebugKey :app:assembleDebug` | `com.flight.traffic` |
| 界面演示 | `-Pdemo=true :app:assembleDebug` | `com.flight.traffic.demo` |
| 无 Key 优化验收 | `-Pacceptance=true -PwithAmap=true :app:assembleAcceptance` | `com.flight.traffic.qa` |

将参数接在 `.\gradlew.bat` 后执行。离线与高德 Debug 共用应用数据和输出路径。高德原生库包含 arm64-v8a 和 armeabi-v7a，测试设备需支持相应 ABI。APK 位于 `app/build/outputs/apk/`。

按[高德配置说明](docs/amap-setup.md)在本机配置 `secrets.properties`。调试和发布 Key 分开管理。不要提交密钥、签名材料或含密钥的构建产物。普通 Release 默认未签名，发布前按[验收流程](docs/release-acceptance.md)核对最终 APK。

## 内部候选版本

参见[首版更新日志](CHANGELOG.md)和[发布前清单](docs/rc-checklist.md)。默认构建不启用候选版本号。

## 测试

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

第二条命令需要已解锁的测试设备。联网专项测试使用单独的仪器参数，运行前确认授权及配额。参见[珠海抽样与复测](docs/zhuhai-coverage.md)。不要用覆盖率抽样数据作为运营时刻表。

## 代码与数据

- `app/src/main/java/com/flight/traffic` 包含 Compose 页面、导航、ViewModel、领域模型和数据仓库。UI 通过 StateFlow 订阅状态。
- `app/src/amap/kotlin` 和 `app/src/offline/kotlin` 分别提供高德及离线实现。构建脚本按变体选择源码和依赖。
- SQLite 保存线路、站点、站序、收藏与历史。数据库访问在 IO 调度器上执行。首页只加载最近三条历史，完整历史可在搜索页查看。详见[数据库设计](docs/database.md)。
- 新增数据库版本时保留旧脚本，在 `app/src/main/assets/sql` 顺序添加迁移文件并同步更新 DatabaseHelper.VERSION。当前执行器按分号分隔语句。
- Preferences DataStore 保存偏好设置。功能边界参见[首版核对表](docs/feature-audit.md)。依赖及版本统一维护在 [Version Catalog](gradle/libs.versions.toml)。
