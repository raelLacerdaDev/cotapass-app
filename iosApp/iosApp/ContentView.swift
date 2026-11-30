import Shared
import SwiftUI

private enum TripsRoute: Hashable {
    case emptySummary
    case selected(String)
    case scanReceipt(tripId: String, currency: String)
    case receiptDetail(tripId: String, receiptId: String, mode: TripEntryMode, deleting: Bool)
    case settings
}

private enum TripsSheet: Identifiable {
    case newTrip(TripEntryMode)
    case currency
    case guide

    var id: String {
        switch self {
        case .newTrip: return "newTrip"
        case .currency: return "currency"
        case .guide: return "guide"
        }
    }
}

@MainActor
private final class TripsRouter: ObservableObject {
    @Published var path: [TripsRoute] = []
    @Published var sheet: TripsSheet?
    private var createdTripId: String?
    private(set) var activeTripId: String?

    func select(_ destination: MainDestination, trips: [TripListItem]) {
        switch destination {
        case .trips:
            path.removeAll()
        case .settings:
            path = [.settings]
        case .summary:
            let selected = trips.first(where: { $0.id == activeTripId }) ?? trips.first
            path = [selected.map { .selected($0.id) } ?? .emptySummary]
        }
    }

    func openTrip(_ id: String) {
        activeTripId = id
        path = [.selected(id)]
    }

    func scanReceipt(tripId: String, currency: String) {
        path.append(.scanReceipt(tripId: tripId, currency: currency))
    }

    func receiptSaved() {
        if case .scanReceipt? = path.last { path.removeLast() }
    }

    func openReceipt(tripId: String, receiptId: String, mode: TripEntryMode, deleting: Bool) {
        path.append(.receiptDetail(tripId: tripId, receiptId: receiptId, mode: mode, deleting: deleting))
    }

    func receiptDeleted() {
        if case .receiptDetail? = path.last { path.removeLast() }
    }

    func openGuide() {
        sheet = .guide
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
    @StateObject private var trips = TripsRouteScope()
    @State private var tripsState: TripsListState?
    @State private var settingsState: SettingsState?
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        NavigationStack(path: $router.path) {
            primaryScreen(.trips) {
                TripsView(
                    model: trips.listModel,
                    onCreate: createTrip,
                    canCreate: settingsState?.isLoading == false,
                    activeTripId: router.activeTripId,
                    onSelect: router.openTrip
                )
            }
            .navigationDestination(for: TripsRoute.self) { route in
                switch route {
                case .emptySummary:
                    primaryScreen(.summary) {
                        EmptySummaryView {
                            router.select(.trips, trips: tripsState?.trips ?? [])
                        }
                    }
                case let .selected(id):
                    primaryScreen(.summary) {
                        SelectedTripView(
                            id: id,
                            onSwitchTrip: { router.select(.trips, trips: tripsState?.trips ?? []) },
                            onAddReceipt: { router.scanReceipt(tripId: id, currency: $0) },
                            onOpenReceipt: { router.openReceipt(tripId: id, receiptId: $0, mode: $1, deleting: $2) }
                        )
                    }
                case let .scanReceipt(tripId, currency):
                    ReceiptScannerView(
                        tripId: tripId, destination: tripsState?.trips.first { $0.id == tripId }?.destination,
                        currency: currency, onSaved: router.receiptSaved
                    )
                case let .receiptDetail(tripId, receiptId, mode, deleting):
                    ReceiptDetailView(
                        tripId: tripId, receiptId: receiptId, mode: mode,
                        trip: tripsState?.trips.first { $0.id == tripId }, startDeleting: deleting, onDeleted: router.receiptDeleted
                    )
                case .settings:
                    primaryScreen(.settings) {
                        SettingsView(
                            model: settings.model,
                            onExchange: router.editCurrency,
                            onGuide: router.openGuide
                        )
                    }
                }
            }
        }
        .tint(NightSky(preferredScheme ?? scheme).accent)
        .sheet(item: $router.sheet, onDismiss: router.sheetDismissed) { sheet in
            switch sheet {
            case let .newTrip(entryMode):
                NewTripView(entryMode: entryMode, onCancel: { router.sheet = nil }, onSaved: router.tripSaved)
                    .presentationDragIndicator(.visible)
            case .currency:
                CurrencySettingsView(onClose: { router.sheet = nil })
                    .presentationDragIndicator(.visible)
            case .guide:
                CustomsGuideView(onClose: { router.sheet = nil })
                    .presentationDragIndicator(.visible)
            }
        }
        .preferredColorScheme(preferredScheme)
        .task {
            for await value in trips.listModel.state {
                tripsState = value
                if router.path == [.emptySummary], !value.trips.isEmpty {
                    router.select(.summary, trips: value.trips)
                }
            }
        }
        .task {
            for await value in settings.model.state {
                settingsState = value
            }
        }
    }

    private func primaryScreen<Screen: View>(
        _ destination: MainDestination,
        @ViewBuilder screen: () -> Screen
    ) -> some View {
        VStack(spacing: 0) {
            screen().frame(maxWidth: .infinity, maxHeight: .infinity)
            PrimaryNavigation(selected: destination) { target in
                router.select(target, trips: tripsState?.trips ?? [])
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
