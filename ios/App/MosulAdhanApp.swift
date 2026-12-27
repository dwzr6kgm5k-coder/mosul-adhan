import BackgroundTasks
import SwiftUI

@main
struct MosulAdhanApp: App {
    static let refreshTask = "com.mosul.adhan.refresh"
    @Environment(\.scenePhase) private var phase

    var body: some Scene {
        WindowGroup {
            HomeView()
                .environment(\.layoutDirection, .rightToLeft)
                .environment(\.locale, Locale(identifier: "ar_IQ"))
                .preferredColorScheme(.light)
        }
        .onChange(of: phase) { _, new in
            if new == .background { Self.requestBackgroundRefresh() }
        }
        .backgroundTask(.appRefresh(Self.refreshTask)) {
            Self.requestBackgroundRefresh()
            await AdhanScheduler.shared.refresh()
        }
    }

    nonisolated static func requestBackgroundRefresh() {
        let request = BGAppRefreshTaskRequest(identifier: "com.mosul.adhan.refresh")
        request.earliestBeginDate = .now.addingTimeInterval(12 * 3600)
        try? BGTaskScheduler.shared.submit(request)
    }
}
