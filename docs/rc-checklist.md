# FLight Traffic 1.0 候选版验收

## 版本约定

默认 versionName 为 1.0，versionCode 为 1。内部候选按 1.0-rc.1、1.0-rc.2 递增，验收包追加 -qa。当前候选仅供内部侧载，保留版本码 1。首次向渠道上传前核对版本码，后续上传时递增，另行更新验收脚本的预期值。

| 构建 | 包名 | 签名与数据 |
|---|---|---|
| 普通 Debug | com.flight.traffic | 调试证书，按调试 Key 决定是否启用高德 |
| 演示 Debug | com.flight.traffic.demo | 调试证书，独立演示数据 |
| 候选 Release | com.flight.traffic | 优化、未签名，仅用于静态检查 |
| 候选 Acceptance | com.flight.traffic.qa | 优化、调试证书，可安装，独立数据 |

启用 rc 参数后，必须指定 withAmap，不读取 secrets.properties，禁止同时启用演示和正式签名。不要给日常调试配置永久添加 rc 参数。

## 生成和复核

使用 PowerShell 7 在仓库根目录执行。每次生成后立即导出，避免后一种构建覆盖前一种。相同候选序号与服务名的再次导出会覆盖该目录。

```powershell
foreach ($service in 'Offline', 'Amap') {
    $maps = ($service -eq 'Amap').ToString().ToLowerInvariant()
    .\gradlew.bat -Prc=1 -Pacceptance=true "-PwithAmap=$maps" :app:assembleRelease :app:assembleAcceptance :app:lintRelease :app:testDebugUnitTest
    if ($LASTEXITCODE) { throw '构建失败' }
    .\tools\Export-Candidate.ps1 -Candidate 1 -Service $service
    .\tools\Test-AcceptanceLaunch.ps1 -Serial emulator-5554 -Service $service -Apk "app/build/candidates/rc.1/$service/app-acceptance.apk"
}
```

启动脚本默认从 PATH 查找 adb，可通过 -Adb 指定路径。两套验收包互相覆盖。每个导出目录保留两份 APK、对应 R8 映射和 checks.json。重建前归档需要保留的文件，Gradle clean 会清理 build 目录。映射不随应用分发。

## RC1 检查范围

- [x] 检查应用源码的日志输出、测试探针和 Git 已跟踪的密钥文件。检查范围不含第三方 SDK 内部日志。
- [x] 核对清单入口、版本、包名、SDK、权限、定位硬件要求、高德 Key 空值、APK 对齐、验收包签名和 SHA-256。检查排除常见密钥文件名和 instrumentation 入口，不能代替完整安全审计。
- [x] 离线和高德验收包分别在 API 37 测试两次进程冷启动并检查首页入口。启动耗时仅用于诊断。
- [x] 核对 Lint。离线构建额外报告 10 项高德专用文案未使用，保留这些共享资源。其他警告包括依赖更新、ChromeOS ABI 和部分 Lifecycle 检查被跳过。

## 正式发布前待办

- [ ] 在 API 26、31、34、36 和 ARM 真机完成兼容性、权限、后台恢复与覆盖安装测试。
- [ ] 确认发布密钥库、最终分发证书 SHA-1 和高德授权。移除 rc 参数，遵循[正式验收流程](release-acceptance.md)验证签名。
- [ ] 在授权设备上验证正式包的地图、站点、线路、换乘和定位，核对隐私政策、缓存许可及服务配额。
- [ ] 复核[已知限制](../CHANGELOG.md)，确认剩余 Lint 风险及渠道要求，再决定是否发布。
