import Shared
import SwiftUI
import UIKit

struct DeclarationView: View {
    let preview: DeclarationPreview?
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dismiss) private var dismiss
    @State private var isWorking = false
    @State private var error: String?
    @State private var shareFile: DeclarationFile?
    private var theme: NightSky { NightSky(scheme) }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Resumo Declaração e-DBV")
                    .font(NightSky.heading(30, relativeTo: .title))
                    .accessibilityAddTraits(.isHeader)
                if let preview {
                    Text(verbatim: preview.text)
                        .textSelection(.enabled)
                } else {
                    NightSkyNotice(message: "Resumo indisponível.")
                }
                if let url = URL(string: CustomsGuide.shared.declarationServiceUrl) {
                    Link("Serviço oficial da Receita Federal", destination: url)
                }
            }
            .font(NightSky.text())
            .padding(24)
        }
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: 10) {
                if isWorking { ProgressView() }
                if let error { NightSkyNotice(message: error, isError: true) }
                Button("Compartilhar .txt", action: share)
                    .buttonStyle(NightSkyButtonStyle(theme: theme))
                    .disabled(preview == nil || isWorking)
                Button("Fechar") { dismiss() }
                    .disabled(isWorking)
            }
            .padding(.horizontal, 24)
            .padding(.vertical, 8)
            .background(theme.background)
        }
        .background(theme.background.ignoresSafeArea())
        .tint(theme.accent)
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
