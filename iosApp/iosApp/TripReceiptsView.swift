import Shared
import SwiftUI

struct TripReceiptsView: View {
    let trip: TripListItem
    let onOpenReceipt: (String, Bool) -> Void
    @Environment(\.colorScheme) private var scheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @StateObject private var scope: ReceiptRouteScope
    @State private var state: TripReceiptsState?
    @State private var showingDeclaration = false
    @State private var filterToRemove: SavedReceiptFilter?
    @State private var showingNewFilter = false
    @State private var showingValues = false
    private var theme: NightSky { NightSky(scheme) }

    init(trip: TripListItem, onOpenReceipt: @escaping (String, Bool) -> Void) {
        self.trip = trip
        self.onOpenReceipt = onOpenReceipt
        _scope = StateObject(wrappedValue: ReceiptRouteScope(tripId: trip.id, currency: "USD", mode: trip.entryMode))
    }

    var body: some View {
        ScrollViewReader { scroll in
        LazyVStack(alignment: .leading, spacing: 14) {
            if let state, let quota = state.quota {
                quotaCard(quota, count: count(.quota, in: state)) {
                    scope.list.selectMode(mode: .quota)
                    withAnimation(reduceMotion ? nil : .easeOut(duration: 0.25)) { scroll.scrollTo("receipt-filters", anchor: .top) }
                }
            }
            if let message = state?.quotaError { NightSkyNotice(message: message, isError: true) }
            if let state, !state.isLoading {
                if let message = state.loadError {
                    NightSkyNotice(message: message, isError: true)
                    Button("Tentar novamente", action: scope.list.retry)
                } else {
                    filters(state).id("receipt-filters")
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
            if state?.quota != nil {
                Button("Resumo Declaração e-DBV") { showingDeclaration = true }
                    .buttonStyle(NightSkyTextButtonStyle())
                    .tint(theme.accent)
            }
        }
        }
        .font(NightSky.text())
        .task {
            for await value in scope.list.state {
                state = value
            }
        }
        .alert("Remover filtro?", isPresented: Binding(get: { filterToRemove != nil }, set: { if !$0 { filterToRemove = nil } }), presenting: filterToRemove) { filter in
            Button("Remover", role: .destructive) { scope.list.deleteFilter(id: filter.id) }
            Button("Cancelar", role: .cancel) {}
        } message: { filter in Text(filter.name) }
        .sheet(isPresented: $showingNewFilter) {
            NewReceiptFilterView(tripId: trip.id) { id in
                scope.list.selectCustom(id: id)
                showingNewFilter = false
            }
            .presentationDragIndicator(.visible)
        }
        .sheet(isPresented: $showingDeclaration) {
            DeclarationView(preview: state?.declaration(trip: trip))
                .presentationDragIndicator(.visible)
        }
    }

    private func quotaCard(_ quota: QuotaSummary, count: Int, onInspect: @escaping () -> Void) -> some View {
        let used = quota.amounts.first { $0.metric == .used }
        let limit = quota.amounts.first { $0.metric == .limit }
        let tax = quota.amounts.first { $0.metric == .tax }
        let excess = quota.amounts.first { $0.metric == .excess }
        let available = quota.amounts.first { $0.metric == .available }
        let dark = scheme == .dark
        let supportInk = dark ? Color(red: 0.72, green: 0.82, blue: 0.95) : Color(red: 0.17, green: 0.28, blue: 0.43)
        let border = theme.accent.opacity(dark ? 0.25 : 0.15)
        return VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 4) {
                ViewThatFits(in: .horizontal) {
                    HStack {
                        quotaTitle
                        Spacer()
                        if let limit { Text("Limite: \(limit.editorialUsd)").foregroundStyle(supportInk).fixedSize() }
                    }
                    VStack(alignment: .leading) {
                        quotaTitle
                        if let limit { Text("Limite: \(limit.editorialUsd)").foregroundStyle(supportInk) }
                    }
                }
                if let used, let limit {
                    ViewThatFits(in: .horizontal) {
                        HStack(alignment: .firstTextBaseline, spacing: 6) {
                            quotaValue(used.editorialUsd)
                            Text("/ \(limit.editorialUsd) USD").font(NightSky.text(13).weight(.semibold)).foregroundStyle(supportInk)
                        }.fixedSize(horizontal: true, vertical: false)
                        VStack(alignment: .leading, spacing: 2) {
                            quotaValue(used.editorialUsd)
                            Text("/ \(limit.editorialUsd) USD").foregroundStyle(supportInk)
                        }
                    }
                    if let converted = used.converted { Text("Equivalente a \(converted)").foregroundStyle(supportInk) }
                }
            }
            .font(NightSky.text(11, relativeTo: .caption).weight(.semibold))

            GeometryReader { proxy in
                Capsule().fill(theme.quotaInk.opacity(0.12))
                    .overlay(alignment: .leading) {
                        let end = quota.hasExcess ? (dark ? NightSky.alert : Color(red: 0.55, green: 0.29, blue: 0.20))
                            : quota.alert.map { _ in dark ? Color(red: 0.90, green: 0.76, blue: 0.48) : Color(red: 0.72, green: 0.49, blue: 0.17) } ?? theme.accent
                        Capsule().fill(LinearGradient(colors: [theme.accent, end], startPoint: .leading, endPoint: .trailing))
                            .frame(width: proxy.size.width * quota.progress)
                            .animation(reduceMotion ? nil : .easeOut(duration: 0.5), value: quota.progress)
                    }
            }
            .frame(height: 12)
            .accessibilityRepresentation {
                ProgressView(value: quota.progress).accessibilityLabel("Proporção da cota usada")
            }

            if quota.hasExcess || quota.alert != nil {
                quotaWarning(quota, excess: excess?.editorialUsd, available: available?.editorialUsd, count: count, onInspect: onInspect)
            } else if let available {
                Label("Na cota • Restam \(available.editorialUsd)", systemImage: "checkmark")
                    .font(NightSky.text(11, relativeTo: .caption).weight(.semibold))
                    .padding(.horizontal, 12)
                    .padding(.vertical, 5)
                    .foregroundStyle(theme.accent)
                    .background(theme.background.opacity(0.88), in: Capsule())
            }

            if let tax {
                Button { showingValues.toggle() } label: {
                    VStack(alignment: .leading, spacing: 4) {
                        Label(showingValues ? "Ocultar detalhamento" : "Ver detalhamento", systemImage: showingValues ? "chevron.up" : "chevron.down")
                            .font(.caption.weight(.semibold)).foregroundStyle(theme.accent)
                        Text("Imposto estimado (50% sobre o excedente):")
                            .font(NightSky.text(11, relativeTo: .caption))
                            .foregroundStyle(supportInk)
                        Text(quota.hasExcess ? [tax.editorialUsd, tax.converted.map { "(~\($0))" }].compactMap { $0 }.joined(separator: " ")
                             : "\(tax.editorialUsd) (Isento de imposto)")
                            .font(NightSky.text(14, relativeTo: .subheadline).weight(.bold))
                            .foregroundStyle(quota.hasExcess ? theme.warningInk : theme.accent)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 10)
                    .background(theme.background.opacity(0.88), in: RoundedRectangle(cornerRadius: 16))
                    .overlay { RoundedRectangle(cornerRadius: 16).strokeBorder(border).allowsHitTesting(false) }
                }
                .buttonStyle(.plain)
                .accessibilityHint("Mostra os outros valores e a cotação")
            }

            if showingValues {
                ForEach(quota.amounts.filter { ![.used, .limit, .tax].contains($0.metric) }, id: \.label) { entry in
                    Text("\(entry.label) · \([entry.usd, entry.converted].compactMap { $0 }.joined(separator: " · "))")
                }
                if let note = quota.exchangeNote {
                    let date = quota.referenceDay.map { " · \(TripDates.label($0.int64Value))" } ?? ""
                    Text(note + date)
                }
                if let updated = quota.exchangeUpdatedAt { Text("Última atualização · \(updated)") }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .foregroundStyle(theme.quotaInk)
        .background(theme.quotaGradient, in: RoundedRectangle(cornerRadius: 24))
        .overlay { RoundedRectangle(cornerRadius: 24).strokeBorder(border).allowsHitTesting(false) }
    }

    private var quotaTitle: some View {
        Text(trip.entryMode == .air ? "COTA AÉREA UTILIZADA" : "COTA TERRESTRE UTILIZADA")
            .tracking(0.65)
            .foregroundStyle(scheme == .dark ? theme.accent : theme.quotaInk)
            .accessibilityAddTraits(.isHeader)
    }

    private func quotaValue(_ value: String) -> some View {
        Text(value).font(NightSky.heading(31, relativeTo: .largeTitle)).monospacedDigit()
    }

    private func quotaWarning(_ quota: QuotaSummary, excess: String?, available: String?, count: Int, onInspect: @escaping () -> Void) -> some View {
        let dark = scheme == .dark
        let background = quota.hasExcess
            ? (dark ? Color(red: 0.46, green: 0.25, blue: 0.18) : NightSky.alert)
            : (dark ? Color(red: 0.23, green: 0.18, blue: 0.09) : Color(red: 0.96, green: 0.91, blue: 0.77))
        let ink = dark ? Color(red: 0.99, green: 0.92, blue: 0.90) : NightSky.alertInk
        return VStack(spacing: 8) {
            HStack(alignment: .top, spacing: 8) {
                Image(systemName: "exclamationmark.triangle").accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(quota.hasExcess ? "Cota excedida em \(excess ?? "")" : quota.alert ?? "").fontWeight(.bold)
                    Text(quota.hasExcess
                         ? "Revise ou reclassifique itens de uso pessoal para reduzir o imposto."
                         : "Restam \(available ?? "") antes da alíquota de 50%.")
                }.frame(maxWidth: .infinity, alignment: .leading)
            }
            if quota.hasExcess {
                Button(action: onInspect) {
                    Label("Inspecionar itens na cota (\(count))", systemImage: "eye")
                        .fontWeight(.semibold)
                        .frame(maxWidth: .infinity, minHeight: 40)
                        .foregroundStyle(dark ? theme.onAccent : .white)
                        .background(dark ? NightSky.alert : NightSky.alertInk, in: Capsule())
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
        }
        .font(NightSky.text(11, relativeTo: .caption))
        .foregroundStyle(ink)
        .padding(10)
        .background(background, in: RoundedRectangle(cornerRadius: 16))
        .overlay { RoundedRectangle(cornerRadius: 16).strokeBorder(ink.opacity(0.25)).allowsHitTesting(false) }
    }

    private func count(_ mode: ReceiptFilterMode, in state: TripReceiptsState) -> Int {
        if mode == .all { return state.receipts.count }
        let classification: ReceiptClassification = mode == .quota ? .quota : .personalUseExempt
        return state.receipts.filter { $0.classification == classification }.count
    }

    private func filters(_ snapshot: TripReceiptsState) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            NightSkySearchField(label: "Buscar nota por loja ou item…", identifier: "receipt-search", value: Binding(
                get: { state?.query ?? "" },
                set: { value in
                    scope.list.search(value: value)
                    state = scope.list.state.value
                }
            ))
            if !snapshot.query.isEmpty {
                Button("Limpar busca") { scope.list.search(value: "") }
            }
            ScrollView(.horizontal) {
                HStack(spacing: 6) {
                    ForEach(ReceiptFilterMode.allCases, id: \.label) { mode in
                        let name = mode == .all ? "Todas" : (mode == .quota ? "Na Cota" : "Uso Pessoal / Isentos")
                        receiptChip("\(name) (\(count(mode, in: snapshot)))",
                                    selected: snapshot.activeFilterId == nil && snapshot.filterMode == mode) {
                            scope.list.selectMode(mode: mode)
                        }
                    }
                    ForEach(snapshot.savedFilters, id: \.id) { filter in
                        receiptChip(filter.name, selected: snapshot.activeFilterId == filter.id) {
                            scope.list.selectCustom(id: filter.id)
                        }
                    }
                    NightSkyIconButton(icon: "plus", label: "Novo filtro personalizado", visualSize: 32) {
                        showingNewFilter = true
                    }
                }
            }
            .scrollIndicators(.hidden)
            .accessibilityLabel("Filtros de notas")
            if let filter = snapshot.activeFilter {
                Button("Remover filtro", role: .destructive) { filterToRemove = filter }
            }
            if let message = snapshot.filterError { NightSkyNotice(message: message, isError: true) }
        }
        .buttonStyle(NightSkyTextButtonStyle())
        .tint(theme.accent)
    }

    private func receiptChip(_ label: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(label)
                .font(NightSky.text(11.5, relativeTo: .caption).weight(.semibold))
                .fixedSize(horizontal: true, vertical: false)
                .padding(.horizontal, 12)
                .frame(minHeight: 32)
                .foregroundStyle(selected ? theme.onAccent : theme.quotaInk)
                .background(selected ? theme.accent : theme.field, in: Capsule())
                .frame(minHeight: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private func card(_ item: ReceiptListItem) -> some View {
        let exempt = item.classification == .personalUseExempt
        return ZStack(alignment: .topTrailing) {
            Button {
                onOpenReceipt(item.id, false)
            } label: {
                VStack(alignment: .leading, spacing: 0) {
                    ZStack {
                        theme.accent.opacity(0.16)
                        if item.hasPhoto { ReceiptCardPreview(id: item.id, model: scope.list) }
                        LinearGradient(colors: [.black.opacity(0.18), .clear, .black.opacity(0.28)],
                                       startPoint: .top, endPoint: .bottom)
                    }
                    .frame(height: 92)
                    .clipped()
                    .allowsHitTesting(false)
                    .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 4) {
                        Text("\(item.merchant) · \(item.editorialUsd)")
                            .font(NightSky.text(13.5).weight(.semibold))
                        Text(item.currencyCode == "USD" ? TripDates.label(item.purchaseDay)
                             : "\(item.amountLabel) · \(TripDates.label(item.purchaseDay))")
                            .font(NightSky.text(11, relativeTo: .caption))
                            .foregroundStyle(theme.accent)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, 14).padding(.vertical, 10)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Detalhes da nota")
            .accessibilityValue(item.merchant)
            HStack(spacing: 6) {
                Text(exempt ? "Uso pessoal" : "Tributável")
                    .font(NightSky.text(10.5, relativeTo: .caption).weight(.semibold))
                    .padding(.horizontal, 10).padding(.vertical, 3)
                    .foregroundStyle(exempt ? NightSky.ink : NightSky.alertInk)
                    .background(exempt ? NightSky.blue : NightSky.alert, in: Capsule())
                    .allowsHitTesting(false)
                Button {
                    onOpenReceipt(item.id, true)
                } label: {
                    Image(systemName: "trash")
                        .font(.system(size: 14))
                        .foregroundStyle(.white)
                        .frame(width: 32, height: 32)
                        .background(NightSky.ink.opacity(0.70), in: Circle())
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Excluir nota")
            }
            .padding(.trailing, 4).padding(.top, 3)
        }
        .foregroundStyle(theme.quotaInk)
        .background(exempt ? theme.editorialCard : theme.selectedCard)
        .clipShape(RoundedRectangle(cornerRadius: 22))
        .overlay { RoundedRectangle(cornerRadius: 22).strokeBorder(theme.border).allowsHitTesting(false) }
    }
}

private struct ReceiptCardPreview: View {
    let id: String
    let model: TripReceiptsViewModel
    @State private var image: UIImage?

    var body: some View {
        GeometryReader { proxy in
            if let image {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
                    .frame(width: proxy.size.width, height: proxy.size.height)
                    .clipped()
            } else {
                Color.clear
            }
        }
        .frame(height: 92)
        .accessibilityHidden(true)
        .task(id: id) {
            guard let data = try? await IosReceiptPhotos.shared.loadPreview(model: model, id: id) else { return }
            let preview = await Task.detached { receiptThumbnail(data, maxSize: 720) }.value
            if !Task.isCancelled { image = preview }
        }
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
                Text("Informe uma palavra-chave, um valor mínimo ou ambos.")
                Text("Nome do filtro").font(.subheadline.weight(.semibold))
                TextField("Nome do filtro", text: field(\.name, event: { NewReceiptFilterEventNameChanged(value: $0) }))
                Text("Palavra-chave").font(.subheadline.weight(.semibold))
                TextField("Palavra-chave", text: field(\.keyword, event: { NewReceiptFilterEventKeywordChanged(value: $0) }))
                Text("Valor mínimo (USD)").font(.subheadline.weight(.semibold))
                TextField("Valor mínimo (USD)", text: field(\.minimumUsd, event: { NewReceiptFilterEventMinimumChanged(value: $0) }))
                    .keyboardType(.decimalPad)
                if let error = state?.error { NightSkyNotice(message: error, isError: true) }
                Button(state?.isSaving == true ? "Salvando…" : "Salvar filtro") { send(NewReceiptFilterEventSave.shared) }
                    .buttonStyle(NightSkyButtonStyle(theme: theme))
            }
            .textFieldStyle(.roundedBorder)
            .font(NightSky.text())
            .padding(24)
            .disabled(state?.isSaving == true)
        }
        .background(theme.background.ignoresSafeArea())
        .sheetHeader("Novo filtro personalizado", closeLabel: "Cancelar", busy: state?.isSaving == true, onClose: { dismiss() })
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
