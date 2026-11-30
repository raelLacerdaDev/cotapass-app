import AVFoundation
import PhotosUI
import Shared
import SwiftUI

@MainActor
final class ReceiptRouteScope: ObservableObject {
    private let scope: IosReceiptScope
    lazy var scanner = scope.scanner()
    lazy var list = scope.list()
    lazy var filter = scope.filter()

    init(tripId: String, currency: String, mode: TripEntryMode = .air) {
        scope = IosReceiptScope(
            tripId: tripId,
            currency: currency,
            todayEpochDay: TripDates.epochDay(TripDates.today()),
            mode: mode
        )
    }

    deinit { scope.close() }
}

struct ReceiptScannerView: View {
    let onSaved: () -> Void
    @Environment(\.colorScheme) private var scheme
    @StateObject private var scope: ReceiptRouteScope
    @State private var state: ReceiptScannerState?
    @State private var pickerItem: PhotosPickerItem?
    @State private var isImporting = false
    @State private var dateOpen = false
    @State private var checkingCamera = false
    @State private var showingCamera = false
    @State private var cameraError: String?
    @State private var showCameraSettings = false
    @State private var capturedImage: UIImage?
    @State private var preview: UIImage?
    private var theme: NightSky { NightSky(scheme) }
    private var canPick: Bool {
        !isImporting && !checkingCamera && !showingCamera && state?.isBusy != true
    }

