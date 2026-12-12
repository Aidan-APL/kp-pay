import Foundation

enum BackupError: LocalizedError {
    case noFolder
    case unreadable

    var errorDescription: String? {
        switch self {
        case .noFolder: return "Choose a backup folder first."
        case .unreadable: return "That file couldn't be read."
        }
    }
}

/// Backups are JSON files saved in a folder the user picks once
/// (for example iCloud Drive › KP Pay). The app keeps access to that
/// folder with a bookmark, so later backups need no picking.
extension BudgetStore {
    static let backupPrefix = "KPPay-backup-"
    static let backupsToKeep = 4

    func setBackupFolder(_ url: URL) throws {
        let access = url.startAccessingSecurityScopedResource()
        defer { if access { url.stopAccessingSecurityScopedResource() } }
        let bookmark = try url.bookmarkData(options: [], includingResourceValuesForKeys: nil, relativeTo: nil)
        var updated = settings
        updated.backupFolderBookmark = bookmark
        updated.backupFolderName = url.lastPathComponent
        settings = updated
    }

    /// The data that goes into a backup file. Device-specific settings are left out.
    func backupData() throws -> Data {
        var cleanSettings = settings
        cleanSettings.backupFolderBookmark = nil
        cleanSettings.backupFolderName = nil
        cleanSettings.lastBackup = nil
        let contents = KPPayData(payments: payments, salaries: salaries, payday: payday, settings: cleanSettings)
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        return try encoder.encode(contents)
    }

    func backUpNow() throws {
        guard let bookmark = settings.backupFolderBookmark else { throw BackupError.noFolder }
        var isStale = false
        let folder = try URL(resolvingBookmarkData: bookmark, options: [], relativeTo: nil, bookmarkDataIsStale: &isStale)
        let access = folder.startAccessingSecurityScopedResource()
        defer { if access { folder.stopAccessingSecurityScopedResource() } }

        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd-HHmm"
        let fileURL = folder.appendingPathComponent("\(Self.backupPrefix)\(formatter.string(from: Date())).json")
        let data = try backupData()

        var coordinatorError: NSError?
        var writeError: Error?
        NSFileCoordinator().coordinate(writingItemAt: fileURL, options: .forReplacing, error: &coordinatorError) { url in
            do { try data.write(to: url) } catch { writeError = error }
        }
        if let coordinatorError { throw coordinatorError }
        if let writeError { throw writeError }

        removeOldBackups(in: folder)

        var updated = settings
        updated.lastBackup = Date()
        if isStale, let fresh = try? folder.bookmarkData(options: [], includingResourceValuesForKeys: nil, relativeTo: nil) {
            updated.backupFolderBookmark = fresh
        }
        settings = updated
    }

    private func removeOldBackups(in folder: URL) {
        guard let files = try? FileManager.default.contentsOfDirectory(at: folder, includingPropertiesForKeys: nil) else { return }
        let backups = files
            .filter { $0.lastPathComponent.hasPrefix(Self.backupPrefix) && $0.pathExtension == "json" }
            .sorted { $0.lastPathComponent > $1.lastPathComponent } // newest first
        for old in backups.dropFirst(Self.backupsToKeep) {
            try? FileManager.default.removeItem(at: old)
        }
    }

    /// Weekly automatic backup, run when the app is opened.
    func backUpIfDue() {
        guard settings.weeklyBackup, settings.backupFolderBookmark != nil else { return }
        if let last = settings.lastBackup, Date().timeIntervalSince(last) < 7 * 24 * 60 * 60 { return }
        try? backUpNow()
    }

    func readBackup(_ url: URL) throws -> KPPayData {
        let access = url.startAccessingSecurityScopedResource()
        defer { if access { url.stopAccessingSecurityScopedResource() } }
        var coordinatorError: NSError?
        var contents: Data?
        NSFileCoordinator().coordinate(readingItemAt: url, options: [], error: &coordinatorError) { readURL in
            contents = try? Data(contentsOf: readURL)
        }
        guard let data = contents else { throw coordinatorError ?? BackupError.unreadable }
        return try JSONDecoder().decode(KPPayData.self, from: data)
    }

    /// Replaces payments, salary and payday with a backup's. Settings on this phone stay as they are.
    func restore(_ backup: KPPayData) {
        isLoading = true
        payments = backup.payments
        salaries = backup.salaries
        payday = backup.payday ?? payday
        isLoading = false
        save()
    }
}
