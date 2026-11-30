import Shared
import SwiftUI

struct CustomsGuideView: View {
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let guide = CustomsGuide.shared
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Text("Guia Alfandegário")
                    .font(NightSky.heading(32, relativeTo: .title))
                    .accessibilityAddTraits(.isHeader)
                Text("Fontes revisadas em \(guide.reviewedOn)")
                ForEach(guide.sections, id: \.title) { section in
                    VStack(alignment: .leading, spacing: 6) {
                        Text(section.title)
                            .font(NightSky.heading(22, relativeTo: .headline))
                            .accessibilityAddTraits(.isHeader)
                        Text(section.body)
                        if let url = URL(string: section.sourceUrl) {
                            Link(section.sourceTitle, destination: url)
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .font(NightSky.text())
            .padding(24)
        }
        .background(NightSky(scheme).background.ignoresSafeArea())
        .toolbarVisibility(.visible, for: .navigationBar)
        .navigationBarTitleDisplayMode(.inline)
    }
}
