# 高德 Android SDK 接入准备

## 当前状态

2026-12-15 核对。[地图更新日志](https://lbs.amap.com/api/android-sdk/changelog/3d)已列出 11.3.300，[Maven Central 合包元数据](https://repo.maven.apache.org/maven2/com/amap/api/3dmap-location-search/maven-metadata.xml)当时的 release 为 `11.3.100_loc11.3.101_sea9.8.1`。按[官方远程依赖说明](https://lbs.amap.com/api/android-sdk/guide/create-project/android-studio-create-project)使用 Maven Central，在版本目录锁定已下载验证的合包，避免动态版本以及单独引入重复的搜索或定位组件。

Debug 和 Release 分别根据对应 Key 是否非空自动启用高德。修改 Key 后请同步 Gradle。`-PwithAmap=false` 强制离线且不读取密钥，`-PwithAmap=true` 强制启用两种构建的高德依赖。点击首页珠海卡片与点击出行页「查询」分别征求同意，确认后才初始化对应服务并联网。未配置 Key 时仅显示提示。普通地图不申请定位权限。「定位查站」和换乘的「使用当前位置」使用 Android 原生前台定位，未调用高德定位组件。

## 申请与配置

1. 在项目根目录运行 `.\gradlew.bat :app:signingReport`，从 debug 变体获取当前机器的 SHA-1。不要复制其他机器的调试指纹。正式包使用最终分发 APK 的签名指纹，发布签名需要显式启用。
2. 按[高德获取 Key 指南](https://lbs.amap.com/api/android-sdk/guide/create-project/get-key)在控制台创建应用，添加 Android 平台 SDK Key。包名填写 `com.flight.traffic`，对应调试和发布签名分别登记。独立测试包名不适用。核对服务授权、配额、计费和缓存许可后再联调。
3. 根目录若无 `secrets.properties`，复制 `secrets.properties.example`。在本地填写 `AMAP_DEBUG_KEY`、`AMAP_RELEASE_KEY`，二者互不回退。暂时没有的值留空。不要将真实值写入模板、命令行、日志或 Git。
4. 检查 `git check-ignore -v secrets.properties`。清单使用 `com.amap.api.v2.apikey` 注入对应值。Key 会进入 APK 和构建中间产物，不能依靠本地文件保密替代平台包名和签名限制。不要分享含真实 Key 的构建缓存或测试包。

## Phase 5.3 高德发布包

普通 `:app:assembleRelease` 默认不签名。未配置发布 Key 时默认构建离线版。使用 `-PwithAmap=true` 可以验证高德版编译和打包，空 Key 的 APK 不能用于服务验收。

1. 在根目录复制 `keystore.properties.example` 为本机的 `keystore.properties`。填写既有发布密钥库的路径、密码、别名和密钥密码。Windows 路径使用正斜杠。密钥库放在仓库之外。
2. 确认 `git check-ignore keystore.properties secrets.properties` 同时列出两个文件。配置 `AMAP_RELEASE_KEY` 后执行以下命令。仅在显式启用签名时读取密钥库配置。

```powershell
.\gradlew.bat --no-configuration-cache -PsignRelease=true :app:checkAmapReleaseKey :app:assembleRelease
apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
```

3. 使用 Android SDK Build Tools 的 apksigner 核对证书 SHA-1。核对最终分发签名与高德控制台登记的签名、包名后，在授权设备验证地图和搜索。若渠道重新签名，以分发包为准。构建成功不能证明服务授权有效。

## 构建验证

```powershell
# 不需要 Key，检查合包编译、打包和公开方法签名
.\gradlew.bat -PwithAmap=true :app:assembleDebug :app:testDebugUnitTest

# 按变体单独检查本地配置，空值会报错，不会打印密钥
.\gradlew.bat -PwithAmap=true :app:checkAmapDebugKey
.\gradlew.bat -PwithAmap=true :app:checkAmapReleaseKey

# 恢复普通离线应用，两个构建共用 APK 输出路径
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

检查任务只判断是否非空，不验证服务端鉴权。即使没有 Key，合包也可以进行编译检查。此阶段不要分发高德构建。普通 Android Studio 运行保持默认配置。后续增加其他变体清单时需合并现有的 `src/amap/AndroidManifest.xml` 配置。

## 已验证与待验证

- 合包内地图 11.3.100、定位 11.3.101、搜索 9.8.1。下载的 JAR SHA-256 为 `4a3bf1c9863a8853908cb8a5c9d0bf274d894dc3affcf0e38009402c8c2387a6`。使用现有 AGP 9.5.3、Gradle 9.6.0、API 37 和 minSdk 26 完成 Debug 打包。
- 地图及定位原生库仅包含 arm64-v8a 和 armeabi-v7a。ARM64 两份 ELF 的 LOAD 段对齐均为 16384，APK 通过 `zipalign -c -P 16 4`。x86_64 模拟器不作为 ARM 实机验证依据。用户已在支持 ARM 翻译的 Medium_Phone 上验证底图加载、珠海初始视角、缩放拖动和重新打开。旋转恢复、发布混淆和 ARM 真机运行待验证。
- [公交线路与站点指南](https://lbs.amap.com/api/android-sdk/guide/map-data/bus)中的 BusLineSearch.searchBusLineAsyn 与 BusStationSearch.searchBusStationAsyn 存在。BusStationQuery 支持关键词与城市，不能据此认定支持坐标周边公交站搜索。该能力需另行验证官方接口。
- [公交路径规划指南](https://lbs.amap.com/api/android-sdk/guide/route-plan/bus)示例使用 RouteSearch。当前包还提供 RouteSearchV2.calculateBusRouteAsyn。方法存在不代表账号有权调用，也不能证明珠海数据覆盖。正式适配前需验证方向 ID、站序、字段缺失和单位。
- [初始化与隐私要求](https://lbs.amap.com/api/maps-sdk-for-android/guide/create-project/dev-attention)已核对，创建 MapView 前依次调用 updatePrivacyShow 和 updatePrivacyAgree。签名测试仅检查 MapView 构造器、MapsInitializer 和 ServiceSettings 的 updatePrivacyShow / updatePrivacyAgree 等公开方法。不得把打开说明或勾选应用偏好当成同意。下一步参见[接入检查清单](phase4-readiness.md)。

## Phase 4.3 珠海线路验证

2026-12-15 在 Medium_Phone 的 Debug 包中用「1路」进行授权查询。高德结果弹窗显示多个方向，包括香洲与青茂口岸总站之间的双向结果。关键词检索会包含相关线路，不能把整页都标成 1 路。仅验证本次搜索和结果展示，不代表全市覆盖或站序、班次完整。

出行页及搜索页的按钮和键盘提交使用相同的查询路径。「查询」确认后通过 ServiceSettings 完成隐私设置，在 IO 线程调用 BusLineSearch.searchBusLine，保留供应商 ID 及起终点。在线摘要仅在当前页面展示，不写入演示库或线路缓存，不覆盖后续详情的站序。

LineSearchTest 的联网用例默认跳过。只有用户明确授权后才可向 instrumentation 传入 consentZhuhaiLineProbe=yes。断言限定为在线弹窗专用标记，避免读到出行页收藏。

## Phase 4.4 线路详情

点击在线结果后按高德线路 ID 查询扩展详情。仅当本页存在唯一同名、不同 ID、起终点反向的候选时提供切换，不自动配对环线。缺失的班次与票价显示为暂无。没有有效轨迹时不以站点直线代替。线路地图需另行同意，站点标记遵循设置页开关。

使用正式库按城市、来源、线路 ID 和方向保存详情与站序。缺少站点标识、名称或不足两站时不写入。请求失败时尝试读取同一方向的缓存。轨迹仅在内存中使用。收藏页与出行页共用正式库，可离线查看已收藏线路的站序。

Medium_Phone 上验证了珠海 1 路双向详情、方向切换和地图加载，不推断其他线路覆盖情况。联网测试 authorizedLineDetails 默认跳过，仅在授权后传入 consentLineDetails=yes。

## Phase 4.5 公交站点

在「查站点」中输入名称并点击「查询」。用户确认后，使用 BusStationQuery 和 BusStationSearch 在 IO 线程查询。按城市、来源和站点 ID 区分站台，不按名称合并。线路详情中的「站点详情」使用站名查询首页，并按原始站点 ID 匹配。无法确认时仅展示当前线路，提示结果不完整。查看地图需单独同意，无需定位权限。

SQLite 保存打开过的站点及收藏。高德线路摘要不能证明完整站序，故不将摘要写成 route_stops 关联。收藏中的站点仅列出本机已缓存完整站序的关联线路。再次在线查询可以查看供应商返回的途经线路。

2026-12-15 使用 Medium_Phone 验证香洲站、站点地图、关联线路详情与返回流程。该样本不能代表全部站点覆盖。StationSearchTest 默认不发起网络请求，仅在明确获准时传入 stationProbe=yes 验证。

## Phase 4.6 附近站点

仅高德构建声明 ACCESS_COARSE_LOCATION 和 ACCESS_FINE_LOCATION。打开附近页不会定位。每次确认后使用 LocationManagerCompat 获取单次前台位置，优先系统融合提供者，失败时尝试允许的 GPS 或网络提供者。停止页面时取消定位，不申请后台权限。上次查询仅保留在内存，首页显示上次定位状态。大致位置可能导致最近站点与实际不同。

使用高德 CoordinateConverter 将系统 GPS 坐标转换到地图坐标系。通过 [POI 周边检索](https://lbs.amap.com/api/android-sdk/guide/map-data/poi) 查询 150700 类别，限定珠海，单页最多 25 条。结果按行政区代码和 1 公里直线距离过滤、去重、排序，不代表步行距离或所有站点。外层经纬度范围只排除明显异地坐标，不用于确认行政区归属。

POI ID 不作为公交站点 ID。点击「核对站台」后按站名查询，用户选择站台后才使用公交站点详情与收藏。地图的蓝色标记为本次参考位置。系统报告的模拟位置和常见 Android 模拟器标注为模拟位置。

NearbyDeviceTest 联网验证需获得明确授权，使用珠海模拟位置、模拟器前台权限及参数 nearbyProbe=yes。模拟坐标与直线距离仅用于验证查询链路。默认测试不会发送定位请求。

## Phase 4.7 公交换乘

在高德版「换乘」页确认隐私说明后选择起终点。站名仅在提交搜索时发送，候选列表使用高德站点查询第一页中具备有效坐标的站点。可单独授权「使用当前位置」获取一次前台位置，复用附近页的坐标转换，不触发周边 POI 检索。起终点和方案只在页面会话中保留。离线版保留本地站点选择与交换，不发送请求或生成模拟方案。

使用 [RouteSearchV2.BusRouteQuery](https://a.amap.com/lbs/static/unzip/Android_Map_Doc/Search/com/amap/api/services/route/RouteSearchV2.BusRouteQuery.html) 在珠海市内按默认策略规划，不额外启用夜班车。预计时长由秒向上取整到分钟，步行距离按米取整。每个乘车段取第一条备选线路，换乘次数按乘车段数减一计算。排除包含出租车、铁路或缺少有效乘车段的方案。地图单独授权，仅绘制 SDK 提供的有效步行和乘车轨迹，缺段不补直线。

Medium_Phone 上已验证香洲至青茂口岸总站的直达方案、模拟位置起点，以及珠海渔女至横琴口岸的换乘方案。结果随查询条件变化，不表示实时车辆信息。TransitPlanTest 联网用例默认跳过。明确授权后，planProbe=yes 用于直达及模拟定位，changeProbe=yes 用于换乘验证。前者需要珠海模拟位置和模拟器前台定位授权。

## Phase 4.8 数据模式和查询入口

| Debug 构建 | 应用 ID | 数据 |
|---|---|---|
| 默认，有调试 Key | com.flight.traffic | 高德查询与真实 SQLite 缓存 |
| 默认，无调试 Key 或 -PwithAmap=false | com.flight.traffic | 仅真实 SQLite 缓存 |
| -Pdemo=true | com.flight.traffic.demo | 独立测试数据，无高德依赖 |

演示开关只影响 Debug，优先于高德开关。可用 `.\gradlew.bat -Pdemo=true :app:installDebug` 单独安装。旧版 search_demo.db 不迁入正式库，也不会自动删除。Release 始终禁用演示数据。

出行页、搜索页的按钮、键盘和历史重查共用「查询」。高德版每次联网前确认，可改选「仅查本地缓存」。第一页请求失败时展示错误和已有缓存，翻页失败只重试当前页。详情优先使用对应来源。收藏和出行页常用线路从真实缓存打开，只有再次选择在线查询并确认后才发送搜索请求。缓存不包含地图轨迹和未打开过的线路详情。

出行页和搜索页获得查询结果（含空结果）后记录城市、类型、关键词、时间。同一查询翻页、重试不重复记录，取消确认不写入。附近站台核对和换乘输入不写入。隐藏出行页历史不停止记录。联网测试 UnifiedSearchTest 使用独立内存库和独立 ViewModel 作用域，只有明确获准后才传入 unifiedProbe=yes。

## Phase 5.1 公交缓存

默认以设备时间计算，满 7 天或时间戳在未来的记录会提示更新。应用不会因过期自动联网或删除记录。打开缓存详情后可点「更新缓存」，阅读隐私说明并确认后才会联网。线路按原 ID 查询，站点按名称查询并在首页结果中核对原站点 ID。未匹配或请求失败时保留原缓存。刷新不写入搜索历史。搜索 SDK 的连接和读取超时分别设为 8 秒和 12 秒，两者均为分阶段限制。

设置页按当前城市和来源统计线路与站点记录数。可选择清理过期缓存或全部未使用缓存。事务会保留收藏线路、收藏站点、保留线路的沿途站点以及全部搜索历史，因此清理后仍可能有过期记录。SQLite 可复用释放的空间，文件大小未必立即减小。沿用数据库版本 1，无需迁移。
