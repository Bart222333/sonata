import SwiftUI

@main
struct SonataApp: App {
    @StateObject private var store = ServerStore.shared
    @StateObject private var playback = PlaybackManager.shared
    @StateObject private var theme = ThemeManager.shared

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(store)
                .environmentObject(playback)
                .environmentObject(theme)
                .preferredColorScheme(theme.preferredColorScheme)
                .tint(theme.palette.primary)
        }
    }
}

// MARK: - 5 套 Google Material 3 主题体系（与 Android 端对齐）

enum AppThemeMode: String, CaseIterable, Identifiable {
    case forestDark = "forest_dark"
    case system = "dynamic"
    case googleLight = "google_light"
    case googleDark = "google_dark"
    case warmAmber = "warm_amber"

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .forestDark: return "森林绿暗黑"
        case .system: return "跟随系统"
        case .googleLight: return "谷歌极简浅色"
        case .googleDark: return "谷歌深空蓝灰"
        case .warmAmber: return "暖岩琥珀"
        }
    }

    var subtitle: String {
        switch self {
        case .forestDark: return "经典低饱和森林绿 · 深炭黑"
        case .system: return "自动适配 iOS 系统浅色/深色外观"
        case .googleLight: return "Pixel 清透浅灰白 · 日间舒适"
        case .googleDark: return "Pixel 原生深灰 · 柔和谷歌蓝"
        case .warmAmber: return "黑胶复古暖暗 · 低蓝光护眼"
        }
    }

    var previewBg: Color {
        switch self {
        case .forestDark: return Color(hex: 0x0D1110)
        case .system: return Color(hex: 0x182026)
        case .googleLight: return Color(hex: 0xF8FAF9)
        case .googleDark: return Color(hex: 0x111318)
        case .warmAmber: return Color(hex: 0x141210)
        }
    }

    var previewAccent: Color {
        switch self {
        case .forestDark: return Color(hex: 0x6FD0AE)
        case .system: return Color(hex: 0x8AB4F8)
        case .googleLight: return Color(hex: 0x1F6E54)
        case .googleDark: return Color(hex: 0xA8C7FA)
        case .warmAmber: return Color(hex: 0xE8B878)
        }
    }
}

struct ThemePalette {
    let background: Color
    let surfaceLow: Color
    let surface: Color
    let surfaceHigh: Color
    let primary: Color
    let onPrimary: Color
    let primaryContainer: Color
    let onPrimaryContainer: Color
    let secondaryContainer: Color
    let onSecondaryContainer: Color
    let textPrimary: Color
    let textSecondary: Color

    static let forestDark = ThemePalette(
        background: Color(hex: 0x0D1110),
        surfaceLow: Color(hex: 0x141B19),
        surface: Color(hex: 0x19221F),
        surfaceHigh: Color(hex: 0x212D29),
        primary: Color(hex: 0x6FD0AE),
        onPrimary: Color(hex: 0x003828),
        primaryContainer: Color(hex: 0x1C4B3B),
        onPrimaryContainer: Color(hex: 0xB7F0D9),
        secondaryContainer: Color(hex: 0x233A32),
        onSecondaryContainer: Color(hex: 0xCDE8DC),
        textPrimary: Color(hex: 0xE3EAE7),
        textSecondary: Color(hex: 0x9EB0A8)
    )

    static let googleLight = ThemePalette(
        background: Color(hex: 0xF8FAF9),
        surfaceLow: Color(hex: 0xF1F5F3),
        surface: Color(hex: 0xEBF0ED),
        surfaceHigh: Color(hex: 0xE3EAE6),
        primary: Color(hex: 0x1F6E54),
        onPrimary: Color(hex: 0xFFFFFF),
        primaryContainer: Color(hex: 0xC7EEDB),
        onPrimaryContainer: Color(hex: 0x072117),
        secondaryContainer: Color(hex: 0xD4E8DF),
        onSecondaryContainer: Color(hex: 0x0D2018),
        textPrimary: Color(hex: 0x181C1B),
        textSecondary: Color(hex: 0x4A5550)
    )

