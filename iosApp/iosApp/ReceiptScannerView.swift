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
    let destination: String?
    let currency: String
    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var scheme
    @StateObject private var scope: ReceiptRouteScope
    @State private var state: ReceiptScannerState?
    @State private var pickerItem: PhotosPickerItem?
    @State private var isImporting = false
    @State private var needsPhoto = false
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

    init(tripId: String, destination: String?, currency: String, onSaved: @escaping () -> Void) {
        self.onSaved = onSaved
        self.destination = destination
        self.currency = currency
        _scope = StateObject(wrappedValue: ReceiptRouteScope(tripId: tripId, currency: currency))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 9) {
                HStack(spacing: 9) {
                    NightSkyIconButton(icon: "arrow.left", label: "Voltar à viagem") { dismiss() }
                        .disabled(state?.phase == .saving)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Adicionar Nota")
                            .font(NightSky.heading(23, relativeTo: .title))
                            .accessibilityAddTraits(.isHeader)
                        if let destination {
                            Text("Destino ativo: \(destination) • \(currency)")
                                .font(NightSky.text(11, relativeTo: .caption))
                                .foregroundStyle(theme.secondaryInk)
                        }
                    }
                }
                if (state?.photoRevision ?? 0) == 0 {
                    VStack(spacing: 6) {
                        Button(action: startCamera) {
                            VStack(spacing: 6) {
                                Image(systemName: "camera")
                                    .font(.system(size: 16))
                                    .foregroundStyle(theme.accent)
                                    .frame(width: 36, height: 36)
                                    .background(theme.accent.opacity(0.15), in: Circle())
                                Text("Toque para fotografar o cupom ou carregar imagem")
                                    .font(NightSky.text(11.5).weight(.semibold))
                                    .frame(maxWidth: 220)
                                Text("Leitura automática do recibo")
                                    .font(NightSky.text(11))
                                    .foregroundStyle(theme.secondaryInk)
                            }
                            .multilineTextAlignment(.center)
                            .frame(maxWidth: .infinity, minHeight: 44)
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Tirar foto")
                        picker("Carregar foto do dispositivo", accessibility: "Selecionar foto")
                    }
                    .disabled(!canPick)
                    .padding(12)
                    .frame(minHeight: 150)
                    .background(theme.field, in: RoundedRectangle(cornerRadius: 20))
                    .overlay {
                        RoundedRectangle(cornerRadius: 20)
                            .strokeBorder(theme.accent.opacity(0.32), style: StrokeStyle(lineWidth: 2, dash: [4, 2]))
                            .allowsHitTesting(false)
                    }
                } else {
                    GeometryReader { proxy in
                        ZStack(alignment: .topLeading) {
                            Color(red: 15 / 255, green: 19 / 255, blue: 26 / 255)
                            if let preview {
                                Image(uiImage: preview)
                                    .resizable().scaledToFill()
                                    .frame(width: proxy.size.width, height: proxy.size.height)
                                    .clipped().opacity(0.65)
                                    .accessibilityLabel("Foto selecionada do comprovante")
                            }
                            ScannerFrame(reading: state?.phase == .reading).padding(10)
                            Text(state?.phase == .reading ? "Lendo texto do recibo…" : "Revise os dados do recibo")
                                .font(NightSky.text(11, relativeTo: .caption).weight(.semibold))
                                .foregroundStyle(NightSky.ink)
                                .padding(.horizontal, 9).padding(.vertical, 5)
                                .background(Color(red: 138 / 255, green: 184 / 255, blue: 240 / 255), in: Capsule())
                                .padding(10)
                        }
                    }
                    .frame(height: 104)
                    .clipShape(RoundedRectangle(cornerRadius: 20))
                    if state?.canReview == true {
                        HStack {
                            Button("Tirar foto", action: startCamera).buttonStyle(NightSkyTextButtonStyle())
                            picker("Trocar foto", accessibility: "Trocar foto")
                        }.disabled(!canPick)
                    }
                }
                if let cameraError {
                    NightSkyNotice(message: cameraError, isError: true)
                    if showCameraSettings, let url = URL(string: UIApplication.openSettingsURLString) {
                        Link("Abrir Ajustes do iOS", destination: url)
                    }
                }
                if isImporting { ProgressView() }
                if state?.phase == .reading {
                    Button("Cancelar leitura") { send(ReceiptScannerEventCancelReading.shared) }
                        .buttonStyle(NightSkyTextButtonStyle())
                }
                fields(state ?? scope.scanner.state.value)
                if let message = state?.error { NightSkyNotice(message: message, isError: true) }
            }
            .font(NightSky.text())
            .frame(maxWidth: .infinity, alignment: .leading)
            .nightSkyContent()
            .padding(.vertical, 12)
        }
        .background(theme.background.ignoresSafeArea())
        .safeAreaInset(edge: .bottom, spacing: 0) {
            VStack(alignment: .leading, spacing: 4) {
                if needsPhoto && (state?.photoRevision ?? 0) == 0 {
                    Text("Fotografe o recibo ou escolha uma imagem antes de salvar.")
                        .font(NightSky.text(11, relativeTo: .caption))
                        .foregroundStyle(theme.warningInk)
                }
                Button {
                    if state?.canReview == true {
                        send(ReceiptScannerEventSave.shared)
                    } else {
                        needsPhoto = true
                    }
                } label: {
                    Label(state?.phase == .saving ? "Salvando…" : "Salvar Nota na Viagem", systemImage: "plus")
                }
                .buttonStyle(NightSkyButtonStyle(theme: theme))
                .disabled(!canPick)
            }
            .nightSkyContent()
            .padding(.vertical, 8)
            .background(theme.background)
        }
        .toolbarVisibility(.hidden, for: .navigationBar)
        .navigationBarBackButtonHidden(true)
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

    private func startCamera() {
        cameraError = nil
        showCameraSettings = false
        checkingCamera = true
    }

    private func picker(_ label: String, accessibility: String) -> some View {
        PhotosPicker(selection: $pickerItem, matching: .images, preferredItemEncoding: .current) {
            Label(label, systemImage: "square.and.arrow.up")
                .font(NightSky.text(11, relativeTo: .caption).weight(.semibold))
                .foregroundStyle(theme.accent)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(theme.background, in: Capsule())
                .overlay { Capsule().strokeBorder(theme.accent.opacity(0.24)).allowsHitTesting(false) }
                .frame(minHeight: 36)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(accessibility)
    }

    private func fields(_ state: ReceiptScannerState) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            VStack(alignment: .leading, spacing: 6) {
                fieldLabel("ESTABELECIMENTO")
                scannerInput("Estabelecimento", hint: "Ex: Walgreens Pharmacy", text: Binding(
                    get: { self.state?.merchant ?? "" },
                    set: { send(ReceiptScannerEventMerchantChanged(value: $0)) }
                ))
                .accessibilityIdentifier("receipt-merchant")
                HStack(alignment: .top, spacing: 8) {
                    VStack(alignment: .leading, spacing: 3) {
                        fieldLabel("VALOR ORIGINAL (\(state.currency.code))")
                        scannerInput("Valor original", hint: "0,00", text: Binding(
                            get: { self.state?.originalAmount ?? "" },
                            set: { send(ReceiptScannerEventAmountChanged(value: $0)) }
                        ))
                        .keyboardType(.decimalPad)
                    }
                    .frame(maxWidth: .infinity)
                    VStack(alignment: .leading, spacing: 3) {
                        fieldLabel("EQUIVALENTE (USD)")
                        if state.currency == .usd {
                            Text(state.originalAmount.isEmpty ? "0,00" : state.originalAmount)
                                .font(NightSky.text(12.5))
                                .foregroundStyle(theme.secondaryInk)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(.horizontal, 12).padding(.vertical, 8)
                                .background(theme.background, in: RoundedRectangle(cornerRadius: 12))
                                .overlay { RoundedRectangle(cornerRadius: 12).strokeBorder(theme.border).allowsHitTesting(false) }
                        } else {
                            scannerInput("Equivalente em USD", hint: "0,00", text: Binding(
                                get: { self.state?.usdAmount ?? "" },
                                set: { send(ReceiptScannerEventUsdAmountChanged(value: $0)) }
                            ))
                            .keyboardType(.decimalPad)
                        }
                    }
                    .frame(maxWidth: .infinity)
                }
                Divider()
                HStack {
                    Text("Total Geral").font(NightSky.text(11).weight(.semibold)).foregroundStyle(theme.accent)
                    Spacer()
                    let total = state.currency == .usd ? state.originalAmount : state.usdAmount
                    Text("US$ \(total.isEmpty ? "0,00" : total)")
                        .font(NightSky.heading(19, relativeTo: .headline))
                }
            }
            .padding(10)
            .background(theme.field, in: RoundedRectangle(cornerRadius: 20))
            .overlay { RoundedRectangle(cornerRadius: 20).strokeBorder(theme.border).allowsHitTesting(false) }

            fieldLabel("CLASSIFICAÇÃO ALFANDEGÁRIA")
            ForEach(ReceiptClassification.allCases, id: \.name) { classification in
                let selected = state.classification == classification
                let taxable = classification == .quota
                let ink = selected && taxable ? theme.warningInk : theme.secondaryInk
                Button {
                    send(ReceiptScannerEventClassificationChanged(value: classification))
                } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 3) {
                            Text(taxable ? "Bens para Cota / Eletrônicos" : "Uso Pessoal / Roupas / Calçados")
                                .font(NightSky.text(11.5).weight(.semibold))
                            Text(taxable ? "Consome o limite da viagem." : "Isento de imposto, não consome a cota.")
                                .font(NightSky.text(11, relativeTo: .caption))
                        }
                        Spacer(minLength: 8)
                        Image(systemName: selected ? "checkmark.circle.fill" : "circle")
                            .accessibilityHidden(true)
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 9)
                    .frame(minHeight: 44)
                    .foregroundStyle(ink)
                    .background(selected && taxable ? theme.warningInk.opacity(0.17) : theme.field, in: RoundedRectangle(cornerRadius: 16))
                    .overlay {
                        RoundedRectangle(cornerRadius: 16).strokeBorder(selected ? ink.opacity(0.45) : .clear).allowsHitTesting(false)
                    }
                }
                .buttonStyle(ScannerClassificationStyle())
                .accessibilityAddTraits(selected ? .isSelected : [])
            }
            if state.canReview {
                Picker("Moeda da compra", selection: Binding(
                    get: { self.state?.currency ?? .usd },
                    set: { send(ReceiptScannerEventCurrencyChanged(value: $0)) }
                )) {
                    ForEach(ReceiptCurrency.allCases, id: \.code) { currency in
                        Text(currency.code).tag(currency)
                    }
                }.pickerStyle(.menu)
                Button("Data da compra · \(TripDates.label(state.purchaseDay))") { dateOpen = true }
                    .buttonStyle(.bordered)
            }
        }
        .disabled(!state.canReview || state.isBusy)
    }

    private func fieldLabel(_ label: String) -> some View {
        Text(label).font(NightSky.text(11, relativeTo: .caption).weight(.semibold))
            .tracking(0.4).foregroundStyle(theme.secondaryInk)
    }

    private func scannerInput(_ label: String, hint: String, text: Binding<String>) -> some View {
        TextField(label, text: text, prompt: Text(hint).foregroundStyle(theme.secondaryInk))
            .textFieldStyle(.plain)
            .font(NightSky.text(12.5))
            .padding(.horizontal, 12).padding(.vertical, 8)
            .background(theme.background, in: RoundedRectangle(cornerRadius: 12))
            .overlay { RoundedRectangle(cornerRadius: 12).strokeBorder(theme.border).allowsHitTesting(false) }
    }

    private func send(_ event: any ReceiptScannerEvent) {
        scope.scanner.onEvent(event: event)
        state = scope.scanner.state.value
    }
}


private struct ScannerClassificationStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.opacity(configuration.isPressed ? 0.8 : 1)
    }
}

private struct ScannerFrame: View {
    let reading: Bool
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private let blue = Color(red: 138 / 255, green: 184 / 255, blue: 240 / 255)

    var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            Path { path in
                for x in [0.0, size.width] {
                    for y in [0.0, size.height] {
                        let horizontal = x == 0 ? 13.0 : -13.0
                        let vertical = y == 0 ? 13.0 : -13.0
                        path.move(to: CGPoint(x: x + horizontal, y: y))
                        path.addLine(to: CGPoint(x: x, y: y))
                        path.addLine(to: CGPoint(x: x, y: y + vertical))
                    }
                }
            }
            .stroke(blue, style: StrokeStyle(lineWidth: 2, lineCap: .round, lineJoin: .round))

            if reading && !reduceMotion {
                TimelineView(.animation) { context in
                    let cycle = context.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 2.8)
                    let fraction = (1 - cos(cycle / 2.8 * 2 * .pi)) / 2
                    LinearGradient(colors: [.clear, blue, .clear], startPoint: .leading, endPoint: .trailing)
                        .frame(height: 2)
                        .position(x: size.width / 2, y: 1 + (size.height - 2) * fraction)
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}
