import SwiftUI

struct PaymentEditView: View {
    @EnvironmentObject var store: BudgetStore
    @Environment(\.dismiss) private var dismiss

    let month: MonthKey
    let existing: Payment?

    @State private var name = ""
    @State private var amountText = ""
    @State private var category: PayCategory = .bills
    @State private var repeats = true
    @State private var date = Date()
    @State private var confirmDelete = false

    private var day: Int { Calendar.current.component(.day, from: date) }

    private var trimmedName: String { name.trimmingCharacters(in: .whitespaces) }
    private var amount: Double? { parseAmount(amountText) }
    private var canSave: Bool { !trimmedName.isEmpty && (amount ?? 0) > 0 }
    private var editingRepeating: Bool { existing?.repeatsMonthly == true }

    var body: some View {
        NavigationStack {
            ZStack {
                Theme.background.ignoresSafeArea()

                ScrollView {
                    VStack(alignment: .leading, spacing: 22) {
                        VStack(alignment: .leading, spacing: 10) {
                            SectionLabel(text: "Type")
                            LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                                ForEach(PayCategory.allCases) { item in
                                    categoryButton(item)
                                }
                            }
                        }

                        VStack(spacing: 0) {
                            VStack(alignment: .leading, spacing: 4) {
                                Text("Name").font(.footnote.weight(.medium)).foregroundStyle(Theme.secondary)
                                TextField("e.g. Rent, Groceries, Gym", text: $name)
                                    .foregroundStyle(Theme.text)
                                    .textInputAutocapitalization(.sentences)
                            }
                            .padding(.horizontal, 16)
                            .padding(.vertical, 12)

                            Divider().overlay(Theme.divider)

                            VStack(alignment: .leading, spacing: 4) {
                                Text(repeats ? "Amount each month" : "Amount").font(.footnote.weight(.medium)).foregroundStyle(Theme.secondary)
                                HStack(spacing: 2) {
                                    Text("£").foregroundStyle(Theme.secondary)
                                    TextField("0.00", text: $amountText)
                                        .keyboardType(.decimalPad)
                                        .foregroundStyle(Theme.text)
                                        .accessibilityLabel("Amount in pounds")
                                }
                                .font(.body.weight(.bold))
                            }
                            .padding(.horizontal, 16)
                            .padding(.vertical, 12)

                            Divider().overlay(Theme.divider)

                            DatePicker(
                                "Comes out on",
                                selection: $date,
                                in: store.periodStart(month)...store.periodEnd(month),
                                displayedComponents: .date
                            )
                            .foregroundStyle(Theme.text)
                            .tint(Theme.accent)
                            .padding(.horizontal, 16)
                            .padding(.vertical, 10)
                        }
                        .card()

                        VStack(alignment: .leading, spacing: 10) {
                            SectionLabel(text: existing == nil ? "How often" : "Change it for")
                            VStack(spacing: 0) {
                                ChoiceRow(
                                    title: editingRepeating ? "Every month from this pay period" : "Every month",
                                    selected: repeats
                                ) { repeats = true }
                                Divider().overlay(Theme.divider)
                                ChoiceRow(title: "Just this pay period", selected: !repeats) { repeats = false }
                            }
                            .card()
                            VStack(alignment: .leading, spacing: 4) {
                                if repeats {
                                    Text("Comes out on the \(ordinal(day)) of every month." + (day > 28 ? " In shorter months it comes out on the last day." : ""))
                                }
                                if editingRepeating {
                                    Text("Earlier pay periods keep the old amount and date.")
                                }
                                if let payment = existing {
                                    Text("Added on \(payment.addedOn.formatted(date: .long, time: .omitted)).")
                                }
                            }
                            .font(.footnote)
                            .foregroundStyle(Theme.secondary)
                            .padding(.leading, 4)
                        }

                        PrimaryButton(title: existing == nil ? "Add payment" : "Save changes", enabled: canSave) {
                            save()
                        }

                        if existing != nil {
                            Button(role: .destructive) { confirmDelete = true } label: {
                                Text("Delete payment")
                                    .font(.headline)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 50)
                            }
                            .tint(Color(hex: 0xFF8A80))
                        }
                    }
                    .padding(20)
                }
            }
            .navigationTitle(existing == nil ? "Add a payment" : "Edit payment")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
            .confirmationDialog("Delete \(existing?.name ?? "payment")?", isPresented: $confirmDelete, titleVisibility: .visible) {
                if let payment = existing {
                    if payment.repeatsMonthly {
                        Button("Skip just this pay period", role: .destructive) {
                            store.skip(payment, in: month)
                            dismiss()
                        }
                        Button("Stop from this pay period onwards", role: .destructive) {
                            store.stop(payment, from: month)
                            dismiss()
                        }
                        Button("Delete from every month", role: .destructive) {
                            store.delete(payment)
                            dismiss()
                        }
                    } else {
                        Button("Delete", role: .destructive) {
                            store.delete(payment)
                            dismiss()
                        }
                    }
                }
                Button("Cancel", role: .cancel) {}
            }
        }
        .onAppear {
            if let payment = existing {
                name = payment.name
                amountText = editText(payment.amount)
                category = payment.category
                repeats = payment.repeatsMonthly
                date = store.date(of: payment, in: month)
            } else {
                date = month == store.currentPeriod ? Calendar.current.startOfDay(for: Date()) : store.periodStart(month)
            }
        }
    }

    private func categoryButton(_ item: PayCategory) -> some View {
        let selected = item == category
        return Button { category = item } label: {
            HStack(spacing: 8) {
                Image(systemName: item.icon)
                Text(item.name)
            }
            .font(.body.weight(selected ? .bold : .semibold))
            .foregroundStyle(selected ? item.color : Theme.text)
            .frame(maxWidth: .infinity)
            .frame(height: 60)
            .background(selected ? item.selectedBackground : Theme.card)
            .overlay(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .stroke(selected ? item.color : Color.clear, lineWidth: 2)
            )
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private func save() {
        guard let amount, canSave else { return }
        if let old = existing {
            var edited = old
            edited.name = trimmedName
            edited.amount = amount
            edited.category = category
            edited.repeatsMonthly = repeats
            edited.dayOfMonth = day
            store.update(old, to: edited, from: month)
        } else {
            store.add(Payment(
                name: trimmedName,
                amount: amount,
                category: category,
                repeatsMonthly: repeats,
                startMonth: month,
                dayOfMonth: day
            ))
        }
        dismiss()
    }
}
