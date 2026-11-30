import Shared
import SwiftUI

struct TripReceiptsView: View {
    let trip: TripListItem
    let onOpenReceipt: (String) -> Void
    let onAdd: () -> Void
    @Environment(\.colorScheme) private var scheme
    @StateObject private var scope: ReceiptRouteScope
    @State private var state: TripReceiptsState?
    @State private var showingDeclaration = false
    @State private var showingNewFilter = false
    private var theme: NightSky { NightSky(scheme) }

    init(trip: TripListItem, onOpenReceipt: @escaping (String) -> Void, onAdd: @escaping () -> Void) {
        self.trip = trip
        self.onOpenReceipt = onOpenReceipt
        self.onAdd = onAdd
        _scope = StateObject(wrappedValue: ReceiptRouteScope(tripId: trip.id, currency: "USD", mode: trip.entryMode))
    }

    var body: some View {
        LazyVStack(alignment: .leading, spacing: 10) {
            if let quota = state?.quota { quotaCard(quota) }
            if let message = state?.quotaError { NightSkyNotice(message: message, isError: true) }
            Text("Notas da viagem")
                .font(NightSky.heading(24, relativeTo: .title2))
                .accessibilityAddTraits(.isHeader)
            Button("Adicionar nota", action: onAdd)
                .buttonStyle(NightSkyButtonStyle(theme: theme))

            if let state, !state.isLoading {
                if let message = state.loadError {
                    NightSkyNotice(message: message, isError: true)
                    Button("Tentar novamente", action: scope.list.retry)
                } else {
                    filters(state)
                    if state.receipts.isEmpty {
                        Text("Nenhuma nota cadastrada.")
                    } else if state.visibleReceipts.isEmpty {
                        Text("Nenhuma nota corresponde aos filtros.")
                    } else {
                        ForEach(state.visibleReceipts, id: \.id) { item in
                            card(item)
                        }
                    }
                }
            } else {
                ProgressView()
            }
        }
        .font(NightSky.text())
        .task {
            for await value in scope.list.state {
                state = value
            }
        }
        .sheet(isPresented: $showingNewFilter) {
            NewReceiptFilterView(tripId: trip.id) { id in
                scope.list.selectCustom(id: id)
                showingNewFilter = false
            }
        }
        .sheet(isPresented: $showingDeclaration) {
            DeclarationView(preview: state?.declaration(trip: trip))
        }
    }

    private func quotaCard(_ quota: QuotaSummary) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Resumo da cota").font(NightSky.heading(24, relativeTo: .title2))
                .accessibilityAddTraits(.isHeader)
            ProgressView(value: quota.progress)
                .tint(NightSky.navy)
                .accessibilityLabel("Proporção da cota usada")
            ForEach(quota.amounts, id: \.label) { amount in
                let values = [amount.usd, amount.converted].compactMap { $0 }.joined(separator: " · ")
                Text("\(amount.label)  \(values)")
            }
            if let note = quota.exchangeNote {
                let date = quota.referenceDay.map { " · \(TripDates.label($0.int64Value))" } ?? ""
                Text(note + date).font(NightSky.text(13))
            }
            if let updated = quota.exchangeUpdatedAt {
                Text("Última atualização · \(updated)").font(NightSky.text(13))
            }
            Text("Estimativa para bagagem acompanhada, com base na classificação informada.")
                .font(NightSky.text(13))
            if let alert = quota.alert { NightSkyNotice(message: alert, isError: true) }
            Button("Resumo Declaração e-DBV") { showingDeclaration = true }
                .buttonStyle(NightSkyTextButtonStyle())
                .tint(NightSky.navy)
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .foregroundStyle(NightSky.ink)
        .background(theme.card, in: RoundedRectangle(cornerRadius: 16))
    }

    private func filters(_ snapshot: TripReceiptsState) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            TextField("Buscar notas", text: Binding(
                get: { state?.query ?? "" },
                set: { value in
                    scope.list.search(value: value)
                    state = scope.list.state.value
                }
            ), prompt: Text("Buscar notas").foregroundStyle(theme.fieldPrompt))
            .textFieldStyle(.roundedBorder)
            if !snapshot.query.isEmpty {
                Button("Limpar busca") { scope.list.search(value: "") }
            }
            Menu {
                ForEach(ReceiptFilterMode.allCases, id: \.label) { mode in
                    Button(mode.label) { scope.list.selectMode(mode: mode) }
                }
                if !snapshot.savedFilters.isEmpty {
                    Section("Filtros personalizados") {
                        ForEach(snapshot.savedFilters, id: \.id) { filter in
                            Button(filter.name) { scope.list.selectCustom(id: filter.id) }
                        }
                    }
                }
            } label: {
                Label(snapshot.activeFilter?.name ?? snapshot.filterMode.label, systemImage: "line.3.horizontal.decrease.circle")
            }
            .accessibilityLabel("Filtrar notas")
            .accessibilityValue(snapshot.activeFilter?.name ?? snapshot.filterMode.label)
            Button("Novo filtro personalizado") { showingNewFilter = true }
            if let filter = snapshot.activeFilter {
                Button("Remover filtro", role: .destructive) { scope.list.deleteFilter(id: filter.id) }
            }
            if let message = snapshot.filterError { NightSkyNotice(message: message, isError: true) }
        }
        .buttonStyle(NightSkyTextButtonStyle())
        .tint(theme.accent)
    }

    private func card(_ item: ReceiptListItem) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(item.merchant).font(NightSky.heading(21, relativeTo: .headline))
            Text("\(item.amountLabel) · \(TripDates.label(item.purchaseDay))")
            Text(item.classificationLabel)
            Button("Detalhes da nota") { onOpenReceipt(item.id) }
            .buttonStyle(NightSkyTextButtonStyle())
            .tint(NightSky.navy)
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .foregroundStyle(NightSky.ink)
        .background(theme.card, in: RoundedRectangle(cornerRadius: 16))
    }
}

