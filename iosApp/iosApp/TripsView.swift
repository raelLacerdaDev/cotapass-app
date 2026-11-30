import Shared
import SwiftUI

struct TripsView: View {
    let model: TripsListViewModel
    let onCreate: () -> Void
    let canCreate: Bool
    let activeTripId: String?
    let onSelect: (String) -> Void
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var typeSize
    @State private var state: TripsListState?
    @State private var pendingDelete: TripListItem?
    private var theme: NightSky { NightSky(scheme) }

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 16) {
                headerLayout {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Minhas Viagens")
                            .font(NightSky.heading(26, relativeTo: .title))
                            .accessibilityAddTraits(.isHeader)
                        Text("Controle de cotas e compras internacionais")
                            .font(NightSky.text(11.5, relativeTo: .caption))
                            .foregroundStyle(theme.secondaryInk)
                    }
                    .fixedSize(horizontal: false, vertical: true)
                    if !typeSize.isAccessibilitySize { Spacer(minLength: 8) }
                    Button(action: onCreate) {
                        Label("Nova viagem", systemImage: "plus")
                            .font(NightSky.text(11.5, relativeTo: .caption).weight(.semibold))
                            .padding(.horizontal, 12)
                            .frame(minHeight: 44)
                            .foregroundStyle(theme.onAccent)
                            .background(theme.accent, in: Capsule())
                    }
                    .buttonStyle(.plain)
                    .disabled(!canCreate)
                    .opacity(canCreate ? 1 : 0.45)
                }

                NightSkyDivider()
                    .stroke(theme.accent.opacity(0.30), style: StrokeStyle(lineWidth: 1.4, lineCap: .round))
                    .frame(height: 14)
                    .padding(.horizontal, 4)
                    .accessibilityHidden(true)
                NightSkySearchField(label: "Buscar viagem por título ou destino…", identifier: "trip-search", value: Binding(
                    get: { state?.query ?? "" },
                    set: { query in
                        model.search(query: query)
                        state = model.state.value
                    }
                ))

                if let message = state?.deleteError {
                    NightSkyNotice(message: message, isError: true)
                }
                if let state, !state.isLoading {
                    tripList(state)
                } else {
                    ProgressView().frame(maxWidth: .infinity)
                }
            }
            .nightSkyContent()
            .padding(.vertical, 16)
        }
        .background(theme.background.ignoresSafeArea())
        .scrollDismissesKeyboard(.immediately)
        .toolbarVisibility(.hidden, for: .navigationBar)
        .task {
            for await value in model.state {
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
                model.delete(id: trip.id)
            }
            Button("Cancelar", role: .cancel) { pendingDelete = nil }
        } message: { trip in
            Text("A viagem \(trip.title) e os recibos vinculados serão excluídos.")
        }
    }

    private var headerLayout: AnyLayout {
        typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 4))
            : AnyLayout(HStackLayout(alignment: .top, spacing: 4))
    }

    @ViewBuilder
    private func tripList(_ state: TripsListState) -> some View {
        if let message = state.loadError {
            NightSkyNotice(message: message, isError: true)
            Button("Tentar novamente", action: model.retry)
        } else if state.trips.isEmpty {
            NightSkyNotice(message: "Nenhuma viagem cadastrada.")
        } else if state.visibleTrips.isEmpty {
            Text("Nenhuma viagem encontrada.").font(NightSky.text())
            Button("Limpar busca") { model.search(query: "") }
        } else {
            ForEach(state.visibleTrips, id: \.id) { trip in
                let selected = trip.id == (activeTripId ?? state.trips.first?.id)
                VStack(alignment: .leading, spacing: 0) {
                    ZStack(alignment: .topTrailing) {
                        Button { onSelect(trip.id) } label: { TripCoverHeader(trip: trip, selected: selected) }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Abrir viagem")
                            .accessibilityValue(trip.destination + ", " + trip.title)
                        Button {
                            pendingDelete = trip
                        } label: {
                            Image(systemName: "trash")
                                .font(.system(size: 16, weight: .semibold))
                                .foregroundStyle(.white)
                                .frame(width: 32, height: 32)
                                .background(NightSky.ink.opacity(0.85), in: Circle())
                                .frame(width: 44, height: 44)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Excluir viagem")
                        .disabled(state.deletingId != nil)
                        .padding(4)
                    }
                    Button { onSelect(trip.id) } label: {
                        HStack(spacing: 12) {
                            TripQuotaRing(trip: trip, theme: theme)
                            TripCardDetails(trip: trip, theme: theme)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 12)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityHint(trip.title)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(selected ? theme.selectedCard : theme.editorialCard)
                .clipShape(RoundedRectangle(cornerRadius: 22))
                .overlay {
                    RoundedRectangle(cornerRadius: 22).strokeBorder(selected ? theme.accent : theme.border, lineWidth: selected ? 2 : 1)
                        .allowsHitTesting(false)
                }
            }
        }
    }
}

struct SelectedTripView: View {
    let id: String
    let onSwitchTrip: () -> Void
    let onAddReceipt: (String) -> Void
    let onOpenReceipt: (String, TripEntryMode, Bool) -> Void
    @Environment(\.colorScheme) private var scheme
    @StateObject private var scope = TripsRouteScope()
    @State private var state: TripsListState?

    var body: some View {
        let theme = NightSky(scheme)
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack(spacing: 8) {
                    NightSkyIconButton(icon: "arrow.left", label: "Voltar para Minhas Viagens", action: onSwitchTrip)
                    Text("Minha Viagem")
                        .font(NightSky.heading(26, relativeTo: .title))
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .accessibilityAddTraits(.isHeader)
                    if let trip = state?.trips.first(where: { $0.id == id }) {
                        NightSkyIconButton(icon: "viewfinder", label: "Adicionar nota") {
                            onAddReceipt(trip.currencyCode)
                        }
                    }
                }
                if let state, !state.isLoading {
                    if let message = state.loadError {
                        NightSkyNotice(message: message, isError: true)
                        Button("Tentar novamente", action: scope.listModel.retry)
                    } else if let trip = state.trips.first(where: { $0.id == id }) {
                        Button(action: onSwitchTrip) {
                            Label(trip.destination, systemImage: "location")
                                .font(NightSky.text(14))
                                .padding(.horizontal, 12)
                                .padding(.vertical, 5)
                                .background(theme.field, in: Capsule())
                                .frame(minHeight: 38)
                                .contentShape(Rectangle())
                                .foregroundStyle(theme.quotaInk)
                        }
                        .buttonStyle(.plain)
                        .accessibilityHint("Escolher outra viagem")
                        TripReceiptsView(trip: trip) { id, deleting in onOpenReceipt(id, trip.entryMode, deleting) }
                    } else {
                        NightSkyNotice(message: "Viagem indisponível.")
                    }
                } else {
                    ProgressView().frame(maxWidth: .infinity)
                }
            }
            .nightSkyContent()
            .padding(.vertical, 8)
        }
        .background(theme.background.ignoresSafeArea())
        .toolbarVisibility(.hidden, for: .navigationBar)
        .task {
            for await value in scope.listModel.state {
                state = value
            }
        }
    }
}

