import ActivityKit
import AlarmKit
import AppIntents
import SwiftUI

nonisolated struct AdhanMetadata: AlarmMetadata {}

/// من ينضغط "إيقاف" على الأذان، النظام يشغّل هذا بالخلفية فنضيف الأيام الجاية بدون فتح التطبيق.
struct AdhanStoppedIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "إيقاف الأذان"
    static let isDiscoverable = false

    func perform() async throws -> some IntentResult {
        await AdhanScheduler.shared.refresh()
        return .result()
    }
}

struct PlannedAdhan: Equatable {
    let id: UUID
    let prayer: Prayer
    let date: Date
    /// آخر يومين مجدولات: نذكّر المستخدم يفتح التطبيق.
    let isLast: Bool
}

/// يجدول الأذان كمنبهات نظام (AlarmKit)، فترن والجهاز صامت أو مقفول أو على عدم الإزعاج.
actor AdhanScheduler {
    static let shared = AdhanScheduler()
    static let soundFile = "adhan.caf"

    private var running: Task<Int, Never>?

    static func plan(from now: Date, days: Int) -> [PlannedAdhan] {
        (0..<days).flatMap { offset -> [PlannedAdhan] in
            let day = PrayerTimes.day(for: now, adding: offset)
            return Prayer.allCases.filter(Settings.isEnabled).compactMap { prayer in
                let date = Settings.time(prayer, on: day)
                guard date > now else { return nil }
                let isLast = offset >= days - 2
                return PlannedAdhan(id: id(prayer, date, isLast), prayer: prayer, date: date, isLast: isLast)
            }
        }
    }

    /// رقم ثابت لكل أذان، حتى إعادة الجدولة ما تكرره.
    private static func id(_ prayer: Prayer, _ date: Date, _ isLast: Bool) -> UUID {
        let minute = UInt64(date.timeIntervalSince1970 / 60)
        let b = (0..<8).map { UInt8(truncatingIfNeeded: minute >> (UInt64($0) * 8)) }
        return UUID(uuid: (0x41, 0x44, 0x48, 0x4E, 0, 0, UInt8(prayer.rawValue), isLast ? 1 : 0,
                           b[0], b[1], b[2], b[3], b[4], b[5], b[6], b[7]))
    }

    /// يطابق المنبهات المجدولة ويا الخطة، ويرجّع عدد الأذانات المجدولة.
    @discardableResult
    func refresh() async -> Int {
        let previous = running
        let task = Task { () -> Int in
            _ = await previous?.value
            return await self.sync()
        }
        running = task
        return await task.value
    }

    private func sync() async -> Int {
        let manager = AlarmManager.shared
        guard manager.authorizationState == .authorized else { return 0 }
        // النظام يحدد عدد المنبهات حسب الجهاز، فإذا رفض نقلل الأيام.
        for days in [14, 10, 7, 4, 2] {
            let plan = Self.plan(from: .now, days: days)
            let wanted = Set(plan.map(\.id))
            let current = (try? manager.alarms) ?? []
            for alarm in current where alarm.state != .alerting && !wanted.contains(alarm.id) {
                try? manager.cancel(id: alarm.id)
            }
            let existing = Set(current.map(\.id))
            do {
                for adhan in plan where !existing.contains(adhan.id) {
                    let title = "أذان \(adhan.prayer.name)" + (adhan.isLast ? " (افتح التطبيق حتى يستمر الأذان)" : "")
                    try await schedule(id: adhan.id, title: title, at: adhan.date)
                }
                return plan.count
            } catch {
                print("adhan: scheduling \(days) days failed: \(error)")
            }
        }
        return 0
    }

    func scheduleTest(after seconds: TimeInterval) async throws {
        try await schedule(id: UUID(), title: "تجربة الأذان", at: .now.addingTimeInterval(seconds))
    }

    private func schedule(id: UUID, title: String, at date: Date) async throws {
        let alert = AlarmPresentation.Alert(title: LocalizedStringResource(stringLiteral: title))
        let attributes = AlarmAttributes<AdhanMetadata>(
            presentation: AlarmPresentation(alert: alert), tintColor: Theme.green)
        _ = try await AlarmManager.shared.schedule(id: id, configuration: .alarm(
            schedule: .fixed(date),
            attributes: attributes,
            stopIntent: AdhanStoppedIntent(),
            sound: .named(Self.soundFile)))
    }
}
