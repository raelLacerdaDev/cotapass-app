import Shared
import SwiftUI

struct TripsView: View {
    let onCreate: () -> Void
    let onSettings: () -> Void
    let canCreate: Bool
    let onSelect: (String) -> Void
    @Environment(\.colorScheme) private var scheme
    @StateObject private var scope = TripsRouteScope()
    @State private var state: TripsListState?
    @State private var pendingDelete: TripListItem?
    private var theme: NightSky { NightSky(scheme) }

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 16) {
                HStack(alignment: .firstTextBaseline) {
                    Text("Minhas Viagens")
                        .font(NightSky.heading(36, relativeTo: .largeTitle))
                        .accessibilityAddTraits(.isHeader)
                    Spacer()
                    Button("Ajustes", action: onSettings)
                        .font(NightSky.text())
                }

                Button("Nova viagem", action: onCreate)
                    .buttonStyle(NightSkyButtonStyle(theme: theme))
                    .disabled(!canCreate)

                TextField("Buscar por título ou destino", text: Binding(
                    get: { state?.query ?? "" },
                    set: { query in
                        scope.listModel.search(query: query)
                        state = scope.listModel.state.value
                    }
                ), prompt: Text("Buscar por título ou destino").foregroundStyle(theme.fieldPrompt))
                .font(NightSky.text())
                .textFieldStyle(.roundedBorder)
                .accessibilityIdentifier("trip-search")

                if let message = state?.deleteError {
                    NightSkyNotice(message: message, isError: true)
                }
                if let state, !state.isLoading {
                    tripList(state)
                } else {
                    ProgressView().frame(maxWidth: .infinity)
                }
            }
            .padding(.horizontal, 24)
            .padding(.vertical, 16)
        }
        .background(theme.background.ignoresSafeArea())
        .toolbarVisibility(.hidden, for: .navigationBar)
        .task {
            for await value in scope.listModel.state {
                state = value
            }
        }
        .alert(
            "Excluir viagem?",
            isPresented: Binding(
                get: { pendingDelete != nil },
                set: { if !$0 { pendingDelete = nil } }
            ),
            presenting: pendingDelete
        ) { trip in
            Button("Excluir", role: .destructive) {
                pendingDelete = nil
                scope.listModel.delete(id: trip.id)
            }
            Button("Cancelar", role: .cancel) { pendingDelete = nil }
        } message: { trip in
            Text("A viagem \(trip.title) e os recibos vinculados serão excluídos.")
        }
    }

    @ViewBuilder
    private func tripList(_ state: TripsListState) -> some View {
        if let message = state.loadError {
            NightSkyNotice(message: message, isError: true)
            Button("Tentar novamente", action: scope.listModel.retry)
        } else if state.trips.isEmpty {
            NightSkyNotice(message: "Nenhuma viagem cadastrada.")
        } else if state.visibleTrips.isEmpty {
            Text("Nenhuma viagem encontrada.").font(NightSky.text())
            Button("Limpar busca") { scope.listModel.search(query: "") }
        } else {
            ForEach(state.visibleTrips, id: \.id) { trip in
                VStack(alignment: .leading, spacing: 12) {
                    TripCardDetails(trip: trip)
                    HStack {
                        Button("Abrir viagem") { onSelect(trip.id) }
                        Spacer()
                        Button("Excluir viagem") { pendingDelete = trip }
                            .disabled(state.deletingId != nil)
                    }
                    .buttonStyle(.borderless)
                    .font(NightSky.text(14))
                    .tint(NightSky.navy)
                }
                .padding(16)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(theme.card, in: RoundedRectangle(cornerRadius: 20))
            }
        }
    }
}

struct SelectedTripView: View {
    let id: String
    let onAddReceipt: (String) -> Void
    let onOpenReceipt: (String, TripEntryMode) -> Void
    @Environment(\.colorScheme) private var scheme
    @StateObject private var scope = TripsRouteScope()
    @State private var state: TripsListState?

    var body: some View {
        let theme = NightSky(scheme)
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Minha viagem")
                    .font(NightSky.heading(32, relativeTo: .title))
                    .accessibilityAddTraits(.isHeader)
                if let state, !state.isLoading {
                    if let message = state.loadError {
                        NightSkyNotice(message: message, isError: true)
                        Button("Tentar novamente", action: scope.listModel.retry)
                    } else if let trip = state.trips.first(where: { $0.id == id }) {
                        TripCardDetails(trip: trip)
                            .padding(20)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(theme.card, in: RoundedRectangle(cornerRadius: 20))
                        TripReceiptsView(trip: trip, onOpenReceipt: { onOpenReceipt($0, trip.entryMode) }) {
                            onAddReceipt(trip.currencyCode)
                        }
                    } else {
                        NightSkyNotice(message: "Viagem indisponível.")
                    }
                } else {
                    ProgressView().frame(maxWidth: .infinity)
                }
            }
            .padding(24)
        }
        .background(theme.background.ignoresSafeArea())
        .toolbarVisibility(.visible, for: .navigationBar)
        .navigationBarTitleDisplayMode(.inline)
        .task {
            for await value in scope.listModel.state {
                state = value
            }
        }
    }
}

private struct TripCardDetails: View {
    let trip: TripListItem

    var body: some View {
        VStack(alignment: .leading, spacing: 7) {
            Text(trip.title).font(NightSky.heading(24, relativeTo: .title2))
            Text(trip.destination)
            Text(period)
            Text("\(trip.entryMode.label)  ·  \(trip.currencyCode)")
                .font(NightSky.text(13, relativeTo: .footnote))
        }
        .font(NightSky.text())
        .foregroundStyle(NightSky.ink)
    }

    private var period: String {
        let start = TripDates.label(trip.startsOnEpochDay)
        guard let end = trip.endsOnEpochDay else { return start }
        return "\(start) – \(TripDates.label(end.int64Value))"
    }
}
