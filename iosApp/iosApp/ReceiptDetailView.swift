import Shared
import SwiftUI

@MainActor
private final class ReceiptDetailScope: ObservableObject {
    private let scope: IosReceiptDetailScope
    lazy var model = scope.detail()

    init(tripId: String, receiptId: String, mode: TripEntryMode) {
        scope = IosReceiptDetailScope(tripId: tripId, receiptId: receiptId, mode: mode)
    }

    deinit { scope.close() }
}

struct ReceiptDetailView: View {
    let onDeleted: () -> Void
    let trip: TripListItem?
    let startDeleting: Bool
    @State private var deleteRequested = false
    @Environment(\.dismiss) private var dismiss
    @State private var showingDeclaration = false
    @Environment(\.colorScheme) private var scheme
    @StateObject private var scope: ReceiptDetailScope
    @State private var state: ReceiptDetailState?
    private var theme: NightSky { NightSky(scheme) }

    init(tripId: String, receiptId: String, mode: TripEntryMode, trip: TripListItem?, startDeleting: Bool, onDeleted: @escaping () -> Void) {
        self.onDeleted = onDeleted
        self.trip = trip
        self.startDeleting = startDeleting
        _scope = StateObject(wrappedValue: ReceiptDetailScope(tripId: tripId, receiptId: receiptId, mode: mode))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                HStack(spacing: 8) {
                    Button { dismiss() } label: {
                        Image(systemName: "arrow.left").frame(width: 44, height: 44).contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Minha viagem")
                    .disabled(state?.isWorking == true)
                    VStack(spacing: 2) {
                        Text(state?.receipt?.merchant ?? "Detalhes da nota")
                            .font(NightSky.heading(20, relativeTo: .title))
                            .accessibilityAddTraits(.isHeader)
                        if let receipt = state?.receipt {
                            Text(receipt.classificationLabel)
                                .font(NightSky.heading(13, relativeTo: .subheadline).italic())
                                .foregroundStyle(theme.warningInk)
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .multilineTextAlignment(.center)
                    Button { send(ReceiptDetailEventRequestDelete.shared) } label: {
                        Image(systemName: "trash").frame(width: 44, height: 44).contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .foregroundStyle(theme.warningInk)
                    .accessibilityLabel("Excluir nota")
                    .disabled(state?.isWorking == true || state?.receipt == nil)
                }
                NightSkyDivider()
                    .stroke(theme.accent.opacity(0.30), style: StrokeStyle(lineWidth: 1.4, lineCap: .round))
                    .frame(height: 14).padding(.horizontal, 12)
                    .accessibilityHidden(true)
                if let state, !state.isLoading {
                    if let error = state.loadError {
                        NightSkyNotice(message: error, isError: true)
                        Button("Tentar novamente") { send(ReceiptDetailEventRetry.shared) }
                    } else if let receipt = state.receipt {
                        detail(receipt, state: state)
                    } else {
                        NightSkyNotice(message: "Nota indisponível.")
                    }
                } else {
                    ProgressView()
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .nightSkyContent()
            .padding(.vertical, 12)
            .font(NightSky.text())
        }
        .background(theme.background.ignoresSafeArea())
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if let state, state.receipt != nil {
                VStack(spacing: 4) {
                    Button("Salvar alterações na cota") { send(ReceiptDetailEventSave.shared) }
                        .buttonStyle(NightSkyButtonStyle(theme: theme))
                        .disabled(state.isWorking)
                    if trip != nil {
                        Button { showingDeclaration = true } label: {
                            Label("Exportar resumo para e-DBV (TXT)", systemImage: "arrow.down.to.line")
                                .font(NightSky.text(12).weight(.semibold))
                        }
                        .buttonStyle(NightSkyTextButtonStyle())
                        .disabled(state.isWorking)
                    }
                }
                .nightSkyContent()
                .padding(.top, 8)
                .background(theme.background)
            }
        }
        .sheet(isPresented: $showingDeclaration) {
            if let trip {
                DetailDeclarationSheet(trip: trip).presentationDragIndicator(.visible)
            }
        }
        .toolbarVisibility(.hidden, for: .navigationBar)
        .navigationBarBackButtonHidden(true)
        .task {
            for await value in scope.model.state {
                state = value
                if startDeleting, value.receipt != nil, !deleteRequested {
                    deleteRequested = true
                    send(ReceiptDetailEventRequestDelete.shared)
                }
            }
        }
        .task {
            for await effect in scope.model.effects {
                switch onEnum(of: effect) {
                case .deleted: onDeleted()
                }
            }
        }
        .alert("Excluir nota?", isPresented: Binding(
            get: { state?.confirmDelete == true },
            set: { if !$0 && state?.confirmDelete == true { send(ReceiptDetailEventCancelDelete.shared) } }
        )) {
            Button("Excluir", role: .destructive) { send(ReceiptDetailEventConfirmDelete.shared) }
            Button("Cancelar", role: .cancel) { send(ReceiptDetailEventCancelDelete.shared) }
        } message: {
            Text("A nota e sua foto serão removidas da viagem.")
        }
    }

    private func detail(_ receipt: ReceiptListItem, state: ReceiptDetailState) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            if receipt.hasPhoto {
                let arch = UnevenRoundedRectangle(topLeadingRadius: 100, bottomLeadingRadius: 0,
                                                   bottomTrailingRadius: 0, topTrailingRadius: 100)
                ReceiptDetailPhoto(model: scope.model)
                    .frame(width: 200, height: 190)
                    .background(theme.field)
                    .overlay(alignment: .bottom) {
                        HStack(spacing: 5) {
                            Label("Comprovante", systemImage: "checkmark.seal")
                                .padding(.horizontal, 8).padding(.vertical, 7)
                                .foregroundStyle(theme.onAccent)
                                .background(theme.accent, in: Capsule())
                            Spacer(minLength: 0)
                            Text(receipt.editorialUsd)
                                .foregroundStyle(.white)
                                .padding(.horizontal, 8).padding(.vertical, 4)
                                .background(NightSky.ink.opacity(0.85), in: Capsule())
                        }
                        .font(NightSky.text(10, relativeTo: .caption).weight(.semibold))
                        .padding(12)
                    }
                    .clipShape(arch)
                    .overlay { arch.strokeBorder(theme.accent.opacity(0.22), lineWidth: 2).allowsHitTesting(false) }
                    .shadow(color: .black.opacity(0.12), radius: 2, y: 2)
                    .frame(maxWidth: .infinity)
            }
            VStack(spacing: 0) {
                detailRow("TOTAL DA NOTA", icon: "dollarsign") {
                    Text("\(receipt.editorialUsd) USD").font(NightSky.text(14).weight(.bold))
                    if receipt.currencyCode != "USD" {
                        Text("Valor original · \(receipt.amountLabel)").foregroundStyle(theme.accent)
                    }
                    Text(TripDates.label(receipt.purchaseDay)).foregroundStyle(theme.secondaryInk)
                }
                Divider()
                detailRow("CLASSIFICAÇÃO ALFANDEGÁRIA", icon: "checkmark.shield", warning: true, headingAction: AnyView(
                    Toggle("Alternar classificação alfandegária", isOn: Binding(
                        get: { (self.state?.selected ?? receipt.classification) == .personalUseExempt },
                        set: { send(ReceiptDetailEventClassificationChanged(value: $0 ? .personalUseExempt : .quota)) }
                    ))
                    .toggleStyle(NightSkyToggleStyle(theme: theme, inactiveTrack: theme.warningInk))
                    .disabled(state.isWorking)
                )) {
                    ViewThatFits(in: .horizontal) {
                        HStack(spacing: 4) { classifications(receipt, state: state) }
                        VStack(spacing: 4) { classifications(receipt, state: state) }
                    }
                    .padding(4)
                    .background(theme.background, in: RoundedRectangle(cornerRadius: 16))
                    .disabled(state.isWorking)
                }
                Divider()
                detailRow("IMPACTO NO IMPOSTO", icon: "receipt", warning: true) {
                    if let impact = state.impact {
                        let tax = impact.beforeTax == impact.afterTax ? impact.afterTax : "\(impact.beforeTax) → \(impact.afterTax)"
                        let used = impact.beforeUsed == impact.afterUsed ? impact.afterUsed : "\(impact.beforeUsed) → \(impact.afterUsed)"
                        Text("Imposto estimado · \(tax)").fontWeight(.semibold).foregroundStyle(theme.warningInk)
                        Text("Cota utilizada · \(used)").foregroundStyle(theme.secondaryInk)
                    } else {
                        Text("Impacto indisponível para os valores registrados.")
                    }
                }
            }
            .background(theme.field, in: RoundedRectangle(cornerRadius: 22))
            .overlay { RoundedRectangle(cornerRadius: 22).strokeBorder(theme.border).allowsHitTesting(false) }
            if let message = state.message { NightSkyNotice(message: message) }
            if let error = state.actionError { NightSkyNotice(message: error, isError: true) }
        }
    }

    private func detailRow<RowContent: View>(_ label: String, icon: String, warning: Bool = false, headingAction: AnyView? = nil,
                                             @ViewBuilder content: () -> RowContent) -> some View {
        let ink = warning ? theme.warningInk : theme.accent
        return HStack(alignment: .top, spacing: 12) {
            Image(systemName: icon)
                .font(.system(size: 16))
                .foregroundStyle(ink)
                .frame(width: 36, height: 36)
                .background(ink.opacity(0.17), in: Circle())
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 5) {
                HStack(spacing: 6) {
                    Text(label)
                        .font(NightSky.text(11, relativeTo: .caption).weight(.semibold)).tracking(0.5)
                        .foregroundStyle(theme.secondaryInk)
                        .accessibilityAddTraits(.isHeader)
                    Spacer(minLength: 0)
                    headingAction
                }
                content()
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }.padding(14)
    }

    private func classifications(_ receipt: ReceiptListItem, state: ReceiptDetailState) -> some View {
        ForEach(ReceiptClassification.allCases, id: \.label) { value in
            let selected = (state.selected ?? receipt.classification) == value
            Button {
                send(ReceiptDetailEventClassificationChanged(value: value))
            } label: {
                let taxable = value == .quota
                let limit = trip?.quotaCard.map { " (\($0.limit))" } ?? ""
                Text(taxable ? "Entra na cota" + limit : "Item de uso pessoal (Isento)")
                    .font(NightSky.text(11, relativeTo: .caption).weight(.semibold))
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .padding(.horizontal, 4)
                    .foregroundStyle(selected && taxable ? (scheme == .dark ? .white : theme.warningInk) : theme.secondaryInk)
                    .background(selected ? (scheme == .dark && taxable ? Color(red: 0.55, green: 0.29, blue: 0.20) : theme.field) : .clear,
                                in: RoundedRectangle(cornerRadius: 12))
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityAddTraits(selected ? .isSelected : [])
        }
    }

    private func send(_ event: any ReceiptDetailEvent) {
        scope.model.onEvent(event: event)
        state = scope.model.state.value
    }
}

private struct ReceiptDetailPhoto: View {
    let model: ReceiptDetailViewModel
    @State private var loading = true
    @State private var preview: UIImage?

    var body: some View {
        Group {
            if loading {
                ProgressView()
            } else if let preview {
                Image(uiImage: preview)
                    .resizable()
                    .scaledToFill()
                    .frame(width: 200, height: 190)
                    .clipped()
                    .overlay {
                        LinearGradient(colors: [.clear, NightSky.ink.opacity(0.65)], startPoint: .center, endPoint: .bottom)
                            .allowsHitTesting(false)
                    }
                    .accessibilityLabel("Foto do comprovante salvo")
            } else {
                Text("Foto indisponível.")
            }
        }
        .task {
            if let data = try? await IosReceiptPhotos.shared.loadDetail(model: model) {
                preview = await Task.detached { receiptThumbnail(data) }.value
            }
            loading = false
        }
    }
}


private struct DetailDeclarationSheet: View {
    let trip: TripListItem
    @StateObject private var scope: ReceiptRouteScope
    @State private var preview: DeclarationPreview?

    init(trip: TripListItem) {
        self.trip = trip
        _scope = StateObject(wrappedValue: ReceiptRouteScope(tripId: trip.id, currency: trip.currencyCode, mode: trip.entryMode))
    }

    var body: some View {
        DeclarationView(preview: preview)
            .task {
                for await value in scope.list.state { preview = value.declaration(trip: trip) }
            }
    }
}
