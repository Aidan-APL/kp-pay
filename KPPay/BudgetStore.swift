import Foundation
import SwiftUI

/// Holds the salary and payments and saves them on the phone.
final class BudgetStore: ObservableObject {
    @Published var payments: [Payment] = [] { didSet { save() } }
    @Published var salaries: [SalaryEntry] = [] { didSet { save() } }
    /// Day of the month you get paid. Each pay period runs from this day
    /// up to the day before the next payday.
    @Published var payday: Int = 18 { didSet { save() } }

    @Published var settings = AppSettings() { didSet { save() } }

    private let fileURL: URL = FileManager.default
        .urls(for: .documentDirectory, in: .userDomainMask)[0]
        .appendingPathComponent("kppay.json")

    var isLoading = false

    init() {
        load()
    }

    // MARK: Saving

    private func load() {
        isLoading = true
        defer { isLoading = false }
        guard let data = try? Data(contentsOf: fileURL),
              let decoded = try? JSONDecoder().decode(KPPayData.self, from: data) else { return }
        payments = decoded.payments
        salaries = decoded.salaries
        payday = decoded.payday ?? 18
        settings = decoded.settings ?? AppSettings()
    }

    func save() {
        guard !isLoading else { return }
        let data = KPPayData(payments: payments, salaries: salaries, payday: payday, settings: settings)
        if let encoded = try? JSONEncoder().encode(data) {
            try? encoded.write(to: fileURL, options: .atomic)
        }
        ReminderScheduler.reschedule(self)
    }

    /// Called whenever the app is opened.
    func appBecameActive() {
        ReminderScheduler.reschedule(self)
        backUpIfDue()
    }

    // MARK: Pay periods
    // A pay period is identified by the month it starts in:
    // with payday on the 18th, November 2026 means 18 Nov – 17 Dec.

    func periodStart(_ period: MonthKey) -> Date {
        period.dateOn(day: payday)
    }

    func periodEnd(_ period: MonthKey) -> Date {
        Calendar.current.date(byAdding: .day, value: -1, to: periodStart(period.adding(1))) ?? periodStart(period)
    }

    /// "18 Nov – 17 Dec"
    func periodTitle(_ period: MonthKey) -> String {
        let style = Date.FormatStyle().day().month(.abbreviated)
        return "\(periodStart(period).formatted(style)) – \(periodEnd(period).formatted(style))"
    }

    /// The pay period today is in.
    var currentPeriod: MonthKey {
        let today = Calendar.current.startOfDay(for: Date())
        let thisMonth = MonthKey.current
        return today >= periodStart(thisMonth) ? thisMonth : thisMonth.adding(-1)
    }

    /// Days from today until the payday that ends this period.
    func daysUntilPayday(after period: MonthKey) -> Int {
        let today = Calendar.current.startOfDay(for: Date())
        return Calendar.current.dateComponents([.day], from: today, to: periodStart(period.adding(1))).day ?? 0
    }

    /// The date a payment comes out within a pay period.
    func date(of payment: Payment, in period: MonthKey) -> Date {
        if payment.dayOfMonth >= payday {
            return period.dateOn(day: payment.dayOfMonth)
        }
        return period.adding(1).dateOn(day: payment.dayOfMonth)
    }

    // MARK: Salary

    func salary(for month: MonthKey) -> Double {
        if let oneOff = salaries.last(where: { $0.month == month && !$0.everyMonthFromHere }) {
            return oneOff.amount
        }
        return salaries
            .filter { $0.everyMonthFromHere && $0.month <= month }
            .max(by: { $0.month < $1.month })?
            .amount ?? 0
    }

    func isOneOffSalary(_ month: MonthKey) -> Bool {
        salaries.contains { $0.month == month && !$0.everyMonthFromHere }
    }

