import Foundation

enum Prayer: Int, CaseIterable, Identifiable {
    case fajr, sunrise, dhuhr, asr, maghrib, isha

    var id: Int { rawValue }
    var name: String { ["الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"][rawValue] }
    /// الشروق بس للعرض، ما بيه أذان.
    var hasAdhan: Bool { self != .sunrise }
}

struct Day: Equatable {
    let year: Int, month: Int, day: Int
}

/// نفس حساب تطبيق الأندرويد (PrayerTimes.java). أي تعديل هناك لازم ينعاد هنا، والاختبار يقارن الاثنين.
enum PrayerTimes {
    static let latitude = 36.34
    static let longitude = 43.13
    static let elevation = 223.0
    static let timezoneHours = 3.0          // العراق UTC+3 بدون توقيت صيفي
    static let fajrAngle = 18.0
    static let ishaAngle = 17.0
    static let asrShadow = 1.0              // 1 = شافعي، 2 = حنفي
    /// دقائق صفحة "مواقيت الصلاة لمدينة الموصل": الفجر، الشروق، الظهر، العصر، المغرب، العشاء.
    static let pageOffsets = [0, 0, 5, 3, 2, 0]

    static let calendar: Calendar = {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = TimeZone(secondsFromGMT: Int(timezoneHours * 3600))!
        return c
    }()

    static func day(for date: Date, adding days: Int = 0) -> Day {
        let shifted = calendar.date(byAdding: .day, value: days, to: date)!
        let c = calendar.dateComponents([.year, .month, .day], from: shifted)
        return Day(year: c.year!, month: c.month!, day: c.day!)
    }

    static func date(_ day: Day, minutes: Int) -> Date {
        let midnight = calendar.date(from: DateComponents(year: day.year, month: day.month, day: day.day))!
        return midnight.addingTimeInterval(Double(minutes) * 60)
    }

    /// الأوقات الستة بالدقائق من منتصف الليل بتوقيت العراق.
    static func minutes(on day: Day) -> [Int] {
        let jd = julianDate(day) - longitude / (15 * 24)
        let horizon = 0.833 + 0.0347 * elevation.squareRoot()
        var t = [5.0, 6, 12, 13, 18, 18]
        for _ in 0..<3 {
            t = [
                sunAngleTime(jd, fajrAngle, t[0], beforeNoon: true),
                sunAngleTime(jd, horizon, t[1], beforeNoon: true),
                midDay(jd, t[2]),
                asrTime(jd, t[3]),
                sunAngleTime(jd, horizon, t[4], beforeNoon: false),
                sunAngleTime(jd, ishaAngle, t[5], beforeNoon: false),
            ]
        }
        return zip(t, pageOffsets).map { hours, offset in
            Int(((hours + timezoneHours - longitude / 15) * 60 + 0.5).rounded(.down)) + offset
        }
    }

    // MARK: - الفلك

    private static func julianDate(_ d: Day) -> Double {
        var y = Double(d.year), m = Double(d.month)
        if m <= 2 { y -= 1; m += 12 }
        let a = (y / 100).rounded(.down)
        let b = 2 - a + (a / 4).rounded(.down)
        return (365.25 * (y + 4716)).rounded(.down) + (30.6001 * (m + 1)).rounded(.down) + Double(d.day) + b - 1524.5
    }

    private static func sun(_ jd: Double) -> (declination: Double, equation: Double) {
        let d = jd - 2451545
        let g = wrap(357.529 + 0.98560028 * d, 360)
        let q = wrap(280.459 + 0.98564736 * d, 360)
        let l = wrap(q + 1.915 * sind(g) + 0.020 * sind(2 * g), 360)
        let e = 23.439 - 0.00000036 * d
        let ra = wrap(deg(atan2(cosd(e) * sind(l), cosd(l))) / 15, 24)
        var eq = q / 15 - ra
        eq -= 24 * ((eq + 12) / 24).rounded(.down)
        return (deg(asin(sind(e) * sind(l))), eq)
    }

    private static func midDay(_ jd: Double, _ t: Double) -> Double {
        wrap(12 - sun(jd + t / 24).equation, 24)
    }

    private static func sunAngleTime(_ jd: Double, _ angle: Double, _ t: Double, beforeNoon: Bool) -> Double {
        let decl = sun(jd + t / 24).declination
        let c = (-sind(angle) - sind(decl) * sind(latitude)) / (cosd(decl) * cosd(latitude))
        let v = deg(acos(max(-1, min(1, c)))) / 15
        return midDay(jd, t) + (beforeNoon ? -v : v)
    }

    private static func asrTime(_ jd: Double, _ t: Double) -> Double {
        let decl = sun(jd + t / 24).declination
        let angle = -deg(atan(1 / (asrShadow + tan(rad(abs(latitude - decl))))))
        return sunAngleTime(jd, angle, t, beforeNoon: false)
    }

    private static func rad(_ d: Double) -> Double { d * .pi / 180 }
    private static func deg(_ r: Double) -> Double { r * 180 / .pi }
    private static func sind(_ d: Double) -> Double { sin(rad(d)) }
    private static func cosd(_ d: Double) -> Double { cos(rad(d)) }
    private static func wrap(_ a: Double, _ n: Double) -> Double { a - n * (a / n).rounded(.down) }
}
