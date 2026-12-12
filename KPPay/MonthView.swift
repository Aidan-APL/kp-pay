import SwiftUI

/// One pay period, e.g. 18 Nov – 17 Dec.
struct MonthView: View {
    @EnvironmentObject var store: BudgetStore
    @Binding var month: MonthKey

    @State private var showSalary = false
    @State private var showNewPayment = false
    @State private var editing: Payment? = nil

    private var isCurrent: Bool { month == store.currentPeriod }

    var body: some View {
        let salary = store.salary(for: month)
        let out = store.total(for: month)
        let left = salary - out

        ZStack(alignment: .bottomTrailing) {
            Theme.background.ignoresSafeArea()

            ScrollView {
                VStack(spacing: 16) {
                    header
                    heroCard(salary: salary, out: out, left: left)

                    if store.payments(for: month).isEmpty {
                        emptyCard
                    }

                    ForEach(PayCategory.allCases) { category in
                        let items = store.payments(for: month, in: category)
                        if !items.isEmpty {
                            section(category, items)
                        }
                    }

                    Spacer(minLength: 90)
                }
                .padding(.horizontal, 20)
                .padding(.top, 8)
            }

            addButton
        }
        .sheet(isPresented: $showSalary) {
            SalaryEditView(month: month)
        }
        .sheet(isPresented: $showNewPayment) {
            PaymentEditView(month: month, existing: nil)
        }
        .sheet(item: $editing) { payment in
            PaymentEditView(month: month, existing: payment)
        }
    }

    // MARK: Pieces

    private var header: some View {
        HStack {
            circleButton("chevron.left", label: "Previous pay period") { month = month.adding(-1) }
            Spacer()
            VStack(spacing: 2) {
                Text("PAY PERIOD")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(Theme.secondary)
                Text(store.periodTitle(month))
                    .font(.title3.weight(.bold))
                    .foregroundStyle(Theme.text)
                if isCurrent {
                    let days = store.daysUntilPayday(after: month)
                    let payday = store.periodStart(month.adding(1))
                    Text("Next payday \(payday.formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated))) · \(days == 1 ? "1 day" : "\(days) days")")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(Theme.accent)
                } else {
                    Button("Back to this pay period") { month = store.currentPeriod }
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(Theme.accent)
                }
            }
            .multilineTextAlignment(.center)
            Spacer()
            circleButton("chevron.right", label: "Next pay period") { month = month.adding(1) }
        }
    }

    private func circleButton(_ icon: String, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon)
                .font(.headline)
                .foregroundStyle(Theme.text)
                .frame(width: 44, height: 44)
                .background(Theme.card)
                .clipShape(Circle())
        }
        .accessibilityLabel(label)
    }

    private func heroCard(salary: Double, out: Double, left: Double) -> some View {
        let progress: Double = salary > 0 ? min(max(left / salary, 0), 1) : 0
        let toCome = store.stillToCome(for: month)
        let paidOn = store.periodStart(month)

        return VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(left >= 0 ? (isCurrent ? "Left over until payday" : "Left over this pay period") : "Over budget by")
                    .font(.subheadline.weight(.medium))
                    .opacity(0.9)
                Text(abs(left).money)
                    .font(.system(size: 42, weight: .heavy))
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
            }

            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Capsule().fill(Color.white.opacity(0.25))
                    Capsule().fill(Theme.text).frame(width: geo.size.width * progress)
                }
            }
            .frame(height: 8)

            if toCome > 0 {
                Text("\(toCome.moneyShort) still to come out before payday")
                    .font(.footnote.weight(.medium))
                    .opacity(0.9)
            }

            HStack(spacing: 10) {
                Button { showSalary = true } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Paid \(paidOn.formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated)))")
                                .font(.caption)
                                .opacity(0.9)
                            Text(salary > 0 ? salary.moneyShort : "Add salary").font(.headline)
                        }
                        Spacer(minLength: 4)
                        Image(systemName: "pencil")
                            .font(.subheadline.weight(.bold))
                            .foregroundStyle(Theme.accent)
                            .frame(width: 36, height: 36)
                            .background(Theme.card)
                            .clipShape(Circle())
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 9)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(Color.white.opacity(0.14))
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                }
                .buttonStyle(.plain)
                .accessibilityHint("Edit salary and payday")

                VStack(alignment: .leading, spacing: 2) {
                    Text("Going out").font(.caption).opacity(0.9)
                    Text(out.moneyShort).font(.headline)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 9)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
                .background(Color.white.opacity(0.14))
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            }
            .fixedSize(horizontal: false, vertical: true)
        }
        .foregroundStyle(.white)
        .padding(.horizontal, 20)
        .padding(.vertical, 18)
        .background(left >= 0 ? Theme.hero : Theme.heroOver)
        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
    }

    private var emptyCard: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("Nothing added for this pay period yet")
                .font(.headline)
                .foregroundStyle(Theme.text)
            Text("Tap + to add your rent, bills, food and personal spending. Payments set to repeat show up in every pay period after.")
                .font(.subheadline)
                .foregroundStyle(Theme.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .card()
    }

    private func section(_ category: PayCategory, _ items: [Payment]) -> some View {
        let today = Date()

        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                Label(category.name.uppercased(), systemImage: category.icon)
                Spacer()
                Text(store.total(for: month, in: category).moneyShort)
            }
            .font(.footnote.weight(.bold))
            .foregroundStyle(category.color)

            ForEach(items) { payment in
                let when = store.date(of: payment, in: month)
                let hasGone = when <= today
                Button { editing = payment } label: {
                    HStack(spacing: 10) {
                        dateTag(when, hasGone: hasGone, category: category)
                            .frame(width: 60, alignment: .leading)
                        Text(payment.name)
                            .foregroundStyle(Theme.text)
                            .lineLimit(1)
                        if payment.repeatsMonthly {
                            Image(systemName: "repeat")
                                .font(.caption2)
                                .foregroundStyle(Theme.secondary)
                                .accessibilityLabel("Repeats monthly")
                        }
                        Spacer()
                        Text(payment.amount.moneyShort)
                            .fontWeight(hasGone ? .semibold : .bold)
                            .foregroundStyle(hasGone ? Theme.secondary : Theme.text)
                    }
                    .frame(minHeight: 36)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityHint(hasGone ? "Already came out" : "Still to come out")
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .card()
    }

    @ViewBuilder
    private func dateTag(_ date: Date, hasGone: Bool, category: PayCategory) -> some View {
        let text = date.formatted(.dateTime.day().month(.abbreviated))
        if hasGone {
            Text(text)
                .font(.caption.weight(.semibold))
                .foregroundStyle(Theme.secondary)
        } else {
            Text(text)
                .font(.caption.weight(.bold))
                .foregroundStyle(category == .bills ? Theme.text : category.color)
                .padding(.horizontal, 6)
                .padding(.vertical, 2)
                .background(category.selectedBackground)
                .clipShape(RoundedRectangle(cornerRadius: 6, style: .continuous))
        }
    }

    private var addButton: some View {
        Button { showNewPayment = true } label: {
            Image(systemName: "plus")
                .font(.title2.weight(.bold))
                .foregroundStyle(Theme.onAccent)
                .frame(width: 60, height: 60)
                .background(Theme.accent)
                .clipShape(Circle())
                .shadow(color: .black.opacity(0.5), radius: 10, y: 6)
        }
        .padding(20)
        .accessibilityLabel("Add a payment")
    }
}