private struct TripCardDetails: View {
    let trip: TripListItem
    let theme: NightSky

    var body: some View {
        if let quota = trip.quotaCard {
            VStack(alignment: .leading, spacing: 4) {
                labels("\(quota.used) / \(quota.limit)", trip.quotaExceeded ? "+\(quota.remainder) exc." : "Resta \(quota.remainder)")
                if let converted = quota.convertedUsed {
                    labels("Total: \(converted)", trip.quotaExceeded ? quota.convertedTax.map { "Imp: \($0)" } : nil)
                }
                Text(trip.quotaExceeded ? "● Cota   ● Excedente tributável" : "● Cota   ● Isento livre")
                    .foregroundStyle(theme.accent)
            }
            .font(NightSky.text(11, relativeTo: .caption))
            .foregroundStyle(theme.quotaInk)
        }
    }

    private func labels(_ leading: String, _ trailing: String?) -> some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 5) {
                Text(leading).fontWeight(.semibold).fixedSize()
                if let trailing {
                    Spacer(minLength: 0)
                    Text(trailing).foregroundStyle(trip.quotaExceeded ? theme.warningInk : theme.accent).fixedSize()
                }
            }
            VStack(alignment: .leading, spacing: 3) {
                Text(leading).fontWeight(.semibold)
                if let trailing { Text(trailing).foregroundStyle(trip.quotaExceeded ? theme.warningInk : theme.accent) }
            }
        }
    }
}

