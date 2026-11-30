import SwiftUI

enum MainDestination: String, CaseIterable, Identifiable {
    case trips, summary, settings

    var id: Self { self }

    var label: String {
        switch self {
        case .trips: "Viagens"
        case .summary: "Resumo"
        case .settings: "Ajustes"
        }
    }

    var symbol: String {
        switch self {
        case .trips: "briefcase"
        case .summary: "square.grid.2x2"
        case .settings: "gearshape"
        }
    }
}

struct PrimaryNavigation: View {
    let selected: MainDestination
    let onSelect: (MainDestination) -> Void
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let theme = NightSky(scheme)
        HStack(spacing: 0) {
            ForEach(MainDestination.allCases) { destination in
                let active = destination == selected
                Button {
                    onSelect(destination)
                } label: {
                    VStack(spacing: 3) {
                        Image(systemName: destination.symbol)
                            .font(.system(size: 18, weight: .semibold))
                            .frame(width: 56, height: 28)
                            .foregroundStyle(active ? theme.onAccent : theme.secondaryInk)
                            .background(active ? theme.accent : .clear, in: Capsule())
                            .accessibilityHidden(true)
                        Text(destination.label)
                            .font(NightSky.text(12, relativeTo: .caption))
                            .multilineTextAlignment(.center)
                            .foregroundStyle(active ? theme.accent : theme.secondaryInk)
                    }
                    .padding(.vertical, 4)
                    .frame(maxWidth: .infinity, minHeight: 52)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(active ? .isSelected : [])
            }
        }
        .padding(.horizontal, 12)
        .padding(.top, 4)
        .background(theme.navigation.ignoresSafeArea(edges: .bottom))
        .overlay(alignment: .top) { Rectangle().fill(theme.secondaryInk.opacity(0.15)).frame(height: 1) }
    }
}
