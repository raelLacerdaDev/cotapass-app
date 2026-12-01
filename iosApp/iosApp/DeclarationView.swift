import Shared
import SwiftUI
import UIKit

struct DeclarationView: View {
    let preview: DeclarationPreview?
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dismiss) private var dismiss
    @Environment(\.dynamicTypeSize) private var typeSize
    @State private var detent: PresentationDetent = .fraction(0.68)
    @State private var expanded = false
    @State private var isWorking = false
    @State private var error: String?
    @State private var shareFile: DeclarationFile?
    private var theme: NightSky { NightSky(scheme) }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                if let preview {
                    Text(preview.destination).font(NightSky.text(17).weight(.semibold))
                    Text("Extrato local de apoio. A declaração é enviada pelo serviço da Receita Federal.")
                        .foregroundStyle(theme.secondaryInk)
                    VStack(alignment: .leading, spacing: 12) {
                        ForEach(preview.totals, id: \.label) { amount in
                            if amount.metric == .tax { Divider() }
                            let layout = typeSize.isAccessibilitySize ? AnyLayout(VStackLayout(alignment: .leading)) : AnyLayout(HStackLayout(alignment: .firstTextBaseline))
                            layout {
                                Text(amount.label).font(NightSky.text(14))
                                if !typeSize.isAccessibilitySize { Spacer(minLength: 8) }
                                VStack(alignment: typeSize.isAccessibilitySize ? .leading : .trailing, spacing: 2) {
                                    Text(amount.usd).font(NightSky.text(15).weight(.semibold))
                                        .foregroundStyle(amount.metric == .tax ? theme.warningInk : theme.quotaInk)
                                    if let converted = amount.converted {
                                        Text(converted).font(NightSky.text(12, relativeTo: .caption)).foregroundStyle(theme.secondaryInk)
                                    }
                                }
                            }
                            .accessibilityElement(children: .combine)
                        }
                    }
                    .padding(16)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(theme.field, in: RoundedRectangle(cornerRadius: 16))
                    DisclosureGroup("Ver extrato completo", isExpanded: $expanded) {
                        Text(verbatim: preview.text).textSelection(.enabled)
                    }
                } else {
                    NightSkyNotice(message: "Resumo indisponível.")
                }
                if let url = URL(string: CustomsGuide.shared.declarationServiceUrl) {
                    Link("Serviço oficial da Receita Federal", destination: url)
                }
            }
            .font(NightSky.text())
            .padding(.horizontal, 20)
            .padding(.vertical, 12)
        }
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: 10) {
                if isWorking { ProgressView() }
                if let error { NightSkyNotice(message: error, isError: true) }
                Button("Compartilhar .txt", action: share)
                    .buttonStyle(NightSkyButtonStyle(theme: theme))
                    .disabled(preview == nil || isWorking)
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 8)
            .background(theme.background)
        }
        .background(theme.background.ignoresSafeArea())
        .sheetHeader("Resumo e-DBV", closeLabel: "Fechar", busy: isWorking, onClose: { dismiss() })
        .tint(theme.accent)
        .presentationDetents(typeSize.isAccessibilitySize ? [.large] : [.fraction(0.68), .large], selection: $detent)
        .onChange(of: typeSize, initial: true) { _, size in
            if size.isAccessibilitySize { detent = .large }
        }
        .onChange(of: expanded) { _, open in
            if open { detent = .large }
        }
        .interactiveDismissDisabled(isWorking)
        .sheet(item: $shareFile) { file in
            DeclarationShareSheet(file: file) { activityError in
                if activityError { error = "Não foi possível compartilhar o extrato. Tente novamente." }
                shareFile = nil
            }
        }
    }

    private func share() {
        guard let text = preview?.text, !isWorking else { return }
        isWorking = true
        error = nil
        Task {
            defer { isWorking = false }
            do {
                shareFile = try await Task.detached { try DeclarationFile.write(text) }.value
            } catch {
                self.error = "Não foi possível preparar o extrato. Tente novamente."
            }
        }
    }
}

private struct DeclarationFile: Identifiable, Sendable {
    let url: URL
    var id: URL { url }

    static func write(_ text: String) throws -> Self {
        let manager = FileManager.default
        let directory = manager.temporaryDirectory.appendingPathComponent("CotaPassDeclarations", isDirectory: true)
        try manager.createDirectory(at: directory, withIntermediateDirectories: true)
        let cutoff = Date.now.addingTimeInterval(-24 * 60 * 60)
        let existing = try? manager.contentsOfDirectory(at: directory, includingPropertiesForKeys: [.contentModificationDateKey])
        for file in existing ?? [] where file.pathExtension == "txt" {
            if let date = try? file.resourceValues(forKeys: [.contentModificationDateKey]).contentModificationDate,
               date < cutoff {
                try? manager.removeItem(at: file)
            }
        }
        let url = directory.appendingPathComponent("CotaPass-eDBV-\(UUID().uuidString).txt")
        try Data(text.utf8).write(to: url, options: .atomic)
        return Self(url: url)
    }
}

private struct DeclarationShareSheet: UIViewControllerRepresentable {
    let file: DeclarationFile
    let onFinished: (Bool) -> Void

    func makeUIViewController(context: Context) -> UIActivityViewController {
        let controller = UIActivityViewController(activityItems: [file.url], applicationActivities: nil)
        controller.completionWithItemsHandler = { _, _, _, error in
            try? FileManager.default.removeItem(at: file.url)
            onFinished(error != nil)
        }
        return controller
    }

    func updateUIViewController(_ controller: UIActivityViewController, context: Context) {}
}