private struct NewReceiptFilterView: View {
    let onSaved: (String) -> Void
    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var scheme
    @StateObject private var scope: ReceiptRouteScope
    @State private var state: NewReceiptFilterState?
    private var theme: NightSky { NightSky(scheme) }

    init(tripId: String, onSaved: @escaping (String) -> Void) {
        self.onSaved = onSaved
        _scope = StateObject(wrappedValue: ReceiptRouteScope(tripId: tripId, currency: "USD"))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Novo filtro personalizado")
                    .font(NightSky.heading(30, relativeTo: .title))
                    .accessibilityAddTraits(.isHeader)
                Text("Informe uma palavra-chave, um valor mínimo ou ambos.")
                TextField("Nome do filtro", text: field(\.name, event: { NewReceiptFilterEventNameChanged(value: $0) }))
                TextField("Palavra-chave", text: field(\.keyword, event: { NewReceiptFilterEventKeywordChanged(value: $0) }))
                TextField("Valor mínimo (USD)", text: field(\.minimumUsd, event: { NewReceiptFilterEventMinimumChanged(value: $0) }))
                    .keyboardType(.decimalPad)
                if let error = state?.error { NightSkyNotice(message: error, isError: true) }
                Button(state?.isSaving == true ? "Salvando…" : "Salvar filtro") { send(NewReceiptFilterEventSave.shared) }
                    .buttonStyle(NightSkyButtonStyle(theme: theme))
                Button("Cancelar", role: .cancel) { dismiss() }
                    .frame(maxWidth: .infinity)
            }
            .textFieldStyle(.roundedBorder)
            .font(NightSky.text())
            .padding(24)
            .disabled(state?.isSaving == true)
        }
        .background(theme.background.ignoresSafeArea())
        .tint(theme.accent)
        .interactiveDismissDisabled(state?.isSaving == true)
        .task {
            for await value in scope.filter.state { state = value }
        }
        .task {
            for await effect in scope.filter.effects {
                switch onEnum(of: effect) {
                case let .saved(saved): onSaved(saved.id)
                }
            }
        }
    }

    private func field(
        _ path: KeyPath<NewReceiptFilterState, String>,
        event: @escaping (String) -> any NewReceiptFilterEvent
    ) -> Binding<String> {
        Binding(get: { state?[keyPath: path] ?? "" }, set: { send(event($0)) })
    }

    private func send(_ event: any NewReceiptFilterEvent) {
        scope.filter.onEvent(event: event)
        state = scope.filter.state.value
    }
}