private struct TripCoverHeader: View {
    let trip: TripListItem
    let selected: Bool
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 4) {
                Text(status)
                    .padding(.horizontal, 9)
                    .padding(.vertical, 5)
                    .foregroundStyle(status == "Em andamento" ? theme.onAccent : theme.accent)
                    .background(status == "Em andamento" ? theme.accent : theme.background.opacity(0.92), in: Capsule())
                Spacer(minLength: 0)
                if selected {
                    Text("Selecionada")
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(NightSky.ink.opacity(0.85), in: Capsule())
                }
            }
            .font(NightSky.text(11, relativeTo: .caption))
            .padding(.trailing, 39)
            Spacer(minLength: 0)
            HStack(alignment: .bottom) {
                VStack(alignment: .leading, spacing: 1) {
                    Text(trip.destination).font(NightSky.heading(19, relativeTo: .headline))
                    Text("\(period) • Via \(trip.entryMode.label) (\(trip.quotaCard?.limit ?? ""))")
                        .font(NightSky.text(11, relativeTo: .caption))
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right").font(.system(size: 12, weight: .semibold))
                    .accessibilityHidden(true)
            }
        }
        .foregroundStyle(.white)
        .padding(.horizontal, 12)
        .padding(.vertical, 9)
        .frame(maxWidth: .infinity, minHeight: 98, alignment: .bottomLeading)
        .background {
            GeometryReader { proxy in
                if let cover = trip.coverArt {
                    Image(cover.assetName)
                        .resizable()
                        .scaledToFill()
                        .frame(width: proxy.size.width, height: proxy.size.height)
                        .clipped()
                        .overlay {
                            LinearGradient(colors: [.clear, .black.opacity(0.82)], startPoint: .top, endPoint: .bottom)
                        }
                } else {
                    LinearGradient(
                        colors: [Color(red: 53 / 255, green: 93 / 255, blue: 138 / 255), NightSky.navy],
                        startPoint: .topLeading, endPoint: .bottomTrailing
                    )
                }
            }
            .clipped()
            .allowsHitTesting(false)
            .accessibilityHidden(true)
        }
        .background(NightSky.navy)
        .contentShape(Rectangle())

    }

    private var theme: NightSky { NightSky(scheme) }

    private var status: String {
        let today = TripDates.epochDay(TripDates.today())
        if today < trip.startsOnEpochDay { return "Planejada" }
        if let end = trip.endsOnEpochDay, today > end.int64Value { return "Concluída" }
        return "Em andamento"
    }

    private var period: String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "pt_BR")
        formatter.timeZone = TripDates.utc
        formatter.dateFormat = "MMM yyyy"
        let month = formatter.string(from: TripDates.date(trip.startsOnEpochDay)).replacingOccurrences(of: ".", with: "")
        return month.prefix(1).uppercased() + month.dropFirst()
    }
}


struct EmptySummaryView: View {
    let onTrips: () -> Void
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let theme = NightSky(scheme)
        VStack(alignment: .leading, spacing: 16) {
            Text("Minha Viagem").font(NightSky.heading(32, relativeTo: .title))
            NightSkyNotice(message: "Crie ou abra uma viagem para acompanhar a cota.")
            Button("Ver viagens", action: onTrips)
                .buttonStyle(NightSkyButtonStyle(theme: theme))
        }
        .nightSkyContent()
        .padding(.top, 12)
        .frame(maxHeight: .infinity, alignment: .top)
        .background(theme.background.ignoresSafeArea())
    }
}

private struct TripQuotaRing: View {
    let trip: TripListItem
    let theme: NightSky

    var body: some View {
        ZStack {
            Circle().strokeBorder(theme.quotaInk.opacity(0.16), lineWidth: 4)
            let ratio = CGFloat(trip.quotaProgress)
            let split = CGFloat(trip.quotaCard?.excessFraction ?? 0)
            Circle()
                .trim(from: 0, to: ratio * (1 - split))
                .stroke(theme.accent, style: StrokeStyle(lineWidth: 5, lineCap: .round))
                .rotationEffect(.degrees(-90))
                .padding(3)
            if split > 0 {
                Circle()
                    .trim(from: ratio * (1 - split), to: ratio)
                    .stroke(theme.warningInk, style: StrokeStyle(lineWidth: 5, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                    .padding(3)
            }
            Text(trip.quotaProgressLabel).font(NightSky.text(12, relativeTo: .caption))
                .lineLimit(1).minimumScaleFactor(0.65)
                .foregroundStyle(theme.quotaInk)
        }
        .frame(width: 52, height: 52)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Proporção da cota usada")
        .accessibilityValue(trip.quotaProgressLabel)
    }
}
