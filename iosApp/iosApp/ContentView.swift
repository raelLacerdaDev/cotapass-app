import Shared
import SwiftUI

private enum TripsRoute: Hashable {
    case selected(String)
    case scanReceipt(tripId: String, currency: String)
    case settings
}

private enum TripsSheet: Identifiable {
    case newTrip(TripEntryMode)
    case currency

    var id: String {
        switch self {
        case .newTrip: return "newTrip"
        case .currency: return "currency"
        }
    }
}

@MainActor
private final class TripsRouter: ObservableObject {
    @Published var path: [TripsRoute] = []
    @Published var sheet: TripsSheet?
    private var createdTripId: String?

    func openTrip(_ id: String) {
        path.append(.selected(id))
    }

    func scanReceipt(tripId: String, currency: String) {
        path.append(.scanReceipt(tripId: tripId, currency: currency))
    }

    func receiptSaved() {
        if case .scanReceipt? = path.last { path.removeLast() }
    }

    func openSettings() {
        path.append(.settings)
    }

    func createTrip(entryMode: TripEntryMode) {
        sheet = .newTrip(entryMode)
    }

    func editCurrency() {
        sheet = .currency
    }

    func tripSaved(_ id: String) {
        createdTripId = id
        sheet = nil
    }

    func sheetDismissed() {
        guard let id = createdTripId else { return }
        createdTripId = nil
        openTrip(id)
    }
}

@MainActor
final class TripsRouteScope: ObservableObject {
    private let scope: IosTripsScope
    lazy var listModel = scope.list()
    lazy var newTripModel = scope.form()

    init(entryMode: TripEntryMode = .air) {
        scope = IosTripsScope(initialEntryMode: entryMode)
    }

    deinit {
        scope.close()
    }
}

@MainActor
final class SettingsScope: ObservableObject {
    private let scope = IosSettingsScope()
    lazy var model = scope.settings()
    lazy var currencyModel = scope.currency()

    deinit {
        scope.close()
    }
}

struct ContentView: View {
    @StateObject private var router = TripsRouter()
    @StateObject private var settings = SettingsScope()
    @State private var settingsState: SettingsState?
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        NavigationStack(path: $router.path) {
            TripsView(
                onCreate: createTrip,
                onSettings: router.openSettings,
                canCreate: settingsState?.isLoading == false,
                onSelect: router.openTrip
            )
            .navigationDestination(for: TripsRoute.self) { route in
                switch route {
                case let .selected(id):
                    SelectedTripView(id: id) { router.scanReceipt(tripId: id, currency: $0) }
                case let .scanReceipt(tripId, currency):
                    ReceiptScannerView(tripId: tripId, currency: currency, onSaved: router.receiptSaved)
                case .settings:
                    SettingsView(
                        model: settings.model,
                        onExchange: router.editCurrency
                    )
                }
            }
        }
        .tint(NightSky(preferredScheme ?? scheme).accent)
        .sheet(item: $router.sheet, onDismiss: router.sheetDismissed) { sheet in
            switch sheet {
            case let .newTrip(entryMode):
                NewTripView(entryMode: entryMode, onCancel: { router.sheet = nil }, onSaved: router.tripSaved)
            case .currency:
                CurrencySettingsView(onClose: { router.sheet = nil })
            }
        }
        .preferredColorScheme(preferredScheme)
        .task {
            for await value in settings.model.state {
                settingsState = value
            }
        }
    }

    private var preferredScheme: ColorScheme? {
        switch settingsState?.preferences.theme {
        case .light: return .light
        case .dark: return .dark
        default: return nil
        }
    }

    private func createTrip() {
        let state = settings.model.state.value
        guard !state.isLoading else { return }
        router.createTrip(entryMode: state.preferences.defaultEntryMode == .land ? .land : .air)
    }
}
