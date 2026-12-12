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
                .tint(Color(red: 0.29, green: 0.90, blue: 0.54))
        }
    }
}

// MARK: - Theme

extension Color {
    static let sonataBackground = Color(red: 0.055, green: 0.055, blue: 0.055)
    static let sonataSurface = Color(red: 0.12, green: 0.12, blue: 0.12)
    static let sonataSurfaceHigh = Color(red: 0.15, green: 0.15, blue: 0.15)
    static let sonataAccent = Color(red: 0.29, green: 0.90, blue: 0.54)
    static let sonataTextSecondary = Color(white: 0.71)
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