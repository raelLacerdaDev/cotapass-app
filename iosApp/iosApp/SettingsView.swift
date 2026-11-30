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
                Text("Ajustes")
                    .font(NightSky.heading(36, relativeTo: .largeTitle))
                    .accessibilityAddTraits(.isHeader)

                Button("Guia Alfandegário", action: onGuide).buttonStyle(.bordered)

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
            .padding(24)
        }
        .background(NightSky(scheme).background.ignoresSafeArea())
        .toolbarVisibility(.visible, for: .navigationBar)
        .navigationBarTitleDisplayMode(.inline)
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

    private func controls(_ state: SettingsState) -> some View {
        let preferences = state.preferences
        return VStack(alignment: .leading, spacing: 14) {
            Text("Tema")
            Picker("Tema", selection: Binding(
                get: { preferences.theme },
                set: { model.setTheme(theme: $0) }
            )) {
                ForEach(AppTheme.allCases, id: \.name) { theme in
                    Text(theme.label).tag(theme)
                }
            }
            .pickerStyle(.segmented)

            Text("Modalidade padrão de Nova Viagem")
            Picker("Modalidade padrão de Nova Viagem", selection: Binding(
                get: { preferences.defaultEntryMode },
                set: { model.setDefaultEntryMode(mode: $0) }
            )) {
                ForEach(DefaultEntryMode.allCases, id: \.name) { mode in
                    Text(mode.label).tag(mode)
                }
            }
            .pickerStyle(.segmented)

            Toggle("Alerta aos 80% da cota", isOn: Binding(
                get: { preferences.quotaAlertEnabled },
                set: { model.setQuotaAlertEnabled(enabled: $0) }
            ))

            Button("Moeda e PTAX", action: onExchange)
                .buttonStyle(.bordered)
            Text("Moeda de exibição · \(preferences.displayCurrency.code)")
            officialPtax(state)
            if let quote = preferences.manualPtax {
                Text("US$ 1 = R$ \(quote.rateText) · Manual · \(TripDates.label(quote.referenceEpochDay))")
            } else {
                Text("Cotação manual ainda não cadastrada.")
            }
        }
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
