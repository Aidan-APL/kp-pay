import Foundation

/// Everything KP Pay saves. Also the format of a backup file.
struct KPPayData: Codable {
    var payments: [Payment]
    var salaries: [SalaryEntry]
    var payday: Int?
    var settings: AppSettings?
}

struct AppSettings: Codable, Equatable {
    // Reminders
    var billReminders = false
    var remindDayBefore = true
    var remindHour = 8
    var remindMinute = 0
    var minReminderAmount: Double = 50
    var paydayReminder = false

    // Backup
    var weeklyBackup = false
    var lastBackup: Date? = nil
    var backupFolderBookmark: Data? = nil
    var backupFolderName: String? = nil

    init() {}

    enum CodingKeys: String, CodingKey {
        case billReminders, remindDayBefore, remindHour, remindMinute, minReminderAmount, paydayReminder
        case weeklyBackup, lastBackup, backupFolderBookmark, backupFolderName
    }

    // Missing values fall back to the defaults, so older saves still load.
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        let d = AppSettings()
        billReminders = try c.decodeIfPresent(Bool.self, forKey: .billReminders) ?? d.billReminders
        remindDayBefore = try c.decodeIfPresent(Bool.self, forKey: .remindDayBefore) ?? d.remindDayBefore
        remindHour = try c.decodeIfPresent(Int.self, forKey: .remindHour) ?? d.remindHour
        remindMinute = try c.decodeIfPresent(Int.self, forKey: .remindMinute) ?? d.remindMinute
        minReminderAmount = try c.decodeIfPresent(Double.self, forKey: .minReminderAmount) ?? d.minReminderAmount
        paydayReminder = try c.decodeIfPresent(Bool.self, forKey: .paydayReminder) ?? d.paydayReminder
        weeklyBackup = try c.decodeIfPresent(Bool.self, forKey: .weeklyBackup) ?? d.weeklyBackup
        lastBackup = try c.decodeIfPresent(Date.self, forKey: .lastBackup)
        backupFolderBookmark = try c.decodeIfPresent(Data.self, forKey: .backupFolderBookmark)
        backupFolderName = try c.decodeIfPresent(String.self, forKey: .backupFolderName)
    }
}
