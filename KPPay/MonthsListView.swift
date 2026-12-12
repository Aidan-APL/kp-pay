import SwiftUI

struct MonthsListView: View {
    @EnvironmentObject var store: BudgetStore
    let onPick: (MonthKey) -> Void

    @State private var year = MonthKey.current.year
    @State private var didSetYear = false

    private var months: [MonthKey] {
        (1...12).reversed()
            .map { MonthKey(year: year, month: $0) }
            .filter { $0 <= store.currentPeriod || store.hasData($0) }
    }

    private var pastMonthsWithData: [MonthKey] {
        months.filter { $0 <= store.currentPeriod && store.hasData($0) }
    }

    var body: some View {
        NavigationStack {
            ZStack {
                Theme.background.ignoresSafeArea()

                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        yearSwitcher
                        summary
                        if months.isEmpty {
                            Text("No pay periods to show for \(String(year)).")
                                .foregroundStyle(Theme.secondary)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(16)
                                .card()
                        } else {
                            VStack(spacing: 0) {
                                ForEach(Array(months.enumerated()), id: \.element.id) { index, month in
                                    row(month)
                                    if index < months.count - 1 {
                                        Divider().overlay(Theme.divider)
                                    }
                                }
                            }
                            .card(radius: 20)
                        }
                    }
                    .padding(.horizontal, 20)
                    .padding(.bottom, 24)
                }
            }
            .navigationTitle("All pay periods")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    NavigationLink {
                        SettingsView()
                    } label: {
                        Image(systemName: "gearshape")
                            .foregroundStyle(Theme.text)
                    }
                    .accessibilityLabel("Settings")
                }
            }
            .onAppear {
                if !didSetYear {
                    year = store.currentPeriod.year
                    didSetYear = true
                }
            }
        }
    }

    private var yearSwitcher: some View {
        HStack(spacing: 16) {
            Button { year -= 1 } label: {
                Image(systemName: "chevron.left").frame(width: 44, height: 44)
            }
            .accessibilityLabel("Previous year")
            Text(String(year))
                .font(.title3.weight(.bold))
                .foregroundStyle(Theme.text)
            Button { year += 1 } label: {
                Image(systemName: "chevron.right").frame(width: 44, height: 44)
            }
            .accessibilityLabel("Next year")
        }
        .foregroundStyle(Theme.accent)
    }

    private var summary: some View {
        let lefts = pastMonthsWithData.map { store.leftOver(for: $0) }
        let total = lefts.reduce(0.0, +)
        let average = lefts.isEmpty ? 0 : total / Double(lefts.count)

        return HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text("Left over in \(String(year))").font(.footnote.weight(.medium)).foregroundStyle(Theme.secondary)
                Text(total.moneyShort).font(.title2.weight(.heavy)).foregroundStyle(total >= 0 ? Theme.accent : Color(hex: 0xFF8A80))
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 2) {
                Text("Average a period").font(.footnote.weight(.medium)).foregroundStyle(Theme.secondary)
                Text(average.moneyShort).font(.title2.weight(.heavy)).foregroundStyle(Theme.text)
            }
        }
        .padding(16)
        .card(radius: 20)
    }

    private func row(_ month: MonthKey) -> some View {
        let salary = store.salary(for: month)
        let out = store.total(for: month)
        let left = salary - out
        let progress: Double = salary > 0 ? min(max(left / salary, 0), 1) : 0
        let hasData = store.hasData(month)

        return Button { onPick(month) } label: {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 6) {
                    HStack {
                        Text(store.periodTitle(month)).font(.body.weight(.semibold)).foregroundStyle(Theme.text)
                        Spacer()
                        if hasData {
                            Text(left.moneyShort)
                                .font(.body.weight(.heavy))
                                .foregroundStyle(left >= 0 ? Theme.accent : Color(hex: 0xFF8A80))
                        }
                    }
                    if hasData {
                        GeometryReader { geo in
                            ZStack(alignment: .leading) {
                                Capsule().fill(Color(hex: 0x1F3A2F))
                                Capsule().fill(Theme.accent).frame(width: geo.size.width * progress)
                            }
                        }
                        .frame(height: 6)
                        Text("\(salary.moneyShort) in · \(out.moneyShort) out")
                            .font(.caption)
                            .foregroundStyle(Theme.secondary)
                    } else {
                        Text("Nothing added yet")
                            .font(.caption)
                            .foregroundStyle(Theme.secondary)
                    }
                }
                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.bold))
                    .foregroundStyle(Theme.secondary)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}
