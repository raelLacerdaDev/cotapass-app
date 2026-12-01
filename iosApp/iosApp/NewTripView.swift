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
                .sheetFormBody()
            }
            .onChange(of: state?.error) { _, message in
                if message != nil { scroll.scrollTo("trip-validation", anchor: .center) }
            }
        }
        .background(theme.background.ignoresSafeArea())
        .sheetHeader("Nova viagem", closeLabel: "Cancelar", busy: state?.isSaving == true, onClose: onCancel)
        .tint(theme.accent)
        .fittedFormSheet()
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
            SheetInput(label: "Título", hint: "Ex.: Férias em família", value: Binding(
                get: { self.state?.title ?? "" }, set: { send(NewTripEventTitleChanged(value: $0)) }
            ), identifier: "trip-title")
            SheetInput(label: "Destino", hint: "Ex.: Miami, EUA", value: Binding(
                get: { self.state?.destination ?? "" }, set: { send(NewTripEventDestinationChanged(value: $0)) }
            ), identifier: "trip-destination")
            dateButton(.start, day: state.startsOnEpochDay)
            dateButton(.end, day: state.endsOnEpochDay)
            if state.endsOnEpochDay != nil {
                Button("Remover data final") { send(NewTripEventEndDateChanged(epochDay: nil)) }
            }

            SheetChoices(title: "Via de entrada", items: TripEntryMode.allCases, selection: Binding(
                get: { self.state?.entryMode ?? .air }, set: { send(NewTripEventEntryModeChanged(value: $0)) }
            )) { $0.label }
            SheetChoices(title: "Moeda da viagem", items: TripCurrency.allCases, selection: Binding(
                get: { self.state?.currency ?? .usd }, set: { send(NewTripEventCurrencyChanged(value: $0)) }
            )) { $0.code }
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
        return Button { dateField = field } label: {
            Label(day.map { "\(field.title) · \(TripDates.label($0.int64Value))" } ?? prompt, systemImage: "calendar")
                .font(typeSize.isAccessibilitySize ? .body : NightSky.text(14))
                .fixedSize(horizontal: false, vertical: true)
                .padding(.vertical, typeSize.isAccessibilitySize ? 4 : 0)
                .frame(maxWidth: .infinity, minHeight: 44)
                .background(theme.field, in: RoundedRectangle(cornerRadius: 14))
        }
        .buttonStyle(.plain)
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
    @Environment(\.colorScheme) private var scheme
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
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                DatePicker(title, selection: $date, displayedComponents: .date)
                    .datePickerStyle(.graphical)
                    .labelsHidden()
                    .environment(\.calendar, TripDates.calendar)
                    .environment(\.timeZone, TripDates.utc)
                    .environment(\.locale, Locale(identifier: "pt_BR"))
                Button("Confirmar") { onChoose(TripDates.epochDay(date)) }
                    .buttonStyle(NightSkyButtonStyle(theme: NightSky(scheme)))
            }
            .sheetFormBody()
        }
        .background(NightSky(scheme).background.ignoresSafeArea())
        .sheetHeader(title, closeLabel: "Cancelar", onClose: onCancel)
        .fittedFormSheet()
    }
}
