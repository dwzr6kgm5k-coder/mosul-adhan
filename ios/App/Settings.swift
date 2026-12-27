import Foundation

/// إعدادات المستخدم: تشغيل كل أذان وفرق الدقائق.
enum Settings {
    private static let store = UserDefaults.standard

    static func isEnabled(_ p: Prayer) -> Bool {
        p.hasAdhan && (store.object(forKey: "enabled_\(p.rawValue)") as? Bool ?? true)
    }
    static func setEnabled(_ p: Prayer, _ on: Bool) { store.set(on, forKey: "enabled_\(p.rawValue)") }

    static func offset(_ p: Prayer) -> Int { store.integer(forKey: "offset_\(p.rawValue)") }
    static func setOffset(_ p: Prayer, _ minutes: Int) { store.set(minutes, forKey: "offset_\(p.rawValue)") }

    static func time(_ p: Prayer, on day: Day) -> Date {
        PrayerTimes.date(day, minutes: PrayerTimes.minutes(on: day)[p.rawValue] + offset(p))
    }
}
