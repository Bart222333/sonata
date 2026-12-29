import SwiftUI

/// 缺封面时的卡通占位封面。
/// 用艺人名优先、专辑/歌曲名兜底来产生稳定 seed，因此同一艺人的无封面歌曲保持同一角色，
/// 不同条目不会再全部显示相同图标。
extension Album {
    var hasArtistMetadata: Bool {
        !((artist ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
    }

    var artFallbackSeed: String {
        let value = (artist ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        return value.isEmpty ? name : value
    }
}

extension Song {
    var artFallbackSeed: String {
        let artistName = [artist, albumArtist]
            .compactMap { $0?.trimmingCharacters(in: .whitespacesAndNewlines) }
            .first { !$0.isEmpty }
        if let artistName { return artistName }
        let albumName = (album ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        return albumName.isEmpty ? title : albumName
    }

    var hasArtistMetadata: Bool {
        [artist, albumArtist]
            .compactMap { $0?.trimmingCharacters(in: .whitespacesAndNewlines) }
            .contains { !$0.isEmpty }
    }
}

struct PlaceholderCover: View {
    let seedText: String
    var cornerRadius: CGFloat = 10

    // Swift 的 String.hashValue 每次启动都会随机化；使用 FNV-1a 保证角色跨启动稳定。
    private var hash: UInt64 {
        seedText.lowercased().utf8.reduce(UInt64(14_695_981_039_346_656_037)) {
            ($0 ^ UInt64($1)) &* UInt64(1_099_511_628_211)
        }
    }
    private var palette: (Color, Color, Color, Color) {
        [
            (Color(hex: 0x5B8DEF), Color(hex: 0x2F5FC9), Color(hex: 0xFFD36E), Color(hex: 0x1C2740)),
            (Color(hex: 0xFF8A6B), Color(hex: 0xE0526B), Color(hex: 0xFFE08A), Color(hex: 0x3A2030)),
            (Color(hex: 0x4E9A7E), Color(hex: 0x2E6E5A), Color(hex: 0xF2D08B), Color(hex: 0x1B2E28)),
            (Color(hex: 0x9B6BFF), Color(hex: 0x6A3FD0), Color(hex: 0xFFC7E0), Color(hex: 0x2A1E40)),
            (Color(hex: 0x3DB8D1), Color(hex: 0x1E7F96), Color(hex: 0xFFE08A), Color(hex: 0x163038)),
            (Color(hex: 0xFFB44A), Color(hex: 0xE07A2F), Color(hex: 0xFFF1C9), Color(hex: 0x3A2814))
        ][Int(hash % 6)]
    }

    var body: some View {
        let p = palette
        ZStack {
            LinearGradient(colors: [p.0, p.1], startPoint: .topLeading, endPoint: .bottomTrailing)
            Circle().fill(p.2.opacity(0.18)).frame(width: 170, height: 170).offset(x: 58, y: -60)
            Circle().fill(.white.opacity(0.10)).frame(width: 115, height: 115).offset(x: -62, y: 73)
            character(ink: p.3, accent: p.2)
                .padding(18)
        }
        .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
    }

    @ViewBuilder
    private func character(ink: Color, accent: Color) -> some View {
        switch hash % 6 {
        case 0: Cat(ink: ink, accent: accent)
        case 1: Bear(ink: ink, accent: accent)
        case 2: Rabbit(ink: ink, accent: accent)
        case 3: Bird(ink: ink, accent: accent)
        case 4: Fox(ink: ink, accent: accent)
        default: Penguin(ink: ink, accent: accent)
        }
    }
}

private struct Cat: View {
    let ink: Color; let accent: Color
    var body: some View {
        ZStack {
            Triangle().fill(ink).frame(width: 62, height: 60).offset(x: -31, y: -38)
            Triangle().fill(ink).frame(width: 62, height: 60).rotationEffect(.degrees(54)).offset(x: 31, y: -38)
            Circle().fill(ink)
            Face(eye: .white, nose: accent, whiskers: true).padding(35)
        }
    }
}
private struct Bear: View {
    let ink: Color; let accent: Color
    var body: some View { ZStack { Circle().fill(ink).frame(width: 62).offset(x: -42, y: -43); Circle().fill(ink).frame(width: 62).offset(x: 42, y: -43); Circle().fill(ink); Circle().fill(accent).frame(width: 78, height: 56).offset(y: 18); Face(eye: ink, nose: ink).padding(35) } }
}
private struct Rabbit: View {
    let ink: Color; let accent: Color
    var body: some View { ZStack { Capsule().fill(ink).frame(width: 40, height: 110).offset(x: -39, y: -60); Capsule().fill(ink).frame(width: 40, height: 110).offset(x: 39, y: -60); Capsule().fill(accent).frame(width: 13, height: 72).offset(x: -39, y: -60); Capsule().fill(accent).frame(width: 13, height: 72).offset(x: 39, y: -60); Circle().fill(ink); Face(eye: .white, nose: accent).padding(35) } }
}
private struct Bird: View {
    let ink: Color; let accent: Color
    var body: some View { ZStack { Circle().fill(ink); Triangle().fill(accent).frame(width: 52, height: 40).rotationEffect(.degrees(90)).offset(x: 68, y: 4); Circle().fill(.white).frame(width: 28).offset(x: 22, y: -18); Circle().fill(ink).frame(width: 12).offset(x: 24, y: -18); Circle().fill(accent.opacity(0.7)).frame(width: 22).offset(x: -22, y: 17) } }
}
private struct Fox: View {
    let ink: Color; let accent: Color
    var body: some View { ZStack { Triangle().fill(ink).frame(width: 68, height: 70).offset(x: -34, y: -43); Triangle().fill(ink).frame(width: 68, height: 70).rotationEffect(.degrees(54)).offset(x: 34, y: -43); Circle().fill(ink); Ellipse().fill(.white.opacity(0.92)).frame(width: 112, height: 82).offset(y: 22); Face(eye: ink, nose: ink).padding(37) } }
}
private struct Penguin: View {
    let ink: Color; let accent: Color
    var body: some View { ZStack { Capsule().fill(ink).frame(width: 140, height: 180); Capsule().fill(.white).frame(width: 95, height: 114).offset(y: 22); Face(eye: ink, nose: accent).padding(40).offset(y: -5); Triangle().fill(accent).frame(width: 25, height: 20).rotationEffect(.degrees(180)).offset(y: 13) } }
}
private struct Face: View {
    let eye: Color; let nose: Color; var whiskers = false
    var body: some View { ZStack { HStack(spacing: 29) { Circle().fill(eye).frame(width: 18); Circle().fill(eye).frame(width: 18) }.offset(y: -11); Circle().fill(nose).frame(width: 15).offset(y: 18); if whiskers { HStack(spacing: 62) { Rectangle().fill(.white.opacity(0.8)).frame(width: 34, height: 2); Rectangle().fill(.white.opacity(0.8)).frame(width: 34, height: 2) }.offset(y: 22) } } }
}
private struct Triangle: Shape {
    func path(in rect: CGRect) -> Path { Path { p in p.move(to: CGPoint(x: rect.midX, y: rect.minY)); p.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY)); p.addLine(to: CGPoint(x: rect.minX, y: rect.maxY)); p.closeSubpath() } }
}
private extension Color {
    init(hex: UInt) { self.init(.sRGB, red: Double((hex >> 16) & 0xff) / 255, green: Double((hex >> 8) & 0xff) / 255, blue: Double(hex & 0xff) / 255, opacity: 1) }
}
