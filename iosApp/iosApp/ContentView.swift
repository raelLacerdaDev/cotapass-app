import Shared
import SwiftUI

private enum TripsRoute: Hashable {
    case selected(String)
}

private enum TripsSheet: String, Identifiable {
    case newTrip
    var id: String { rawValue }
}

@MainActor
private final class TripsRouter: ObservableObject {
    @Published var path: [TripsRoute] = []
    @Published var sheet: TripsSheet?
    private var createdTripId: String?

    func openTrip(_ id: String) {
        path.append(.selected(id))
    }

    func createTrip() {
        sheet = .newTrip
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
    private let scope = IosTripsScope()
    lazy var listModel = scope.list()
    lazy var newTripModel = scope.form()

    deinit {
        scope.close()
    }
}

struct ContentView: View {
    @StateObject private var router = TripsRouter()
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        NavigationStack(path: $router.path) {
            TripsView(onCreate: router.createTrip, onSelect: router.openTrip)
                .navigationDestination(for: TripsRoute.self) { route in
                    switch route {
                    case let .selected(id):
                        SelectedTripView(id: id)
                    }
                }
        }
        .tint(NightSky(scheme).accent)
        .sheet(item: $router.sheet, onDismiss: router.sheetDismissed) { sheet in
            switch sheet {
            case .newTrip:
                NewTripView(onCancel: { router.sheet = nil }, onSaved: router.tripSaved)
            }
        }
    }
}
