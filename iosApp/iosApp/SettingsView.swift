import Shared
import SwiftUI

struct SettingsView: View {
    let model: SettingsViewModel
    let onExchange: () -> Void
    let onGuide: () -> Void

    @Environment(\.colorScheme) private var scheme
    @State private var state: SettingsState?
    @State private var requestedDay: Int64?
    @State private var pickingDate = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                VStack(alignment: .leading, spacing: 4) {
                    Text("Ajustes")
                        .font(NightSky.heading(26, relativeTo: .title))
                        .accessibilityAddTraits(.isHeader)
                    Text("Preferências de câmbio, aparência e cotas")
                        .font(NightSky.text(11.5, relativeTo: .caption))
                        .foregroundStyle(theme.secondaryInk)
                }
                NightSkyDivider()
                    .stroke(theme.accent.opacity(0.30), style: StrokeStyle(lineWidth: 1.4, lineCap: .round))
                    .frame(height: 14).padding(.horizontal, 4)
                    .accessibilityHidden(true)

                if let state, !state.isLoading {
                    if let message = state.loadError {
                        NightSkyNotice(message: message, isError: true)
                        Button("Tentar novamente", action: model.retry)
                    } else {
                        if let message = state.writeError {
                            NightSkyNotice(message: message, isError: true)
                        }
                        controls(state)
                            .disabled(state.isUpdating)
                    }
                } else {
                    ProgressView().frame(maxWidth: .infinity)
                }
            }
            .font(NightSky.text())
            .nightSkyContent()
            .padding(.vertical, 12)
        }
        .background(NightSky(scheme).background.ignoresSafeArea())
        .toolbarVisibility(.hidden, for: .navigationBar)
        .sheet(isPresented: $pickingDate) {
            TripDatePicker(
                title: "Data da consulta",
                initialDate: TripDates.date(requestedDay ?? model.ptaxTodayEpochDay()),
                onCancel: { pickingDate = false }
            ) { day in
                requestedDay = day
                pickingDate = false
            }
        }
        .task {
            for await value in model.state {
                state = value
            }
        }
    }

    private var theme: NightSky { NightSky(scheme) }

    private func controls(_ state: SettingsState) -> some View {
        let preferences = state.preferences
        let dark = scheme == .dark
        let quote = preferences.officialPtax?.rateText ?? preferences.manualPtax?.rateText
        return VStack(alignment: .leading, spacing: 16) {
            settingsSection("MOEDA & CÂMBIO") {
                settingsLink("Moeda Padrão & PTAX",
                             detail: preferences.displayCurrency.code + (quote.map { " • PTAX R$ \($0)" } ?? ""),
                             icon: "globe", ink: theme.accent, action: onExchange)
                    .accessibilityLabel("Moeda e PTAX")
            }
            settingsSection("APARÊNCIA") {
                settingsRow("Modo Escuro", detail: dark ? "Tema escuro ativo" : "Tema claro ativo",
                            icon: dark ? "moon" : "sun.max", ink: theme.accent) {
                    Toggle("Modo Escuro", isOn: Binding(
                        get: { dark }, set: { model.setTheme(theme: $0 ? .dark : .light) }
                    ))
                    .toggleStyle(NightSkyToggleStyle(theme: theme))
                }
            }
            settingsSection("PADRÕES DE VIAGEM & ALERTAS") {
                VStack(alignment: .leading, spacing: 8) {
                    Text("Modalidade Padrão (Nova Viagem)")
                        .font(NightSky.text(13).weight(.semibold))
                    Text("Limite pré-selecionado ao criar viagem")
                        .font(NightSky.text(11, relativeTo: .caption))
                        .foregroundStyle(theme.secondaryInk)
                    ViewThatFits(in: .horizontal) {
                        HStack(spacing: 4) { travelModes(preferences) }
                        VStack(spacing: 4) { travelModes(preferences) }
                    }
                    .padding(4)
                    .background(theme.background, in: RoundedRectangle(cornerRadius: 16))
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(14)
                Divider()
                settingsRow("Alertas de Cota (80%)", detail: "Aviso preventivo visível no Resumo",
                            icon: "exclamationmark.triangle", ink: dark ? Color(red: 0.90, green: 0.76, blue: 0.48) : Color(red: 0.54, green: 0.35, blue: 0.07)) {
                    Toggle("Alerta aos 80% da cota", isOn: Binding(
                        get: { preferences.quotaAlertEnabled },
                        set: { model.setQuotaAlertEnabled(enabled: $0) }
                    ))
                    .toggleStyle(NightSkyToggleStyle(theme: theme))
                }
            }
            settingsSection("ALFÂNDEGA & RECEITA FEDERAL") {
                settingsLink("Guia e Regras da Alfândega", detail: "Cotas, itens pessoais, recibos e e-DBV",
                             icon: "book", ink: theme.warningInk, action: onGuide)
                    .accessibilityLabel("Guia Alfandegário")
            }
            DisclosureGroup("Ver PTAX oficial") { officialPtax(state).padding(.vertical, 6) }
                .font(NightSky.text(12))
            if preferences.theme != .system {
                Button("Usar tema do sistema") { model.setTheme(theme: .system) }
                    .buttonStyle(NightSkyTextButtonStyle())
                    .font(NightSky.text(12))
            }
        }
    }

    private func travelModes(_ preferences: AppPreferences) -> some View {
        ForEach(DefaultEntryMode.allCases, id: \.name) { mode in
            let selected = preferences.defaultEntryMode == mode
            Button { model.setDefaultEntryMode(mode: mode) } label: {
                Label(mode == .air ? "Aérea (US$ 1.000)" : "Terrestre (US$ 500)",
                      systemImage: mode == .air ? "airplane" : "truck.box")
                    .font(NightSky.text(10.5, relativeTo: .caption).weight(.semibold))
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity, minHeight: 36)
                    .padding(.horizontal, 3)
                    .foregroundStyle(selected ? theme.accent : theme.secondaryInk)
                    .background(selected ? theme.accent.opacity(0.17) : .clear, in: RoundedRectangle(cornerRadius: 12))
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityAddTraits(selected ? .isSelected : [])
        }
    }

    private func settingsSection<SectionContent: View>(_ title: String, @ViewBuilder content: () -> SectionContent) -> some View {
        VStack(alignment: .leading, spacing: 7) {
            Text(title)
                .font(NightSky.text(10.5, relativeTo: .caption).weight(.semibold))
                .tracking(0.45)
                .foregroundStyle(theme.secondaryInk)
                .padding(.leading, 4)
                .accessibilityAddTraits(.isHeader)
            VStack(spacing: 0, content: content)
                .background(theme.field, in: RoundedRectangle(cornerRadius: 16))
                .overlay { RoundedRectangle(cornerRadius: 16).strokeBorder(theme.border).allowsHitTesting(false) }
        }
    }

    private func settingsLink(_ title: String, detail: String, icon: String, ink: Color, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            settingsRow(title, detail: detail, icon: icon, ink: ink) {
                Image(systemName: "chevron.right").font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(theme.secondaryInk)
                    .accessibilityHidden(true)
            }
        }
        .buttonStyle(.plain)
        .accessibilityValue(detail)
    }

    private func settingsRow<Trailing: View>(_ title: String, detail: String, icon: String, ink: Color,
                                              @ViewBuilder trailing: () -> Trailing) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon)
                .font(.system(size: 16))
                .foregroundStyle(ink)
                .frame(width: 36, height: 36)
                .background(ink.opacity(0.15), in: Circle())
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 4) {
                Text(title).font(NightSky.text(13).weight(.semibold))
                    .foregroundStyle(theme.quotaInk)
                Text(detail).font(NightSky.text(11, relativeTo: .caption))
                    .foregroundStyle(icon == "globe" ? theme.accent : theme.secondaryInk)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            trailing()
        }
        .padding(14)
        .contentShape(Rectangle())
    }

    private func officialPtax(_ state: SettingsState) -> some View {
        let refreshing = state.ptaxStatus == .refreshing
        let day = requestedDay ?? model.ptaxTodayEpochDay()
        return VStack(alignment: .leading, spacing: 8) {
            Text("PTAX oficial USD/BRL")
                .font(NightSky.heading(22, relativeTo: .headline))
                .accessibilityAddTraits(.isHeader)
            if let quote = state.preferences.officialPtax {
                Text("US$ 1 = R$ \(quote.rateText) · Banco Central do Brasil")
                Text("Boletim de fechamento · \(TripDates.label(quote.referenceEpochDay))")
                Text("Última atualização · \(quote.updatedAtText)")
            } else {
                Text("Nenhuma cotação oficial salva.")
            }
            Button("Data da consulta · \(TripDates.label(day))") { pickingDate = true }
                .buttonStyle(.bordered)
                .disabled(refreshing)
            Button(refreshing ? "Consultando PTAX…" : "Atualizar PTAX") {
                model.refreshPtax(requestedEpochDay: day)
            }
            .buttonStyle(NightSkyButtonStyle(theme: NightSky(scheme)))
            .disabled(refreshing)
            if let message = state.ptaxMessage {
                NightSkyNotice(message: message, isError: state.ptaxStatus.isError)
            }
        }
    }
}
