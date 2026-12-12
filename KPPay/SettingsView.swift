import SwiftUI
import UniformTypeIdentifiers

struct SettingsView: View {
    @EnvironmentObject var store: BudgetStore

    private enum ActivePicker: Identifiable {
        case folder
        case restore
        case export(URL)

        var id: String {
            switch self {
            case .folder: return "folder"
            case .restore: return "restore"
            case .export: return "export"
            }
        }
    }
    @State private var activePicker: ActivePicker? = nil
    @State private var pendingRestore: KPPayData? = nil
    @State private var pendingRestoreName = ""
    @State private var message: String? = nil
    @State private var showNotificationsOff = false

    private let amountOptions: [Double] = [0, 10, 25, 50, 100]

    var body: some View {
        ZStack {
            Theme.background.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    reminders
                    backup
                }
                .padding(20)
            }
        }
        .navigationTitle("Settings")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(item: $activePicker) { picker in
            switch picker {
            case .folder:
                DocumentPicker(kind: .folder, onPick: folderPicked, onDone: { activePicker = nil })
                    .ignoresSafeArea()
            case .restore:
                DocumentPicker(kind: .backupFile, onPick: backupFilePicked, onDone: { activePicker = nil })
                    .ignoresSafeArea()
            case .export(let file):
                DocumentPicker(kind: .export(file), onPick: { _ in exportSaved() }, onDone: { activePicker = nil })
                    .ignoresSafeArea()
            }
        }
        .alert("Restore this backup?", isPresented: Binding(
            get: { pendingRestore != nil },
            set: { if !$0 { pendingRestore = nil } }
        )) {
            Button("Restore", role: .destructive) {
                if let backup = pendingRestore {
                    store.restore(backup)
                    message = "Restored from \(pendingRestoreName)."
                }
                pendingRestore = nil
            }
            Button("Cancel", role: .cancel) { pendingRestore = nil }
        } message: {
            Text("Your payments, salary and payday in KP Pay will be replaced with the ones in \(pendingRestoreName).")
        }
        .alert("Notifications are off", isPresented: $showNotificationsOff) {
            Button("OK", role: .cancel) {}
        } message: {
            Text("To get reminders, allow notifications for KP Pay in the iPhone Settings app.")
        }
    }

    // MARK: Reminders

    private var reminders: some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionLabel(text: "Reminders")
            VStack(spacing: 0) {
                toggleRow("Bill reminders", detail: "Before each payment comes out", isOn: Binding(
                    get: { store.settings.billReminders },
                    set: { turnOn(\.billReminders, $0) }
                ))

                if store.settings.billReminders {
                    divider
                    HStack {
                        Text("Remind me").foregroundStyle(Theme.text)
                        Spacer()
                        Picker("Remind me", selection: $store.settings.remindDayBefore) {
                            Text("Day before").tag(true)
                            Text("Same day").tag(false)
                        }
                        .pickerStyle(.menu)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)

                    divider
                    DatePicker("At", selection: reminderTime, displayedComponents: .hourAndMinute)
                        .foregroundStyle(Theme.text)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 8)

                    divider
                    HStack {
                        Text("Only payments over").foregroundStyle(Theme.text)
                        Spacer()
                        Picker("Only payments over", selection: $store.settings.minReminderAmount) {
                            ForEach(amountOptions, id: \.self) { amount in
                                Text(amount == 0 ? "Any amount" : amount.moneyShort).tag(amount)
                            }
                        }
                        .pickerStyle(.menu)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                }

                divider
                toggleRow("Payday reminder", detail: "Morning of the \(ordinal(store.payday))", isOn: Binding(
                    get: { store.settings.paydayReminder },
                    set: { turnOn(\.paydayReminder, $0) }
                ))
            }
            .tint(Theme.accent)
            .card()
        }
    }

    private var reminderTime: Binding<Date> {
        Binding(
            get: {
                Calendar.current.date(bySettingHour: store.settings.remindHour, minute: store.settings.remindMinute, second: 0, of: Date()) ?? Date()
            },
            set: { newValue in
                let parts = Calendar.current.dateComponents([.hour, .minute], from: newValue)
                var updated = store.settings
                updated.remindHour = parts.hour ?? 8
                updated.remindMinute = parts.minute ?? 0
                store.settings = updated
            }
        )
    }

    /// Turning a reminder on asks for notification permission first.
    private func turnOn(_ setting: WritableKeyPath<AppSettings, Bool>, _ on: Bool) {
        guard on else {
            store.settings[keyPath: setting] = false
            return
        }
        Task {
            let allowed = await ReminderScheduler.requestPermission()
            await MainActor.run {
                if allowed {
                    store.settings[keyPath: setting] = true
                } else {
                    showNotificationsOff = true
                }
            }
        }
    }

    // MARK: Backup

    private var backup: some View {
        let hasBackup = store.settings.lastBackup != nil

        return VStack(alignment: .leading, spacing: 10) {
            SectionLabel(text: "Backup")
            VStack(spacing: 0) {
                HStack(spacing: 12) {
                    Image(systemName: hasBackup ? "checkmark" : "exclamationmark")
                        .font(.subheadline.weight(.bold))
                        .foregroundStyle(hasBackup ? Theme.accent : Color(hex: 0xF0A15E))
                        .frame(width: 36, height: 36)
                        .background(hasBackup ? Theme.softGreen : Color(hex: 0x3A2615))
                        .clipShape(Circle())
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Last backup").foregroundStyle(Theme.text)
                        Text(lastBackupText)
                            .font(.footnote)
                            .foregroundStyle(Theme.secondary)
                    }
                    Spacer(minLength: 8)
                    Button("Back up now") { backUp() }
                        .font(.subheadline.weight(.bold))
                        .foregroundStyle(Theme.onAccent)
                        .padding(.horizontal, 14)
                        .frame(height: 36)
                        .background(Theme.accent)
                        .clipShape(Capsule())
                }
                .padding(16)

                divider
                Button { chooseFolder() } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Backup folder").foregroundStyle(Theme.text)
                            Text(store.settings.backupFolderName ?? "Not chosen yet")
                                .font(.footnote)
                                .foregroundStyle(Theme.secondary)
                        }
                        Spacer()
                        Text(store.settings.backupFolderName == nil ? "Choose" : "Change")
                            .fontWeight(.semibold)
                            .foregroundStyle(Theme.accent)
                    }
                    .padding(16)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)

                divider
                Button { saveCopy() } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Save a backup file").foregroundStyle(Theme.text)
                            Text("Choose where to save one copy")
                                .font(.footnote)
                                .foregroundStyle(Theme.secondary)
                        }
                        Spacer()
                        Image(systemName: "square.and.arrow.down")
                            .foregroundStyle(Theme.accent)
                    }
                    .padding(16)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)

                divider
                toggleRow("Back up every week", detail: "When you open the app. Keeps the last 4.", isOn: $store.settings.weeklyBackup)
                    .tint(Theme.accent)

                divider
                Button {
                    activePicker = .restore
                } label: {
                    HStack {
                        Text("Restore from a backup").foregroundStyle(Theme.text)
                        Spacer()
                        Image(systemName: "chevron.right")
                            .font(.footnote.weight(.bold))
                            .foregroundStyle(Theme.secondary)
                    }
                    .padding(16)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
            .card()

            if let message {
                Text(message)
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(Theme.accent)
                    .padding(.horizontal, 4)
            }

            Text("Pick a folder in iCloud Drive, such as a new “KP Pay” folder, so your payments and salary are safe even if the app is deleted. In the picker, go into the folder and tap Open.")
                .font(.footnote)
                .foregroundStyle(Theme.secondary)
                .padding(.horizontal, 4)
        }
    }

    private func chooseFolder() {
        message = "Go into the folder you want (or make a new one), then tap Open."
        activePicker = .folder
    }

    private func folderPicked(_ url: URL) {
        do {
            try store.setBackupFolder(url)
            try store.backUpNow()
            message = "Backed up to \(url.lastPathComponent)."
        } catch {
            message = "Couldn't back up to that folder. Try another one."
        }
    }

    private func backupFilePicked(_ url: URL) {
        do {
            let backup = try store.readBackup(url)
            let name = url.lastPathComponent
            // Wait for the picker to close before asking to confirm.
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) {
                pendingRestoreName = name
                pendingRestore = backup
            }
        } catch {
            message = "That file isn't a KP Pay backup. Pick a file whose name starts with KPPay-backup."
        }
    }

    /// Saves one backup file wherever you choose. Works without a backup folder.
    private func saveCopy() {
        do {
            let formatter = DateFormatter()
            formatter.locale = Locale(identifier: "en_US_POSIX")
            formatter.dateFormat = "yyyy-MM-dd-HHmm"
            let file = FileManager.default.temporaryDirectory
                .appendingPathComponent("\(BudgetStore.backupPrefix)\(formatter.string(from: Date())).json")
            try store.backupData().write(to: file, options: .atomic)
            message = nil
            activePicker = .export(file)
        } catch {
            message = "Couldn't make the backup file."
        }
    }

    private func exportSaved() {
        var updated = store.settings
        updated.lastBackup = Date()
        store.settings = updated
        message = "Backup file saved."
    }

    private var lastBackupText: String {
        guard let last = store.settings.lastBackup else { return "Never backed up" }
        let when = last.formatted(date: .abbreviated, time: .shortened)
        if let folder = store.settings.backupFolderName {
            return "\(when) · \(folder)"
        }
        return when
    }

    private func backUp() {
        guard store.settings.backupFolderBookmark != nil else {
            chooseFolder()
            return
        }
        do {
            try store.backUpNow()
            message = "Backed up."
        } catch {
            message = "Backup didn't work. Try choosing the folder again."
        }
    }

    // MARK: Helpers

    private var divider: some View {
        Divider().overlay(Theme.divider)
    }

    private func toggleRow(_ title: String, detail: String, isOn: Binding<Bool>) -> some View {
        Toggle(isOn: isOn) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).foregroundStyle(Theme.text)
                Text(detail)
                    .font(.footnote)
                    .foregroundStyle(Theme.secondary)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
    }
}
