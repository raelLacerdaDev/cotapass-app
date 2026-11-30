import SwiftUI

struct NightSky {
    private let dark: Bool

    static let ink = Color(red: 22 / 255, green: 40 / 255, blue: 66 / 255)
    static let navy = Color(red: 27 / 255, green: 54 / 255, blue: 93 / 255)
    static let blue = Color(red: 220 / 255, green: 232 / 255, blue: 247 / 255)
    static let alert = Color(red: 229 / 255, green: 184 / 255, blue: 168 / 255)
    static let alertInk = Color(red: 94 / 255, green: 40 / 255, blue: 22 / 255)

    init(_ scheme: ColorScheme) {
        dark = scheme == .dark
    }

    var background: Color {
        dark ? Color(red: 18 / 255, green: 23 / 255, blue: 32 / 255)
             : Color(red: 248 / 255, green: 246 / 255, blue: 240 / 255)
    }

    var card: Color {
        dark ? Self.blue : Color(red: 239 / 255, green: 236 / 255, blue: 228 / 255)
    }

    var accent: Color { dark ? Self.blue : Self.navy }
    var onAccent: Color { dark ? Self.navy : .white }
    var fieldPrompt: Color { accent.opacity(0.78) }

    static func heading(_ size: CGFloat, relativeTo style: Font.TextStyle) -> Font {
        .custom("Fraunces-9ptBlack", size: size, relativeTo: style)
    }

    static func text(_ size: CGFloat = 15, relativeTo style: Font.TextStyle = .body) -> Font {
        .custom("PlusJakartaSans-Regular", size: size, relativeTo: style)
    }
}

struct NightSkyNotice: View {
    let message: String
    var isError = false
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        Text(message)
            .font(NightSky.text())
            .foregroundStyle(isError ? NightSky.alertInk : NightSky.ink)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(14)
            .background(isError ? NightSky.alert : NightSky(scheme).card, in: RoundedRectangle(cornerRadius: 14))
    }
}

struct NightSkyButtonStyle: ButtonStyle {
    let theme: NightSky
    @Environment(\.isEnabled) private var enabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(NightSky.text())
            .foregroundStyle(theme.onAccent)
            .frame(maxWidth: .infinity, minHeight: 48)
            .padding(.horizontal, 12)
            .background(theme.accent, in: RoundedRectangle(cornerRadius: 16))
            .opacity(enabled ? (configuration.isPressed ? 0.8 : 1) : 0.45)
    }
}

struct NightSkyTextButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var enabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .frame(minWidth: 44, minHeight: 44)
            .contentShape(Rectangle())
            .foregroundStyle(.tint)
            .opacity(enabled ? (configuration.isPressed ? 0.7 : 1) : 0.45)
    }
}

enum TripDates {
    static let utc = TimeZone(secondsFromGMT: 0)!
    static let daySeconds = 86_400.0
    static var calendar: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = utc
        return calendar
    }

    static func date(_ day: Int64) -> Date {
        Date(timeIntervalSince1970: Double(day) * daySeconds)
    }

    static func epochDay(_ date: Date) -> Int64 {
        Int64(floor(date.timeIntervalSince1970 / daySeconds))
    }

    static func today() -> Date {
        let components = Calendar(identifier: .gregorian).dateComponents([.year, .month, .day], from: Date())
        return calendar.date(from: components) ?? Date()
    }

    static func label(_ day: Int64) -> String {
        let formatter = DateFormatter()
        formatter.calendar = calendar
        formatter.timeZone = utc
        formatter.locale = Locale(identifier: "pt_BR")
        formatter.dateStyle = .medium
        return formatter.string(from: date(day))
    }
}