    static let googleDark = ThemePalette(
        background: Color(hex: 0x111318),
        surfaceLow: Color(hex: 0x191C22),
        surface: Color(hex: 0x1E222A),
        surfaceHigh: Color(hex: 0x272C36),
        primary: Color(hex: 0xA8C7FA),
        onPrimary: Color(hex: 0x062E6F),
        primaryContainer: Color(hex: 0x284777),
        onPrimaryContainer: Color(hex: 0xD6E3FF),
        secondaryContainer: Color(hex: 0x2C3545),
        onSecondaryContainer: Color(hex: 0xDAE2F9),
        textPrimary: Color(hex: 0xE2E2E9),
        textSecondary: Color(hex: 0xA6ABB9)
    )

    static let warmAmber = ThemePalette(
        background: Color(hex: 0x141210),
        surfaceLow: Color(hex: 0x1C1815),
        surface: Color(hex: 0x231E1A),
        surfaceHigh: Color(hex: 0x2D2722),
        primary: Color(hex: 0xE8B878),
        onPrimary: Color(hex: 0x402B07),
        primaryContainer: Color(hex: 0x5A3F16),
        onPrimaryContainer: Color(hex: 0xFFDFB3),
        secondaryContainer: Color(hex: 0x3A3025),
        onSecondaryContainer: Color(hex: 0xF5E0C7),
        textPrimary: Color(hex: 0xEDE6DE),
        textSecondary: Color(hex: 0xB2A699)
    )
}

final class ThemeManager: ObservableObject {
    static let shared = ThemeManager()
    private let key = "sonata.theme.mode.v1"

    @Published var mode: AppThemeMode {
        didSet {
            UserDefaults.standard.set(mode.rawValue, forKey: key)
        }
    }

    private init() {
        let saved = UserDefaults.standard.string(forKey: key)
        self.mode = AppThemeMode(rawValue: saved ?? "") ?? .forestDark
    }

    var preferredColorScheme: ColorScheme? {
        switch mode {
        case .googleLight: return .light
        case .system: return nil
        case .forestDark, .googleDark, .warmAmber: return .dark
        }
    }

    var palette: ThemePalette {
        palette(for: UITraitCollection.current.userInterfaceStyle == .light ? .light : .dark)
    }

    func palette(for systemScheme: ColorScheme) -> ThemePalette {
        switch mode {
        case .forestDark: return .forestDark
        case .googleLight: return .googleLight
        case .googleDark: return .googleDark
        case .warmAmber: return .warmAmber
        case .system: return systemScheme == .light ? .googleLight : .googleDark
        }
    }
}

// MARK: - Legacy static color aliases (compat with existing references)

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255.0,
            green: Double((hex >> 8) & 0xFF) / 255.0,
            blue: Double(hex & 0xFF) / 255.0,
            opacity: alpha
        )
    }

    static var sonataBackground: Color { ThemeManager.shared.palette.background }
    static var sonataSurface: Color { ThemeManager.shared.palette.surface }
    static var sonataSurfaceHigh: Color { ThemeManager.shared.palette.surfaceHigh }
    static var sonataAccent: Color { ThemeManager.shared.palette.primary }
    static var sonataTextSecondary: Color { ThemeManager.shared.palette.textSecondary }
}

struct RootView: View {
    @EnvironmentObject private var store: ServerStore
    @EnvironmentObject private var theme: ThemeManager
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let p = theme.palette(for: colorScheme)
        Group {
            if store.client != nil {
                MainTabView()
            } else {
                ServerSetupView()
            }
        }
        .background(p.background.ignoresSafeArea())
    }
}

struct MainTabView: View {
    @EnvironmentObject private var playback: PlaybackManager
    @EnvironmentObject private var theme: ThemeManager
    @Environment(\.colorScheme) private var colorScheme
    @State private var showFullScreenPlayer = false

    var body: some View {
        let p = theme.palette(for: colorScheme)
        VStack(spacing: 0) {
            TabView {
                HomeView()
                    .tabItem { Label("首页", systemImage: "house.fill") }
                LibraryView()
                    .tabItem { Label("曲库", systemImage: "music.note.list") }
                SearchView()
                    .tabItem { Label("搜索", systemImage: "magnifyingglass") }
            }
            if playback.state.currentIndex >= 0 {
                MiniPlayerBar(onExpand: { showFullScreenPlayer = true })
            }
        }
        .background(p.background.ignoresSafeArea())
        .fullScreenCover(isPresented: $showFullScreenPlayer) {
            FullPlayerView(onDismiss: { showFullScreenPlayer = false })
        }
    }
}
