import Foundation

/// A calendar month, e.g. December 2026.
struct MonthKey: Codable, Hashable, Comparable, Identifiable {
    var year: Int
    var month: Int // 1...12

    var id: Int { year * 100 + month }

    static func < (lhs: MonthKey, rhs: MonthKey) -> Bool { lhs.id < rhs.id }

    static var current: MonthKey {
        let parts = Calendar.current.dateComponents([.year, .month], from: Date())
        return MonthKey(year: parts.year ?? 2026, month: parts.month ?? 1)
    }

    func adding(_ months: Int) -> MonthKey {
        let total = year * 12 + (month - 1) + months
        return MonthKey(year: total / 12, month: total % 12 + 1)
    }

    var date: Date {
        Calendar.current.date(from: DateComponents(year: year, month: month, day: 1)) ?? Date()
    }

    /// "December 2026"
    var title: String { date.formatted(.dateTime.month(.wide).year()) }

    /// "December"
    var monthName: String { date.formatted(.dateTime.month(.wide)) }

    var daysInMonth: Int {
        Calendar.current.range(of: .day, in: .month, for: date)?.count ?? 28
    }

    /// The given day in this month. Days past the end (e.g. 31st in February) become the last day.
    func dateOn(day: Int) -> Date {
        let safeDay = min(max(day, 1), daysInMonth)
        return Calendar.current.date(from: DateComponents(year: year, month: month, day: safeDay)) ?? date
    }

    var lastDate: Date { dateOn(day: daysInMonth) }
}

enum PayCategory: String, Codable, CaseIterable, Identifiable {
    case bills, food, personal, other

    var id: String { rawValue }

    var name: String {
        switch self {
        case .bills: return "Bills"
        case .food: return "Food"
        case .personal: return "Personal"
        case .other: return "Other"
        }
    }

    var icon: String {
        switch self {
        case .bills: return "house"
        case .food: return "fork.knife"
        case .personal: return "person"
        case .other: return "ellipsis"
        }
    }
}

/// An outgoing payment. Either repeats every month from `startMonth`
/// (until `endMonth`, if set) or happens once in `startMonth`.
struct Payment: Codable, Identifiable, Hashable {
    var id: UUID
    var name: String
    var amount: Double
    var category: PayCategory
    var repeatsMonthly: Bool
    var startMonth: MonthKey
    var endMonth: MonthKey?
    /// Day of the month it comes out (1–31).
    var dayOfMonth: Int
    /// When it was added to the app.
    var addedOn: Date

    enum CodingKeys: String, CodingKey {
        case id, name, amount, category, repeatsMonthly, startMonth, endMonth, dayOfMonth, addedOn
    }

    init(
        id: UUID = UUID(),
        name: String,
        amount: Double,
        category: PayCategory,
        repeatsMonthly: Bool,
        startMonth: MonthKey,
        endMonth: MonthKey? = nil,
        dayOfMonth: Int = 1,
        addedOn: Date = Date()
    ) {
        self.id = id
        self.name = name
        self.amount = amount
        self.category = category
        self.repeatsMonthly = repeatsMonthly
        self.startMonth = startMonth
        self.endMonth = endMonth
        self.dayOfMonth = dayOfMonth
        self.addedOn = addedOn
    }

    // Reads payments saved by older versions that had no dates.
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(UUID.self, forKey: .id)
        name = try c.decode(String.self, forKey: .name)
        amount = try c.decode(Double.self, forKey: .amount)
        category = try c.decode(PayCategory.self, forKey: .category)
        repeatsMonthly = try c.decode(Bool.self, forKey: .repeatsMonthly)
        startMonth = try c.decode(MonthKey.self, forKey: .startMonth)
        endMonth = try c.decodeIfPresent(MonthKey.self, forKey: .endMonth)
        dayOfMonth = try c.decodeIfPresent(Int.self, forKey: .dayOfMonth) ?? 1
        addedOn = try c.decodeIfPresent(Date.self, forKey: .addedOn) ?? Date()
    }

    func applies(to month: MonthKey) -> Bool {
        if repeatsMonthly {
            if month < startMonth { return false }
            if let end = endMonth, end < month { return false }
            return true
        }
        return month == startMonth
    }
}

/// Take-home salary. Either applies from `month` onwards, or to `month` only.
struct SalaryEntry: Codable, Identifiable, Hashable {
    var id = UUID()
    var month: MonthKey
    var amount: Double
    var everyMonthFromHere: Bool
}
