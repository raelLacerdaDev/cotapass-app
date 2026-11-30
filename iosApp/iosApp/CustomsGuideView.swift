import Shared
import SwiftUI

struct CustomsGuideView: View {
    let onClose: () -> Void
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let guide = CustomsGuide.shared
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Text("Fontes revisadas em \(guide.reviewedOn)")
                ForEach(guide.sections, id: \.title) { section in
                    NightSkyPanel(section.title) {
                        Text(section.body)
                        if let url = URL(string: section.sourceUrl) {
                            Link(section.sourceTitle, destination: url)
                                .frame(minHeight: 44, alignment: .leading)
                                .tint(NightSky(scheme).accent)
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .font(NightSky.text())
            .nightSkyContent()
            .padding(.vertical, 12)
        }
        .background(NightSky(scheme).background.ignoresSafeArea())
        .sheetHeader("Guia Alfandegário", closeLabel: "Fechar", onClose: onClose)
    }
}
