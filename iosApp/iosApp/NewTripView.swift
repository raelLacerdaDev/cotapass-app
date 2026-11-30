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
    @Environment(\.dynamicTypeSize) private var typeSize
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
        ScrollViewReader { scroll in
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    if let state {
                        fields(state)
                    } else {
                        ProgressView().frame(maxWidth: .infinity)
                    }
                }
                .nightSkyContent()
                .padding(.vertical, 12)
            }
            .onChange(of: state?.error) { _, message in
                if message != nil { scroll.scrollTo("trip-validation", anchor: .center) }
            }
        }
        .background(theme.background.ignoresSafeArea())
        .sheetHeader("Nova viagem", closeLabel: "Cancelar", busy: state?.isSaving == true, onClose: onCancel)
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
            Text("Título").font(.subheadline.weight(.semibold))
            TextField("Título", text: Binding(
                get: { self.state?.title ?? "" },
                set: { send(NewTripEventTitleChanged(value: $0)) }
            ), prompt: Text("Ex.: Férias em família").foregroundStyle(theme.fieldPrompt))
            .textFieldStyle(.roundedBorder)
            .accessibilityIdentifier("trip-title")

            Text("Destino").font(.subheadline.weight(.semibold))
            TextField("Destino", text: Binding(
                get: { self.state?.destination ?? "" },
                set: { send(NewTripEventDestinationChanged(value: $0)) }
            ), prompt: Text("Ex.: Miami, EUA").foregroundStyle(theme.fieldPrompt))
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
            .modifier(NightSkyChoiceStyle(expandedType: typeSize.isAccessibilitySize))

            Text("Moeda da viagem")
            Picker("Moeda da viagem", selection: Binding(
                get: { self.state?.currency ?? .usd },
                set: { send(NewTripEventCurrencyChanged(value: $0)) }
            )) {
                ForEach(TripCurrency.allCases, id: \.code) { currency in
                    Text(currency.code).tag(currency)
                }
            }
            .modifier(NightSkyChoiceStyle(expandedType: typeSize.isAccessibilitySize))

            dateButton(.start, day: state.startsOnEpochDay)
            dateButton(.end, day: state.endsOnEpochDay)
            if state.endsOnEpochDay != nil {
                Button("Remover data final") { send(NewTripEventEndDateChanged(epochDay: nil)) }
            }

            if let message = state.error {
                NightSkyNotice(message: message, isError: true).id("trip-validation")
            }

            Button(state.isSaving ? "Salvando…" : "Salvar viagem") { send(NewTripEventSave.shared) }
                .buttonStyle(NightSkyButtonStyle(theme: theme))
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
