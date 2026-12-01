import SwiftUI

struct NightSky {
    private let dark: Bool

    static let ink = Color(red: 16 / 255, green: 35 / 255, blue: 62 / 255)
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

    var editorialCard: Color { field }
    var selectedCard: Color { dark ? Color(red: 23 / 255, green: 43 / 255, blue: 71 / 255) : Self.blue }
    var border: Color { quotaInk.opacity(dark ? 0.10 : 0.12) }
    var navigation: Color { dark ? Color(red: 16 / 255, green: 21 / 255, blue: 30 / 255) : Color(red: 244 / 255, green: 241 / 255, blue: 232 / 255) }
    var secondaryInk: Color { dark ? Color(red: 166 / 255, green: 180 / 255, blue: 200 / 255) : Color(red: 74 / 255, green: 85 / 255, blue: 101 / 255) }
    var field: Color { dark ? Color(red: 27 / 255, green: 35 / 255, blue: 48 / 255) : card }
    var quotaInk: Color { dark ? Color(red: 237 / 255, green: 242 / 255, blue: 248 / 255) : Self.ink }
    var quotaGradient: LinearGradient {
        LinearGradient(
            colors: dark
                ? [Color(red: 23 / 255, green: 43 / 255, blue: 71 / 255), Color(red: 21 / 255, green: 37 / 255, blue: 61 / 255), Color(red: 18 / 255, green: 29 / 255, blue: 47 / 255)]
                : [Self.blue, Color(red: 226 / 255, green: 236 / 255, blue: 250 / 255), Color(red: 232 / 255, green: 240 / 255, blue: 250 / 255)],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )
    }
    var accent: Color { dark ? Color(red: 138 / 255, green: 184 / 255, blue: 240 / 255) : Self.navy }
    var onAccent: Color { dark ? Color(red: 13 / 255, green: 27 / 255, blue: 46 / 255) : .white }
    var warningInk: Color { dark ? Self.alert : Self.alertInk }
    var fieldPrompt: Color { accent.opacity(0.78) }

    static func heading(_ size: CGFloat, relativeTo style: Font.TextStyle) -> Font {
        .custom("Fraunces-SemiBold", size: size, relativeTo: style)
    }

    static func text(_ size: CGFloat = 15, relativeTo style: Font.TextStyle = .body) -> Font {
        .custom("PlusJakartaSans-Regular", size: size, relativeTo: style)
    }
}

extension View {
    func nightSkyContent() -> some View {
        padding(.horizontal, 16)
            .frame(maxWidth: 600, alignment: .leading)
            .frame(maxWidth: .infinity)
    }
}

struct NightSkyIconButton: View {
    let icon: String
    let label: String
    var visualSize: CGFloat = 40
    let action: () -> Void
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        Button(action: action) {
            Image(systemName: icon)
                .font(.system(size: 18, weight: .semibold))
                .frame(width: visualSize, height: visualSize)
                .foregroundStyle(NightSky(scheme).accent)
                .background(NightSky(scheme).field, in: Circle())
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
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
            .onChange(of: message, initial: true) { _, value in
                if isError { AccessibilityNotification.Announcement(value).post() }
            }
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
            .background(theme.accent, in: Capsule())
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

struct NightSkyPanel<Content: View>: View {
    let title: String
    private let content: Content
    @Environment(\.colorScheme) private var scheme

    init(_ title: String, @ViewBuilder content: () -> Content) {
        self.title = title
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title)
                .font(NightSky.heading(21, relativeTo: .headline))
                .accessibilityAddTraits(.isHeader)
            content
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(NightSky(scheme).field, in: RoundedRectangle(cornerRadius: 22))
    }
}

struct NightSkySearchField: View {
    let label: String
    let identifier: String
    @Binding var value: String
    @FocusState private var focused: Bool
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let theme = NightSky(scheme)
        HStack(spacing: 10) {
            Image(systemName: "magnifyingglass")
                .foregroundStyle(theme.accent)
                .accessibilityHidden(true)
            TextField("", text: $value, prompt: Text(label).foregroundStyle(theme.secondaryInk))
                .textFieldStyle(.plain)
                .focused($focused)
                .submitLabel(.search)
                .onSubmit { focused = false }
                .frame(minHeight: 44)
                .contentShape(Rectangle())
                .accessibilityLabel(label)
                .accessibilityIdentifier(identifier)
                .font(NightSky.text())
        }
        .padding(.horizontal, 14)
        .background(theme.field, in: Capsule())
        .overlay { Capsule().strokeBorder(theme.secondaryInk.opacity(0.25)).allowsHitTesting(false) }
    }
}

