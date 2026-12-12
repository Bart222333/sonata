# Sonata 项目总结

> Musiver 风格的自托管音乐客户端，原生双端实现，对接 Subsonic API。
> 生成日期：2025-12-12

## 一、项目定位

参照对 Musiver APK（v2.0.1）的逆向分析结论构建的自托管音乐播放器：

- **Musiver 架构**：Kotlin + Jetpack Compose UI；核心逻辑为 Rust + UniFFI（25MB 原生库）；Media3 + 自带 FFmpeg 播放；支持 Navidrome / Jellyfin / Emby / 飞牛 FnOS 多协议
- **Sonata 策略**：先做纯原生的 Subsonic 协议最小可用版（MVP），双端各自原生实现，UI 对标 Musiver 的精致感

## 二、技术栈

| 平台 | 技术 |
|---|---|
| Android | Kotlin 2.0 · Jetpack Compose · Material 3（深色主题）· Media3 ExoPlayer · OkHttp · Coil · DataStore |
| iOS | Swift 5.9 · SwiftUI · AVFoundation（AVQueuePlayer）· MediaPlayer 锁屏控制 · XcodeGen 管理工程 |
| 协议 | Subsonic API v1.16.1（Navidrome / Gonic / Airsonic 兼容），Basic Auth + token（md5(password+salt)）双认证 |

## 三、当前进度

### ✅ 已完成

**Android 端**（`android/`，可构建可安装）
- 多服务器管理：添加、连接测试（ping 验证）、切换、删除、断开
- 首页：最近添加 / 常播放 / 已收藏 三分区横滑
- 曲库：专辑网格 + 艺术家列表；艺术家详情（自动过滤名下专辑）
- 专辑详情：渐变头图 + 曲目列表 + 播放/随机播放
- 搜索：歌曲 / 专辑 / 艺术家分区结果
- 播放：Media3 前台服务（通知栏/锁屏控制）、迷你播放条、全屏播放页
- 歌词：标准 LRC + Navidrome 结构化歌词，滚动 + 当前行高亮
- 深色主题（Musiver 式近黑背景 + 绿色高亮），已真机（三星）验证无崩溃

**iOS 端**（`ios/`，代码完成，待 Xcode 编译验证）
- SubsonicClient：actor 封装，JSONSerialization 容错解析（应对服务器类型不一致）
- 播放：AVQueuePlayer + MPNowPlayingInfoCenter / MPRemoteCommandCenter 锁屏控制，后台音频
- 全套 UI 与 Android 端对齐：服务器配置、首页、曲库、搜索、专辑详情、全屏播放 + 歌词
- XcodeGen `project.yml` 已验证可生成工程；Swift 语法检查通过

**工程化**
- Git 仓库：https://github.com/Bart222333/sonata （私有）
- 本机 JDK 17 + Gradle 8.9 wrapper，`./gradlew :app:assembleDebug` 一键出包

### ⏸ 暂缓（按用户决定）

- **iOS ipa 构建**：不装本机 Xcode，后续走云端编译（GitHub Actions macOS runner）
- 本机 Navidrome 测试服务器端到端验证（已计划未执行）

### 📋 待办

1. GitHub Actions 自动编译 Android APK（push 即出安装包）
2. 真机连接真实 Navidrome 服务器验证播放/歌词，按反馈打磨 UI
3. 云端 iOS 编译 workflow（XcodeGen + 签名方案）
4. 进阶功能（对标 Musiver，按需选择）：
   - 桌面歌词小组件 / 悬浮歌词
   - 离线下载与缓存策略
   - DLNA / Chromecast 投屏
   - 有声书模块
   - 多设备播放进度同步
   - 播放统计（收听计数、听歌排行）

## 四、目录结构

```
sonata/
├── README.md              # 构建说明
├── SUMMARY.md             # 本文件
├── android/
│   ├── build.gradle.kts   # AGP 8.5.2 + Kotlin 2.0.21
│   └── app/src/main/java/cn/sonata/app/
│       ├── data/          # Subsonic 客户端、模型、服务器配置存储
│       ├── playback/      # PlayerService（Media3 前台服务）
│       └── ui/            # Compose 界面（theme/screens/player/components）
└── ios/
    ├── project.yml        # XcodeGen 配置
    └── Sonata/
        ├── Models/        # 领域模型 + ServerStore
        ├── Services/      # SubsonicClient（actor）
        ├── Playback/      # PlaybackManager（AVPlayer + 锁屏控制）
        └── Views/         # SwiftUI 界面
```

## 五、关键技术决策

1. **先 Subsonic 单协议**：一套 API 通吃 Navidrome/Gonic/Airsonic，避免 Musiver 那样多协议并行的复杂度
2. **不做 Rust 核心层**：Musiver 用 Rust+UniFFI 是为了跨端共享核心，Sonata 双端各自原生实现更简单直接
3. **封面/流媒体 URL 带 token 参数**：iOS 的 AsyncImage / AVPlayer 无需注入 Header 即可加载
4. **容错解析**：Subsonic 服务器数字/字符串类型混乱是出了名的，两端都做了宽松解析
5. **深色强制主题**：音乐 App 统一深色质感，不跟随系统浅色模式

## 六、如何构建

```bash
# Android（本机）
cd android
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk

# iOS（需要 Xcode，暂缓）
cd ios
xcodegen generate && open Sonata.xcodeproj
```