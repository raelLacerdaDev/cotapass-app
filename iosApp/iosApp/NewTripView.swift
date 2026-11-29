import Shared
import SwiftUI

private enum TripDateField: String, Identifiable {
    case start, end
    var id: String { rawValue }
    var title: String { self == .start ? "Início da viagem" : "Fim da viagem" }
}

struct NewTripView: View {
    let onCancel: () -> Void
    let onSaved: (String) -> Void
    @Environment(\.colorScheme) private var scheme
    @StateObject private var scope: TripsRouteScope
    @State private var state: NewTripState?
    @State private var dateField: TripDateField?
    private var theme: NightSky { NightSky(scheme) }

    init(entryMode: TripEntryMode, onCancel: @escaping () -> Void, onSaved: @escaping (String) -> Void) {
        self.onCancel = onCancel
        self.onSaved = onSaved
        _scope = StateObject(wrappedValue: TripsRouteScope(entryMode: entryMode))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Nova viagem")
                    .font(NightSky.heading(32, relativeTo: .title))
                    .accessibilityAddTraits(.isHeader)
                if let state {
                    fields(state)
                } else {
                    ProgressView().frame(maxWidth: .infinity)
                }
            }
            .padding(24)
        }
        .background(theme.background.ignoresSafeArea())
        .tint(theme.accent)
        .interactiveDismissDisabled(state?.isSaving == true)
        .task {
            for await value in scope.newTripModel.state {
                state = value
            }
        }
        .task {
            for await effect in scope.newTripModel.effects {
                switch onEnum(of: effect) {
                case let .saved(value):
                    onSaved(value.tripId)
                }
            }
        }
        .sheet(item: $dateField) { field in
            TripDatePicker(
                title: field.title,
                initialDate: initialDate(for: field),
                onCancel: { dateField = nil }
            ) { day in
                switch field {
                case .start: send(NewTripEventStartDateChanged(epochDay: day))
                case .end: send(NewTripEventEndDateChanged(epochDay: KotlinLong(value: day)))
                }
                dateField = nil
            }
        }
    }

    private func fields(_ state: NewTripState) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            TextField("Título", text: Binding(
                get: { self.state?.title ?? "" },
                set: { send(NewTripEventTitleChanged(value: $0)) }
            ), prompt: Text("Título").foregroundStyle(theme.fieldPrompt))
            .textFieldStyle(.roundedBorder)
            .accessibilityIdentifier("trip-title")

            TextField("Destino", text: Binding(
                get: { self.state?.destination ?? "" },
                set: { send(NewTripEventDestinationChanged(value: $0)) }
            ), prompt: Text("Destino").foregroundStyle(theme.fieldPrompt))
            .textFieldStyle(.roundedBorder)
            .accessibilityIdentifier("trip-destination")

            Text("Via de entrada")
            Picker("Via de entrada", selection: Binding(
                get: { self.state?.entryMode ?? .air },
                set: { send(NewTripEventEntryModeChanged(value: $0)) }
            )) {
                ForEach(TripEntryMode.allCases, id: \.name) { mode in
                    Text(mode.label).tag(mode)
                }
            }
            .pickerStyle(.segmented)

            Text("Moeda da viagem")
            Picker("Moeda da viagem", selection: Binding(
                get: { self.state?.currency ?? .usd },
                set: { send(NewTripEventCurrencyChanged(value: $0)) }
            )) {
                ForEach(TripCurrency.allCases, id: \.code) { currency in
                    Text(currency.code).tag(currency)
                }
            }
            .pickerStyle(.segmented)

            dateButton(.start, day: state.startsOnEpochDay)
            dateButton(.end, day: state.endsOnEpochDay)
            if state.endsOnEpochDay != nil {
                Button("Remover data final") { send(NewTripEventEndDateChanged(epochDay: nil)) }
            }

            if let message = state.error {
                NightSkyNotice(message: message, isError: true)
            }

            Button(state.isSaving ? "Salvando…" : "Salvar viagem") { send(NewTripEventSave.shared) }
                .buttonStyle(NightSkyButtonStyle(theme: theme))
            Button("Cancelar", action: onCancel)
                .padding(.vertical, 8)
                .frame(maxWidth: .infinity)
        }
        .font(NightSky.text())
        .disabled(state.isSaving)
    }

    private func dateButton(_ field: TripDateField, day: KotlinLong?) -> some View {
        let prompt = field == .start ? "Selecionar início" : "Selecionar fim (opcional)"
        return Button(day.map { "\(field.title) · \(TripDates.label($0.int64Value))" } ?? prompt) {
            dateField = field
        }
        .buttonStyle(.bordered)
        .accessibilityIdentifier(field == .start ? "trip-start-date" : "trip-end-date")
    }

    private func initialDate(for field: TripDateField) -> Date {
        let start = state?.startsOnEpochDay
        let day = field == .start ? start : (state?.endsOnEpochDay ?? start)
        return day.map { TripDates.date($0.int64Value) } ?? TripDates.today()
    }

    private func send(_ event: any NewTripEvent) {
        scope.newTripModel.onEvent(event: event)
        state = scope.newTripModel.state.value
    }
}

struct TripDatePicker: View {
    let title: String
    let onCancel: () -> Void
    let onChoose: (Int64) -> Void
    @State private var date: Date

    init(title: String, initialDate: Date, onCancel: @escaping () -> Void, onChoose: @escaping (Int64) -> Void) {
        self.title = title
        self.onCancel = onCancel
        self.onChoose = onChoose
        _date = State(initialValue: initialDate)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title).font(NightSky.heading(24, relativeTo: .title2))
            DatePicker(title, selection: $date, displayedComponents: .date)
                .datePickerStyle(.graphical)
                .labelsHidden()
                .environment(\.calendar, TripDates.calendar)
                .environment(\.timeZone, TripDates.utc)
                .environment(\.locale, Locale(identifier: "pt_BR"))
            HStack {
                Button("Cancelar", action: onCancel)
                Spacer()
                Button("Confirmar") { onChoose(TripDates.epochDay(date)) }
                    .buttonStyle(.borderedProminent)
            }
        }
        .padding(24)
        .presentationDetents([.large])
    }
}
