import Foundation
import UserNotifications

/// Bill and payday reminders. They're local notifications scheduled on the
/// phone, so they work without a server or a paid developer account.
enum ReminderScheduler {
    private static let prefix = "kppay."
    /// iOS only keeps 64 pending notifications per app.
    private static let maxPending = 60

    static func requestPermission() async -> Bool {
        (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge])) ?? false
    }

    /// Rebuilds all KP Pay reminders from the current payments and settings.
    static func reschedule(_ store: BudgetStore) {
        let requests = buildRequests(store)
        let newIDs = Set(requests.map(\.identifier))
        let center = UNUserNotificationCenter.current()

        center.getPendingNotificationRequests { pending in
            let stale = pending
                .map(\.identifier)
                .filter { $0.hasPrefix(prefix) && !newIDs.contains($0) }
            center.removePendingNotificationRequests(withIdentifiers: stale)
            // Adding a request with an existing identifier replaces it.
            for request in requests {
                center.add(request)
            }
        }
    }

    private static func buildRequests(_ store: BudgetStore) -> [UNNotificationRequest] {
        let settings = store.settings
        let calendar = Calendar.current
        let now = Date()
        let first = store.currentPeriod
        let periods = [first, first.adding(1), first.adding(2)]
        var scheduled: [(fire: Date, request: UNNotificationRequest)] = []

        if settings.billReminders {
            // Group payments by the day they come out, so one notification covers a busy day.
            var byDay: [Date: [(payment: Payment, period: MonthKey)]] = [:]
            for period in periods {
                for payment in store.payments(for: period) where payment.amount >= settings.minReminderAmount {
                    let due = calendar.startOfDay(for: store.date(of: payment, in: period))
                    byDay[due, default: []].append((payment, period))
                }
            }

            for (due, items) in byDay {
                let remindDay = settings.remindDayBefore
                    ? (calendar.date(byAdding: .day, value: -1, to: due) ?? due)
                    : due
                guard let fire = calendar.date(bySettingHour: settings.remindHour, minute: settings.remindMinute, second: 0, of: remindDay),
                      fire > now else { continue }

                let sorted = items.sorted { $0.payment.amount > $1.payment.amount }
                let when = settings.remindDayBefore ? "tomorrow" : "today"
                let dayText = due.formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated))

                let title: String
                var body: String
                if sorted.count == 1 {
                    title = "\(sorted[0].payment.name) comes out \(when)"
                    body = "\(sorted[0].payment.amount.moneyShort) on \(dayText)."
                } else {
                    title = "\(sorted.count) payments come out \(when)"
                    let parts = sorted.map { "\($0.payment.name) \($0.payment.amount.moneyShort)" }
                    let list = parts.dropLast().joined(separator: ", ") + " and " + (parts.last ?? "")
                    body = "\(list) on \(dayText)."
                }
                let left = store.leftOver(for: sorted[0].period)
                if left >= 0 {
                    body += " You’ll still have \(left.moneyShort) left until payday."
                }

                scheduled.append((fire, makeRequest(id: "\(prefix)bill.\(key(for: fire))", title: title, body: body, fire: fire)))
            }
        }

        if settings.paydayReminder {
            for period in periods {
                let day = store.periodStart(period)
                guard let fire = calendar.date(bySettingHour: settings.remindHour, minute: settings.remindMinute, second: 0, of: day),
                      fire > now else { continue }
                let salary = store.salary(for: period)
                let money = salary > 0 ? "\(salary.moneyShort) should be in your account. " : ""
                let body = money + "Your new pay period runs \(store.periodTitle(period))."
                scheduled.append((fire, makeRequest(id: "\(prefix)payday.\(key(for: fire))", title: "It’s payday", body: body, fire: fire)))
            }
        }

        return scheduled
            .sorted { $0.fire < $1.fire }
            .prefix(maxPending)
            .map { $0.request }
    }

    private static func makeRequest(id: String, title: String, body: String, fire: Date) -> UNNotificationRequest {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = .default
        let parts = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: fire)
        let trigger = UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)
        return UNNotificationRequest(identifier: id, content: content, trigger: trigger)
    }

    private static func key(for date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyyMMdd-HHmm"
        return formatter.string(from: date)
    }
}
