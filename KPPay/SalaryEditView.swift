import SwiftUI

struct SalaryEditView: View {
    @EnvironmentObject var store: BudgetStore
    @Environment(\.dismiss) private var dismiss

    /// The pay period being edited.
    let month: MonthKey

    @State private var text = ""
    @State private var everyMonth = true
    @State private var payday = 18
    @FocusState private var focused: Bool

    private var amount: Double? { parseAmount(text) }

    var body: some View {
        NavigationStack {
            ZStack {
                Theme.background.ignoresSafeArea()

                ScrollView {
                    VStack(spacing: 20) {
                        VStack(spacing: 8) {
                            Text("Take-home pay (after tax)")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(Theme.secondary)
                            HStack(alignment: .firstTextBaseline, spacing: 4) {
                                Text("£")
                                    .font(.system(size: 38, weight: .heavy))
                                    .foregroundStyle(Theme.secondary)
                                TextField("0", text: $text)
                                    .keyboardType(.decimalPad)
                                    .focused($focused)
                                    .font(.system(size: 46, weight: .heavy))
                                    .foregroundStyle(Theme.text)
                                    .accessibilityLabel("Take-home pay in pounds")
                            }
                            .padding(.horizontal, 12)
                            Text("The amount that lands in your bank")
                                .font(.footnote)
                                .foregroundStyle(Theme.secondary)
                        }
                        .padding(.vertical, 24)
                        .frame(maxWidth: .infinity)
                        .card(radius: 24)

                        VStack(alignment: .leading, spacing: 10) {
                            SectionLabel(text: "Payday")
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    (Text("Paid on the ") + Text(ordinal(payday)).bold().foregroundStyle(Theme.accent))
                                        .foregroundStyle(Theme.text)
                                    Text(payday == 1 ? "Each period runs 1st to end of month" : "Each period runs \(ordinal(payday)) to \(ordinal(payday - 1))")
                                        .font(.footnote)
                                        .foregroundStyle(Theme.secondary)
                                }
                                Spacer()
                                HStack(spacing: 8) {
                                    roundButton("minus", label: "Earlier payday") { payday = max(1, payday - 1) }
                                        .disabled(payday <= 1)
                                    roundButton("plus", label: "Later payday") { payday = min(31, payday + 1) }
                                        .disabled(payday >= 31)
                                }
                            }
                            .padding(.horizontal, 16)
                            .padding(.vertical, 12)
                            .card()
                        }

                        VStack(alignment: .leading, spacing: 10) {
                            SectionLabel(text: "Use this amount for")
                            VStack(spacing: 0) {
                                ChoiceRow(title: "\(store.periodTitle(month)) only", selected: !everyMonth) { everyMonth = false }
                                Divider().overlay(Theme.divider)
                                ChoiceRow(title: "Every pay period from now", selected: everyMonth) { everyMonth = true }
                            }
                            .card()
                        }

                        preview

                        PrimaryButton(title: "Save", enabled: amount != nil || text.isEmpty) {
                            if store.payday != payday {
                                store.payday = payday
                            }
                            if let amount {
                                store.setSalary(amount, for: month, everyMonth: everyMonth)
                            }
                            dismiss()
                        }
                    }
                    .padding(20)
                }
            }
            .navigationTitle("Salary & payday")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
        }
        .onAppear {
            let current = store.salary(for: month)
            text = current > 0 ? editText(current) : ""
            everyMonth = !store.isOneOffSalary(month)
            payday = store.payday
            focused = current == 0
        }
    }

    private func roundButton(_ icon: String, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon)
                .font(.headline)
                .foregroundStyle(Theme.text)
                .frame(width: 44, height: 44)
                .background(Theme.divider)
                .clipShape(Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }

    private var preview: some View {
        let out = store.total(for: month)
        let left = (amount ?? 0) - out
        return HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(left >= 0 ? "Left over until payday" : "You'll be over by")
                    .font(.footnote.weight(.medium))
                Text(abs(left).money)
                    .font(.title2.weight(.heavy))
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 2) {
                Text("\((amount ?? 0).moneyShort) in")
                Text("\(out.moneyShort) out")
            }
            .font(.footnote)
        }
        .foregroundStyle(Theme.softGreenText)
        .padding(16)
        .background(Theme.softGreen)
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}
