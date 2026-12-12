# Sonata

Musiver 风格的自托管音乐客户端，原生双端实现，对接 Subsonic API（Navidrome、Gonic、Airsonic 等）。

## 项目结构

```
sonata/
├── android/   # Kotlin + Jetpack Compose + Media3
└── ios/       # Swift + SwiftUI + AVFoundation（XcodeGen 管理工程）
```

## Android 构建

```bash
cd android
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
./gradlew :app:assembleDebug
# 产物: app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## iOS 构建

需要先安装 Xcode（App Store），然后：

```bash
cd ios
xcodegen generate          # 从 project.yml 生成 .xcodeproj（已生成，改配置后需重新生成）
open Sonata.xcodeproj      # 在 Xcode 里选择你的免费 Apple ID 签名后 Run / Product > Archive
```

免费 Apple ID 签名说明：
- Xcode → Settings → Accounts 添加 Apple ID
- target 的 Signing & Capabilities 选 Personal Team
- 免费账号签的 App 有效期 7 天，过期后重新安装即可

## 功能（当前）

- 多服务器管理（保存、切换、连接测试）
- 首页：最近添加 / 常播放 / 已收藏
- 曲库：专辑网格、艺术家列表、艺术家详情
- 专辑详情：曲目列表、播放 / 随机播放
- 搜索：歌曲 / 专辑 / 艺术家
- 播放：队列、上下一曲、进度拖动、循环模式
- 歌词：LRC 与 Navidrome 结构化歌词，滚动高亮
- 锁屏 / 控制中心控制（iOS）；通知栏 + 前台服务（Android）

## 技术要点

- Subsonic API v1.16.1，Basic Auth + token（md5(password+salt)）双认证方式
- 封面与流媒体 URL 均带 token 参数，iOS 可直接给 AsyncImage / AVPlayer 使用
- 对 Subsonic 服务器数字/字符串类型不一致的问题做了容错解析