    init(tripId: String, currency: String, onSaved: @escaping () -> Void) {
        self.onSaved = onSaved
        _scope = StateObject(wrappedValue: ReceiptRouteScope(tripId: tripId, currency: currency))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Adicionar nota")
                    .font(NightSky.heading(32, relativeTo: .title))
                    .accessibilityAddTraits(.isHeader)
                PhotosPicker(selection: $pickerItem, matching: .images, preferredItemEncoding: .current) {
                    Text((state?.photoRevision ?? 0) == 0 ? "Selecionar foto" : "Trocar foto")
                }
                .buttonStyle(.bordered)
                .disabled(!canPick)
                Button("Tirar foto") {
                    cameraError = nil
                    showCameraSettings = false
                    checkingCamera = true
                }
                .buttonStyle(NightSkyTextButtonStyle())
                .disabled(!canPick)
                if let cameraError {
                    NightSkyNotice(message: cameraError, isError: true)
                    if showCameraSettings, let url = URL(string: UIApplication.openSettingsURLString) {
                        Link("Abrir Ajustes do iOS", destination: url)
                    }
                }
                if let preview {
                    Image(uiImage: preview)
                        .resizable()
                        .scaledToFit()
                        .frame(maxWidth: .infinity, maxHeight: 160)
                        .accessibilityLabel("Foto selecionada do comprovante")
                }
                if isImporting {
                    ProgressView()
                } else if state?.phase == .reading {
                    ProgressView()
                    Text("Lendo texto do recibo…")
                    Button("Cancelar leitura") { send(ReceiptScannerEventCancelReading.shared) }
                        .buttonStyle(NightSkyTextButtonStyle())
                } else if let state, state.canReview {
                    Text("Confira os dados do recibo antes de salvar.")
                    fields(state).disabled(state.isBusy)
                }
                if let message = state?.error {
                    NightSkyNotice(message: message, isError: true)
                }
                if let state, state.canReview {
                    Button(state.isBusy ? "Salvando…" : "Salvar nota") {
                        send(ReceiptScannerEventSave.shared)
                    }
                    .buttonStyle(NightSkyButtonStyle(theme: theme))
                    .disabled(state.isBusy || isImporting)
                }
            }
            .font(NightSky.text())
            .padding(24)
        }
        .background(theme.background.ignoresSafeArea())
        .toolbarVisibility(.visible, for: .navigationBar)
        .navigationBarTitleDisplayMode(.inline)
        .navigationBarBackButtonHidden(state?.phase == .saving)
        .task {
            for await value in scope.scanner.state {
                state = value
            }
        }
        .task {
            for await effect in scope.scanner.effects {
                switch onEnum(of: effect) {
                case .saved: onSaved()
                }
            }
        }
        .task(id: pickerItem) {
            guard let item = pickerItem else { return }
            isImporting = true
            cameraError = nil
            defer {
                if pickerItem == item {
                    isImporting = false
                    pickerItem = nil
                }
            }
            do {
                let photo = try await loadReceiptImage(item)
                guard !Task.isCancelled else { return }
                IosReceiptPhotos.shared.select(model: scope.scanner, data: photo)
            } catch {
                guard !Task.isCancelled else { return }
                send(ReceiptScannerEventImportFailed.shared)
            }
        }
        .task(id: state?.photoRevision) {
            if let data = IosReceiptPhotos.shared.selected(model: scope.scanner) {
                let image = await Task.detached { receiptThumbnail(data) }.value
                if !Task.isCancelled { preview = image }
            }
        }
        .task(id: checkingCamera) {
            guard checkingCamera else { return }
            await prepareCamera()
        }
        .fullScreenCover(isPresented: $showingCamera, onDismiss: importCapture) {
            ReceiptCamera(
                onComplete: { image in
                    capturedImage = image
                    isImporting = true
                    showingCamera = false
                },
                onCancel: { showingCamera = false },
                onFailure: {
                    showingCamera = false
                    send(ReceiptScannerEventImportFailed.shared)
                }
            )
            .ignoresSafeArea()
        }
        .sheet(isPresented: $dateOpen) {
            TripDatePicker(
                title: "Data da compra",
                initialDate: state.map { TripDates.date($0.purchaseDay) } ?? TripDates.today(),
                onCancel: { dateOpen = false }
            ) { day in
                send(ReceiptScannerEventDateChanged(day: day))
                dateOpen = false
            }
        }
    }

    private func prepareCamera() async {
        defer { checkingCamera = false }
        guard UIImagePickerController.isSourceTypeAvailable(.camera) else {
            cameraError = "Câmera indisponível neste dispositivo. Selecione uma foto."
            return
        }
        let status = AVCaptureDevice.authorizationStatus(for: .video)
        let allowed = if status == .notDetermined {
            await AVCaptureDevice.requestAccess(for: .video)
        } else {
            status == .authorized
        }
        guard !Task.isCancelled else { return }
        if allowed {
            showingCamera = true
        } else {
            showCameraSettings = status != .restricted
            cameraError = status == .restricted
                ? "O acesso à câmera está restrito neste dispositivo. Selecione uma foto."
                : "O acesso à câmera está desativado. Permita nos Ajustes do iOS ou selecione uma foto."
        }
    }

    private func importCapture() {
        guard let image = capturedImage else { return }
        capturedImage = nil
        defer { isImporting = false }
        guard let data = encodeReceiptCapture(image) else {
            send(ReceiptScannerEventImportFailed.shared)
            return
        }
        IosReceiptPhotos.shared.select(model: scope.scanner, data: data)
        state = scope.scanner.state.value
    }

    private func fields(_ state: ReceiptScannerState) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            TextField("Estabelecimento", text: Binding(
                get: { self.state?.merchant ?? "" },
                set: { send(ReceiptScannerEventMerchantChanged(value: $0)) }
            ), prompt: Text("Estabelecimento").foregroundStyle(theme.fieldPrompt))
            .textFieldStyle(.roundedBorder)
            .accessibilityIdentifier("receipt-merchant")

            Picker("Moeda da compra", selection: Binding(
                get: { self.state?.currency ?? .usd },
                set: { send(ReceiptScannerEventCurrencyChanged(value: $0)) }
            )) {
                ForEach(ReceiptCurrency.allCases, id: \.code) { currency in
                    Text(currency.code).tag(currency)
                }
            }
            .pickerStyle(.menu)

            amountField("Valor original", text: Binding(
                get: { self.state?.originalAmount ?? "" },
                set: { send(ReceiptScannerEventAmountChanged(value: $0)) }
            ))
            if state.currency != .usd {
                amountField("Equivalente em USD", text: Binding(
                    get: { self.state?.usdAmount ?? "" },
                    set: { send(ReceiptScannerEventUsdAmountChanged(value: $0)) }
                ))
            }
            Picker("Classificação", selection: Binding(
                get: { self.state?.classification ?? .quota },
                set: { send(ReceiptScannerEventClassificationChanged(value: $0)) }
            )) {
                ForEach(ReceiptClassification.allCases, id: \.name) { classification in
                    Text(classification.label).tag(classification)
                }
            }
            .pickerStyle(.inline)
            Button("Data da compra · \(TripDates.label(state.purchaseDay))") { dateOpen = true }
                .buttonStyle(.bordered)
        }
    }

    private func amountField(_ label: String, text: Binding<String>) -> some View {
        TextField(label, text: text, prompt: Text(label).foregroundStyle(theme.fieldPrompt))
            .textFieldStyle(.roundedBorder)
            .keyboardType(.decimalPad)
    }

    private func send(_ event: any ReceiptScannerEvent) {
        scope.scanner.onEvent(event: event)
        state = scope.scanner.state.value
    }
}
