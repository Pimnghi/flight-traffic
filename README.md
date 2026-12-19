# FLight Traffic

**珠海公交查询 · Android 8.0+ · Kotlin · Jetpack Compose · Material 3**

输入「1路」查看两个运行方向，按站名查找途经线路，或从当前位置出发，比较不同换乘方案的步行距离和预计用时。

[1.0 源码发布页](https://github.com/Pimnghi/flight-traffic/releases/tag/v1.0) · [更新日志](CHANGELOG.md) · [高德配置](docs/amap-setup.md) · [珠海数据抽测](docs/zhuhai-coverage.md)

首页从上到下依次显示城市卡片、搜索、附近站点和换乘。点击城市名称可选择默认城市，点击珠海轮廓可打开地图。底部导航可切换首页、收藏和设置。

## 可以查什么

| 使用场景 | 可查看的信息 |
| --- | --- |
| 查线路 | 按编号或名称搜索，区分上下行方向，查看首末班、票价、站序及地图 |
| 找站点 | 按名称查站，核对同名站台的位置和途经线路 |
| 看附近 | 主动授权后单次定位，查看周边 1 公里内的站点和直线距离 |
| 规划换乘 | 选择起终点，比较上下车站、换乘次数、步行距离和预计行程时间 |
| 再次查询 | 从本机收藏、搜索历史和缓存中找回常用线路与站点 |

目前仅支持广东省珠海市。首末班和行程估算仅供参考，部分线路可能缺少票价或轨迹。应用不提供实时车辆位置、到站倒计时或剩余站数预测。

## 首次体验

**公开发布页仅提供源码，没有可安装的 APK。** 下载源码并解压，或克隆仓库后进入项目目录。

```sh
git clone https://github.com/Pimnghi/flight-traffic.git
cd flight-traffic
```

- **体验界面**　无需高德 Key，按下方步骤安装演示版。示例数据均带测试标记。
- **查询珠海公交**　按[接入指南](docs/amap-setup.md)登记包名和调试证书 SHA-1，在本机配置 `AMAP_DEBUG_KEY` 后运行普通 Debug 版。
- **仅使用本地缓存**　未配置 Key 时普通 Debug 版默认离线。全新安装没有预置线路，首次体验建议选演示版。

## 在 Android Studio 运行

1. 打开包含 `settings.gradle.kts` 的仓库根目录，使用项目自带的 Gradle Wrapper。安装 Android SDK Platform 37，选择 API 26 或更高版本的设备。
2. 等待 Gradle Sync 完成。普通调试版选择 `app` 和 Debug 变体，点击 Run。
3. 如需演示版，连接一台测试设备，在项目根目录使用 PowerShell 执行以下命令，安装完成后在设备上打开应用。演示版使用独立包名。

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

## 测试

1.0 正式签名包已在 API 37 模拟器上验证线路、站点、附近地图和换乘。其他 Android 版本及 ARM 真机尚未验证。详见[发布验收清单](docs/rc-checklist.md)。

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

第二条命令需要已解锁的测试设备。联网专项测试使用单独的仪器参数，运行前确认授权及配额。参见[珠海抽样与复测](docs/zhuhai-coverage.md)。不要用覆盖率抽样数据作为运营时刻表。

## 代码与数据

- `app/src/main/java/com/flight/traffic` 包含 Compose 页面、导航、ViewModel、领域模型和数据仓库。UI 通过 StateFlow 订阅状态。
- `app/src/amap/kotlin` 和 `app/src/offline/kotlin` 分别提供高德及离线实现。构建脚本按变体选择源码和依赖。
- SQLite 保存线路、站点、站序、收藏与历史。数据库访问在 IO 调度器上执行。搜索页显示最近浏览的五条记录，可进入「全部记录」查看完整历史。详见[数据库设计](docs/database.md)。
- 新增数据库版本时保留旧脚本，在 `app/src/main/assets/sql` 顺序添加迁移文件并同步更新 DatabaseHelper.VERSION。当前执行器按分号分隔语句。
- Preferences DataStore 保存偏好设置。功能边界参见[首版核对表](docs/feature-audit.md)。依赖及版本统一维护在 [Version Catalog](gradle/libs.versions.toml)。
