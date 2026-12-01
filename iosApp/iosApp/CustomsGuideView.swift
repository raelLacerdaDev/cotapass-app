import Shared
import SwiftUI

struct CustomsGuideView: View {
    let onClose: () -> Void
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let guide = CustomsGuide.shared
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                Text("Fontes revisadas em \(guide.reviewedOn)")
                    .font(NightSky.text(12, relativeTo: .caption)).foregroundStyle(NightSky(scheme).secondaryInk)
                ForEach(guide.sections, id: \.title) { section in
                    VStack(alignment: .leading, spacing: 6) {
                        Text(section.title).font(NightSky.heading(20, relativeTo: .headline)).accessibilityAddTraits(.isHeader)
                        Text(section.body).font(NightSky.text(14))
                        if let url = URL(string: section.sourceUrl) {
                            Link(section.sourceTitle, destination: url)
                                .frame(minHeight: 44, alignment: .leading)
                                .tint(NightSky(scheme).accent)
                        }
                    }
                    .padding(14).frame(maxWidth: .infinity, alignment: .leading)
                    .background(NightSky(scheme).field, in: RoundedRectangle(cornerRadius: 16))
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .font(NightSky.text())
            .padding(.horizontal, 20)
            .padding(.vertical, 12)
        }
        .background(NightSky(scheme).background.ignoresSafeArea())
        .sheetHeader("Guia Alfandegário", closeLabel: "Fechar", onClose: onClose)
    }
}