    func setSalary(_ amount: Double, for month: MonthKey, everyMonth: Bool) {
        var list = salaries
        list.removeAll { !$0.everyMonthFromHere && $0.month == month }
        if everyMonth {
            list.removeAll { $0.everyMonthFromHere && $0.month >= month }
        }
        list.append(SalaryEntry(month: month, amount: amount, everyMonthFromHere: everyMonth))
        salaries = list
    }

    // MARK: Payments

    func payments(for month: MonthKey) -> [Payment] {
        payments.filter { $0.applies(to: month) }
    }

    func payments(for month: MonthKey, in category: PayCategory) -> [Payment] {
        payments(for: month)
            .filter { $0.category == category }
            .sorted { a, b in
                let dateA = date(of: a, in: month)
                let dateB = date(of: b, in: month)
                return dateA != dateB ? dateA < dateB : a.name < b.name
            }
    }

    /// Payments in this pay period that haven't come out yet.
    func stillToCome(for month: MonthKey) -> Double {
        let today = Calendar.current.startOfDay(for: Date())
        return payments(for: month)
            .filter { date(of: $0, in: month) > today }
            .reduce(0.0) { $0 + $1.amount }
    }

    func total(for month: MonthKey) -> Double {
        payments(for: month).reduce(0.0) { $0 + $1.amount }
    }

    func total(for month: MonthKey, in category: PayCategory) -> Double {
        payments(for: month, in: category).reduce(0.0) { $0 + $1.amount }
    }

    func leftOver(for month: MonthKey) -> Double {
        salary(for: month) - total(for: month)
    }

    func hasData(_ month: MonthKey) -> Bool {
        salary(for: month) > 0 || !payments(for: month).isEmpty
    }

    func add(_ payment: Payment) {
        payments.append(payment)
    }

    /// Saves an edit made while looking at `month`. Changes to a repeating
    /// payment apply from that month on; earlier months keep the old version.
    func update(_ old: Payment, to edited: Payment, from month: MonthKey) {
        guard let index = payments.firstIndex(where: { $0.id == old.id }) else { return }
        var list = payments
        list.remove(at: index)

        if old.repeatsMonthly {
            if month > old.startMonth {
                var before = old
                before.endMonth = month.adding(-1)
                list.append(before)
            }
            if edited.repeatsMonthly {
                var after = edited
                after.id = month > old.startMonth ? UUID() : old.id
                after.startMonth = max(month, old.startMonth)
                after.endMonth = old.endMonth
                list.append(after)
            } else {
                // Changed for this month only: the repeating payment carries on afterwards.
                var once = edited
                once.id = UUID()
                once.startMonth = month
                once.endMonth = nil
                list.append(once)
                let next = month.adding(1)
                if old.endMonth == nil || next <= old.endMonth! {
                    var rest = old
                    rest.id = UUID()
                    rest.startMonth = next
                    list.append(rest)
                }
            }
        } else {
            var single = edited
            single.startMonth = edited.repeatsMonthly ? old.startMonth : month
            single.endMonth = nil
            list.append(single)
        }
        payments = list
    }

    /// Skip a repeating payment for one month only.
    func skip(_ payment: Payment, in month: MonthKey) {
        guard let index = payments.firstIndex(where: { $0.id == payment.id }) else { return }
        var list = payments
        list.remove(at: index)
        if month > payment.startMonth {
            var before = payment
            before.endMonth = month.adding(-1)
            list.append(before)
        }
        let next = month.adding(1)
        if payment.endMonth == nil || next <= payment.endMonth! {
            var after = payment
            after.id = UUID()
            after.startMonth = next
            list.append(after)
        }
        payments = list
    }

    /// Stop a repeating payment from `month` onwards.
    func stop(_ payment: Payment, from month: MonthKey) {
        guard let index = payments.firstIndex(where: { $0.id == payment.id }) else { return }
        if month > payment.startMonth {
            payments[index].endMonth = month.adding(-1)
        } else {
            payments.remove(at: index)
        }
    }

    func delete(_ payment: Payment) {
        payments.removeAll { $0.id == payment.id }
    }
}
