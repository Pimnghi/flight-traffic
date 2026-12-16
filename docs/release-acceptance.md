# Phase 5.4 发布验收

## 构建与隔离

使用 PowerShell 7 和本机 Android SDK。脚本默认从 ANDROID_HOME 或 local.properties 查找 SDK，使用已安装的最高稳定版 Build Tools。以下示例在仓库根目录执行。

```powershell
.\gradlew.bat -Pacceptance=true -PwithAmap=true :app:assembleAcceptance :app:assembleRelease
.\tools\Test-TrafficApk.ps1 -Apk app/build/outputs/apk/release/app-release-unsigned.apk -Mode Unsigned -Service Amap
.\tools\Test-AcceptanceLaunch.ps1 -Serial emulator-5554 -Service Amap -Adb "$env:ANDROID_HOME/platform-tools/adb.exe"
```

离线版将 withAmap 改为 false，并将两个脚本的 Service 改为 Offline。两种服务共用输出路径，每次构建后先验收或复制 APK 和对应的 mapping.txt。Android Studio 默认不启用 acceptance，日常同步无需开启该参数。

验收版沿用 Release 的优化规则，独立包名为 com.flight.traffic.qa，版本名带 -qa。使用本机调试证书，禁用演示、调试及高德 Key。验收脚本会覆盖安装同签名的验收版，保留其本地数据，连续两次停止并冷启动该包。设备需解锁，首页的线路与站点入口均出现才算通过。脚本不操作正式包。验收版禁止分发。

## 检查范围

- 核对包名、启动入口、最低 API 26、目标 API 37、权限、调试标志、定位硬件可选性、高德元数据、ABI 和 APK 16 KB 对齐。Unsigned 只检查包内容，不验证证书。
- 进入高德验收版的地图、搜索和附近站点，确认缺少 Key 时提示明确。输入测试词后选择仅查本地缓存。核对隐私说明和关于页面，确认没有申请后台定位。
- 冷启动回归需保留。曾发生 R8 把 Kotlin 序列父类与子类分到不同包导致 IllegalAccessError，系统启动命令仍返回成功。app/proguard-rules.pro 保留 Kotlin 包名。排查时使用同一次构建的映射。
- 每个目标 API 单独运行验收脚本并记录结果。强制停止只针对验收包。无定位硬件场景还需在对应设备验证站名查询和手选换乘端点。

## Phase 5.5 性能采样

在冷启动脚本后追加 `-Runs 5`。使用同一个 API 37 模拟器、同一份离线验收数据，等待 Gradle 和仪器测试结束，依次安装旧包和新包。每次停止进程，记录系统 am start -W 的 TotalTime，确认首页入口可见后采集 dumpsys meminfo 的 TOTAL PSS。耗时为零或缺失时留空，不计入中位数。

| 离线验收包 | 启动时间样本（毫秒） | 启动中位数 | 首页 PSS 中位数（KiB） | APK 字节 |
|---|---|---:|---:|---:|
| Phase 5.4 | 516、364、356、548、412 | 412 | 34440 | 1944604 |
| Phase 5.5 | 310、327、434、459、386 | 386 | 34387 | 1943480 |

样本量小，区间重叠。系统启动耗时不代表首页数据加载完成时间。上述数据不能用于推断真机提速或地图内存泄漏。首页历史使用已有 history_by_time 索引及 LIMIT 3，完整历史保留在 SQLite。

## 正式分发前

### 1.0（1）正式签名验收记录 · 2026-12-16

在独立 API 37 模拟器安装签名包，未覆盖日常调试数据。测试使用珠海模拟坐标。搜索「1」返回香洲与青茂口岸总站之间的双向 1 路。附近地图加载底图和站点标记，光明街站点查询显示 7 条途经线路。拼音 gongbei 未匹配，中文「拱北口岸总站」匹配成功，从模拟位置查询返回 3 个方案。结果仅代表本次抽测。

Debug 单元测试 30 项通过。Release Lint 为 0 错误、5 警告，涉及 Lifecycle 检查跳过、依赖版本与 ChromeOS ABI。其他系统版本、真机及渠道重签包未测。未上传发布。

实测 APK SHA-256 为 `7A49DCA86D762508B4191DCE1E2445F6FEADEE5AC15DB9286AFD52338C7387B8`。

### 构建与归档

在项目根目录执行，构建成功后立即归档同一次生成的 APK 和 mapping.txt。输出在 app/build/distribution/版本名/APK哈希/，执行 clean 前另行备份，仅分发 APK。

```powershell
.\gradlew.bat --no-configuration-cache -PwithAmap=true -PsignRelease=true :app:assembleRelease :app:testDebugUnitTest :app:lintRelease
if ($LASTEXITCODE) { throw '构建失败' }
.\tools\Export-Distribution.ps1 -ExpectedSha1 $env:FLIGHT_RELEASE_SHA1
```

按[签名配置](amap-setup.md)构建，不启用 acceptance。将高德控制台登记的最终证书 SHA-1 写入当前终端的 FLIGHT_RELEASE_SHA1，再检查最终分发 APK。该变量仅用于核对公开指纹。

```powershell
.\tools\Test-TrafficApk.ps1 -Apk app/build/outputs/apk/release/app-release.apk -Mode Distribution -Service Amap -ExpectedSha1 $env:FLIGHT_RELEASE_SHA1
```

Distribution 检查签名、登记指纹和 Key 是否存在。还需在授权设备用正式签名验证高德服务鉴权、地图、线路、站点、附近和换乘。正式包与调试包同名，签名不同，建议用独立设备保留已有调试数据。不要提交真实凭据、APK、映射或日志。
