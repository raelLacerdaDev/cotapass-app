import Shared
import SwiftUI

private struct PhotoRoute: Identifiable {
    let id: String
}

struct TripReceiptsView: View {
    let onAdd: () -> Void
    @Environment(\.colorScheme) private var scheme
    @StateObject private var scope: ReceiptRouteScope
    @State private var state: TripReceiptsState?
    @State private var pendingDelete: ReceiptListItem?
    @State private var selectedPhoto: PhotoRoute?
    private var theme: NightSky { NightSky(scheme) }

    init(tripId: String, onAdd: @escaping () -> Void) {
        self.onAdd = onAdd
        _scope = StateObject(wrappedValue: ReceiptRouteScope(tripId: tripId, currency: "USD"))
    }

    var body: some View {
        LazyVStack(alignment: .leading, spacing: 10) {
            Text("Notas da viagem")
                .font(NightSky.heading(24, relativeTo: .title2))
                .accessibilityAddTraits(.isHeader)
            Button("Adicionar nota", action: onAdd)
                .buttonStyle(NightSkyButtonStyle(theme: theme))

            if let message = state?.deleteError { NightSkyNotice(message: message, isError: true) }
            if let state, !state.isLoading {
                if let message = state.loadError {
                    NightSkyNotice(message: message, isError: true)
                    Button("Tentar novamente", action: scope.list.retry)
                } else if state.receipts.isEmpty {
                    Text("Nenhuma nota cadastrada.")
                } else {
                    ForEach(state.receipts, id: \.id) { item in
                        card(item, deleting: state.deletingId != nil)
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
        .alert(
            "Excluir nota?",
            isPresented: Binding(
                get: { pendingDelete != nil },
                set: { if !$0 { pendingDelete = nil } }
            ),
            presenting: pendingDelete
        ) { receipt in
            Button("Excluir", role: .destructive) {
                pendingDelete = nil
                scope.list.delete(id: receipt.id)
            }
            Button("Cancelar", role: .cancel) { pendingDelete = nil }
        } message: { receipt in
            Text("A nota de \(receipt.merchant) e sua foto serão removidas.")
        }
        .sheet(item: $selectedPhoto) { target in
            StoredReceiptPhoto(model: scope.list, id: target.id)
        }
    }

    private func card(_ item: ReceiptListItem, deleting: Bool) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(item.merchant).font(NightSky.heading(21, relativeTo: .headline))
            Text("\(item.amountLabel) · \(TripDates.label(item.purchaseDay))")
            Text(item.classificationLabel)
            HStack {
                if item.hasPhoto {
                    Button("Ver foto") { selectedPhoto = PhotoRoute(id: item.id) }
                    Spacer()
                }
                Button("Excluir nota") { pendingDelete = item }
                    .disabled(deleting)
            }
            .buttonStyle(.borderless)
            .tint(NightSky.navy)
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .foregroundStyle(NightSky.ink)
        .background(theme.card, in: RoundedRectangle(cornerRadius: 16))
    }
}

private struct StoredReceiptPhoto: View {
    let model: TripReceiptsViewModel
    let id: String
    @Environment(\.dismiss) private var dismiss
    @State private var loading = true
    @State private var preview: UIImage?

    var body: some View {
        VStack(spacing: 14) {
            Text("Foto do comprovante").font(NightSky.heading(24, relativeTo: .title2))
            if loading {
                ProgressView()
            } else if let preview {
                Image(uiImage: preview)
                    .resizable()
                    .scaledToFit()
                    .accessibilityLabel("Foto do comprovante salvo")
            } else {
                Text("Foto indisponível.")
            }
            Button("Fechar") { dismiss() }
        }
        .padding(24)
        .task {
            if let data = try? await IosReceiptPhotos.shared.load(model: model, id: id) {
                preview = await Task.detached { receiptThumbnail(data) }.value
            }
            loading = false
        }
    }
}
