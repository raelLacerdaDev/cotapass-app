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
    @Environment(\.colorScheme) private var scheme
    @StateObject private var scope: ReceiptDetailScope
    @State private var state: ReceiptDetailState?
    private var theme: NightSky { NightSky(scheme) }

    init(tripId: String, receiptId: String, mode: TripEntryMode, onDeleted: @escaping () -> Void) {
        self.onDeleted = onDeleted
        _scope = StateObject(wrappedValue: ReceiptDetailScope(tripId: tripId, receiptId: receiptId, mode: mode))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Detalhes da nota")
                    .font(NightSky.heading(32, relativeTo: .title))
                    .accessibilityAddTraits(.isHeader)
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
            .padding(24)
            .font(NightSky.text())
        }
        .background(theme.background.ignoresSafeArea())
        .toolbarVisibility(.visible, for: .navigationBar)
        .navigationBarTitleDisplayMode(.inline)
        .navigationBarBackButtonHidden(state?.isWorking == true)
        .task {
            for await value in scope.model.state { state = value }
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
        VStack(alignment: .leading, spacing: 12) {
            Text(receipt.merchant).font(NightSky.heading(24, relativeTo: .title2))
            Text("Data da compra · \(TripDates.label(receipt.purchaseDay))")
            Text("Valor original · \(receipt.amountLabel)")
            Text("Equivalente registrado · \(receipt.usdLabel)")
            if receipt.hasPhoto {
                ReceiptDetailPhoto(model: scope.model)
            } else {
                Text("Nota sem foto.")
            }
            Text("Classificação").font(NightSky.heading(21, relativeTo: .headline))
            Picker("Classificação", selection: Binding(
                get: { self.state?.selected ?? receipt.classification },
                set: { send(ReceiptDetailEventClassificationChanged(value: $0)) }
            )) {
                ForEach(ReceiptClassification.allCases, id: \.label) { value in
                    Text(value.label).tag(value)
                }
            }
            .pickerStyle(.menu)
            .disabled(state.isWorking)

            Text("Impacto na cota").font(NightSky.heading(21, relativeTo: .headline))
            if let impact = state.impact {
                Text("Usado antes · \(impact.beforeUsed)")
                Text("Usado com a classificação selecionada · \(impact.afterUsed)")
                Text("Imposto estimado · \(impact.beforeTax) → \(impact.afterTax)")
            } else {
                NightSkyNotice(message: "Impacto indisponível para os valores registrados.")
            }
            if let message = state.message { NightSkyNotice(message: message) }
            if let error = state.actionError { NightSkyNotice(message: error, isError: true) }
            Button("Salvar classificação") { send(ReceiptDetailEventSave.shared) }
                .buttonStyle(NightSkyButtonStyle(theme: theme))
                .disabled(!state.hasChanges || state.isWorking)
            Button("Excluir nota", role: .destructive) { send(ReceiptDetailEventRequestDelete.shared) }
                .disabled(state.isWorking)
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
                    .scaledToFit()
                    .frame(maxHeight: 320)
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