struct NightSkyDivider: Shape {
    func path(in rect: CGRect) -> Path {
        let w = rect.width
        let h = rect.height
        var path = Path()
        let step = w / 10.5
        path.move(to: CGPoint(x: 0, y: h / 2))
        for index in 0..<10 {
            let start = CGFloat(index) * step
            let control = h / 2 + (index.isMultiple(of: 2) ? -5.0 : 5.0)
            path.addCurve(to: CGPoint(x: start + step, y: h / 2),
                          control1: CGPoint(x: start + step / 3, y: control),
                          control2: CGPoint(x: start + step * 2 / 3, y: control))
        }
        path.addQuadCurve(to: CGPoint(x: w, y: h / 2), control: CGPoint(x: w - step / 4, y: h / 2 - 4))
        return path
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

struct NightSkyToggleStyle: ToggleStyle {
    let theme: NightSky
    var inactiveTrack: Color? = nil

    func makeBody(configuration: Configuration) -> some View {
        Button {
            configuration.isOn.toggle()
        } label: {
            Capsule()
                .fill(configuration.isOn ? theme.accent : (inactiveTrack ?? theme.secondaryInk.opacity(0.36)))
                .frame(width: 48, height: 28)
                .overlay(alignment: configuration.isOn ? .trailing : .leading) {
                    Circle()
                        .fill(configuration.isOn ? theme.onAccent : theme.background)
                        .frame(width: 20, height: 20)
                        .padding(.horizontal, 4)
                }
                .frame(minHeight: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityRepresentation {
            Toggle(isOn: configuration.$isOn) { configuration.label }.toggleStyle(.switch)
        }
    }
}

extension View {
    func sheetHeader(_ title: String, closeLabel: String, busy: Bool = false, onClose: @escaping () -> Void) -> some View {
        modifier(NightSkySheetHeader(title: title, closeLabel: closeLabel, busy: busy, onClose: onClose))
    }
}

private struct NightSkySheetHeader: ViewModifier {
    let title: String
    let closeLabel: String
    let busy: Bool
    let onClose: () -> Void
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var typeSize

    func body(content: Content) -> some View {
        content
            .scrollDismissesKeyboard(.interactively)
            .safeAreaInset(edge: .top, spacing: 0) {
                HStack(alignment: .top) {
                    Text(title)
                        .font(typeSize.isAccessibilitySize ? .headline : NightSky.heading(24, relativeTo: .headline))
                        .fixedSize(horizontal: false, vertical: true)
                        .foregroundStyle(NightSky(scheme).quotaInk)
                        .accessibilityAddTraits(.isHeader)
                        .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                    NightSkyIconButton(icon: "xmark", label: closeLabel, visualSize: 32, action: onClose)
                        .disabled(busy)
                }
                .padding(.horizontal, 20)
                .padding(.top, 12)
                .padding(.bottom, 4)
                .background(NightSky(scheme).background)
            }
    }
}


private struct FormHeight: PreferenceKey {
    static let defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}

extension View {
    func sheetFormBody() -> some View {
        padding(.horizontal, 20)
            .padding(.vertical, 12)
            .background(GeometryReader { geometry in
                Color.clear.preference(key: FormHeight.self, value: geometry.size.height)
            })
    }

    func fittedFormSheet() -> some View { modifier(FormDetents()) }
}

private struct FormDetents: ViewModifier {
    @State private var height: CGFloat = 450
    @Environment(\.dynamicTypeSize) private var typeSize

    func body(content: Content) -> some View {
        content.onPreferenceChange(FormHeight.self) { measured in
            if measured > 0 { height = ceil(measured) + 68 }
        }
        .presentationDetents(typeSize.isAccessibilitySize ? [.large] : [.height(height), .large])
        .presentationDragIndicator(.visible)
    }
}

struct SheetInput: View {
    let label: String
    let hint: String
    @Binding var value: String
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var typeSize
    @FocusState private var focused: Bool
    var keyboard: UIKeyboardType = .default
    var identifier: String = ""

    var body: some View {
        let theme = NightSky(scheme)
        VStack(alignment: .leading, spacing: 4) {
            Text(label).font((typeSize.isAccessibilitySize ? Font.subheadline : NightSky.text(13, relativeTo: .subheadline)).weight(.semibold))
                .fixedSize(horizontal: false, vertical: true)
                .foregroundStyle(theme.secondaryInk).accessibilityHidden(true)
            TextField(label, text: $value, prompt: Text(hint).foregroundStyle(theme.secondaryInk))
                .textFieldStyle(.plain)
                .keyboardType(keyboard)
                .focused($focused)
                .font(typeSize.isAccessibilitySize ? .body : NightSky.text(15))
                .padding(.horizontal, 14)
                .frame(minHeight: 46)
                .background(theme.field, in: RoundedRectangle(cornerRadius: 14))
                .overlay { RoundedRectangle(cornerRadius: 14).strokeBorder(focused ? theme.accent : .clear) }
                .accessibilityLabel(label)
                .accessibilityIdentifier(identifier.isEmpty ? label : identifier)
                .toolbar {
                    if keyboard == .decimalPad && focused {
                        ToolbarItemGroup(placement: .keyboard) {
                            Spacer()
                            Button("Concluir") { focused = false }
                        }
                    }
                }
        }
    }
}

struct SheetChoices<Item: Hashable>: View {
    let title: String
    let items: [Item]
    @Binding var selection: Item
    let label: (Item) -> String
    @Environment(\.dynamicTypeSize) private var typeSize
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let theme = NightSky(scheme)
        VStack(alignment: .leading, spacing: 5) {
            Text(title).font((typeSize.isAccessibilitySize ? Font.subheadline : NightSky.text(13, relativeTo: .subheadline)).weight(.semibold))
                .fixedSize(horizontal: false, vertical: true)
                .foregroundStyle(theme.secondaryInk)
            if typeSize.isAccessibilitySize {
                Picker(title, selection: $selection) {
                    ForEach(items, id: \.self) { item in Text(label(item)).tag(item) }
                }.pickerStyle(.menu)
            } else {
                HStack(spacing: 6) {
                    ForEach(items, id: \.self) { item in
                        Button { selection = item } label: {
                            Text(label(item)).font(NightSky.text(13).weight(.semibold))
                                .frame(maxWidth: .infinity, minHeight: 46)
                                .foregroundStyle(selection == item ? theme.onAccent : theme.quotaInk)
                                .background(selection == item ? theme.accent : theme.field,
                                            in: RoundedRectangle(cornerRadius: 16))
                        }
                        .buttonStyle(.plain)
                        .accessibilityAddTraits(selection == item ? .isSelected : [])
                    }
                }
            }
        }
    }
}
