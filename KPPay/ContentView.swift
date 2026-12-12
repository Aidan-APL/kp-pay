import SwiftUI

struct ContentView: View {
    @EnvironmentObject var store: BudgetStore
    @Environment(\.scenePhase) private var scenePhase
    @State private var tab = 0
    @State private var period = MonthKey.current

    var body: some View {
        TabView(selection: $tab) {
            MonthView(month: $period)
                .tabItem { Label("Pay period", systemImage: "calendar") }
                .tag(0)

            MonthsListView { picked in
                period = picked
                tab = 0
            }
            .tabItem { Label("All periods", systemImage: "chart.bar") }
            .tag(1)
        }
        .tint(Theme.accent)
        .preferredColorScheme(.dark)
        .onAppear { period = store.currentPeriod }
        .onChange(of: scenePhase) {
            if scenePhase == .active {
                store.appBecameActive()
            }
        }
        .onChange(of: store.payday) { period = store.currentPeriod }
    }
}
