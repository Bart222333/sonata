import SwiftUI

@main
struct SonataApp: App {
    @StateObject private var store = ServerStore.shared
    @StateObject private var playback = PlaybackManager.shared

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(store)
                .environmentObject(playback)
                .preferredColorScheme(.dark)
                .tint(.sonataAccent)
        }
    }
}

// MARK: - Theme

extension Color {
    // 低饱和森林绿主题：深炭黑底 (#0D1110) + 森林绿 (#4E9A7E)
    static let sonataBackground = Color(red: 0.051, green: 0.067, blue: 0.063)
    static let sonataSurface = Color(red: 0.102, green: 0.133, blue: 0.122)
    static let sonataSurfaceHigh = Color(red: 0.133, green: 0.176, blue: 0.161)
    static let sonataAccent = Color(red: 0.306, green: 0.604, blue: 0.494)
    static let sonataTextSecondary = Color(red: 0.620, green: 0.690, blue: 0.659)
}

struct RootView: View {
    @EnvironmentObject private var store: ServerStore

    var body: some View {
        Group {
            if store.client != nil {
                MainTabView()
            } else {
                ServerSetupView()
            }
        }
        .background(Color.sonataBackground.ignoresSafeArea())
    }
}

struct MainTabView: View {
    @EnvironmentObject private var playback: PlaybackManager
    @State private var showFullScreenPlayer = false

    var body: some View {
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
        .fullScreenCover(isPresented: $showFullScreenPlayer) {
            FullPlayerView(onDismiss: { showFullScreenPlayer = false })
        }
    }
}