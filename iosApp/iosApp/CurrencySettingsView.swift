import Shared
import SwiftUI

struct CurrencySettingsView: View {
    let onClose: () -> Void

    @Environment(\.colorScheme) private var scheme
    @StateObject private var scope = SettingsScope()
    @State private var state: CurrencySettingsState?
    @State private var pickingDate = false
    private var theme: NightSky { NightSky(scheme) }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Moeda e PTAX")
                    .font(NightSky.heading(32, relativeTo: .title))
                    .accessibilityAddTraits(.isHeader)

                if let state, !state.isLoading {
                    if let message = state.loadError {
                        NightSkyNotice(message: message, isError: true)
                        Button("Tentar novamente") { send(CurrencySettingsEventRetry.shared) }
                    } else {
                        exchangeFields(state).disabled(state.isSaving)
                    }
                } else {
                    ProgressView().frame(maxWidth: .infinity)
                }

                Button("Cancelar", action: onClose)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
                    .disabled(state?.isSaving == true)
            }
            .font(NightSky.text())
            .padding(24)
        }
        .background(theme.background.ignoresSafeArea())
        .tint(theme.accent)
        .interactiveDismissDisabled(state?.isSaving == true)
        .task {
            for await value in scope.currencyModel.state {
                state = value
            }
        }
        .task {
            for await effect in scope.currencyModel.effects {
                switch onEnum(of: effect) {
                case .saved: onClose()
                }
            }
        }
        .sheet(isPresented: $pickingDate) {
            TripDatePicker(
                title: "Data de referência",
                initialDate: state?.referenceEpochDay.map { TripDates.date($0.int64Value) } ?? TripDates.today(),
                onCancel: { pickingDate = false }
            ) { day in
                send(CurrencySettingsEventDateChanged(epochDay: day))
                pickingDate = false
            }
        }
    }

    private func exchangeFields(_ state: CurrencySettingsState) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("Moeda de exibição")
            Picker("Moeda de exibição", selection: Binding(
                get: { self.state?.currency ?? .brl },
                set: { send(CurrencySettingsEventCurrencyChanged(value: $0)) }
            )) {
                ForEach(DisplayCurrency.allCases, id: \.code) { currency in
                    Text(currency.code).tag(currency)
                }
            }
            .pickerStyle(.segmented)

            Text("Cotação manual · reais por US$ 1")
            TextField("Cotação (R$)", text: Binding(
                get: { self.state?.rateInput ?? "" },
                set: { send(CurrencySettingsEventRateChanged(value: $0)) }
            ), prompt: Text("Exemplo: 5,65").foregroundStyle(theme.fieldPrompt))
            .textFieldStyle(.roundedBorder)
            .keyboardType(.decimalPad)

            Button(state.referenceEpochDay.map { TripDates.label($0.int64Value) } ?? "Selecionar data de referência") {
                pickingDate = true
            }
            .buttonStyle(.bordered)
            if !state.rateInput.isEmpty || state.referenceEpochDay != nil {
                Button("Remover cotação") { send(CurrencySettingsEventClearQuote.shared) }
            }

            Text("Taxa manual · euros por US$ 1")
            TextField("Taxa em EUR (opcional)", text: Binding(
                get: { self.state?.eurRateInput ?? "" },
                set: { send(CurrencySettingsEventEurRateChanged(value: $0)) }
            ))
            .textFieldStyle(.roundedBorder)
            .keyboardType(.decimalPad)

            if let message = state.error {
                NightSkyNotice(message: message, isError: true)
            }
            Button(state.isSaving ? "Salvando…" : "Salvar ajustes") {
                send(CurrencySettingsEventSave(todayEpochDay: TripDates.epochDay(TripDates.today())))
            }
            .buttonStyle(NightSkyButtonStyle(theme: theme))
        }
    }

    private func send(_ event: any CurrencySettingsEvent) {
        scope.currencyModel.onEvent(event: event)
        state = scope.currencyModel.state.value
    }
}
