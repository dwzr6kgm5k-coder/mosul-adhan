import XCTest
@testable import MosulAdhan

final class PrayerTimesTests: XCTestCase {
    /// 800 يوم محسوبة من كود الأندرويد (PrayerTimes.java).
    func testMatchesAndroid() throws {
        let url = try XCTUnwrap(Bundle(for: Self.self).url(forResource: "android-times", withExtension: "csv"))
        let lines = try String(contentsOf: url, encoding: .utf8).split(separator: "\n")
        XCTAssertEqual(lines.count, 800)
        for line in lines {
            let f = line.split(separator: ",")
            let d = f[0].split(separator: "-").map { Int($0)! }
            XCTAssertEqual(PrayerTimes.minutes(on: Day(year: d[0], month: d[1], day: d[2])),
                           f.dropFirst().map { Int($0)! }, String(f[0]))
        }
    }

    func testPlanIsStableFutureAndUnique() {
        let now = PrayerTimes.date(Day(year: 2026, month: 12, day: 28), minutes: 12 * 60 + 14)
        let plan = AdhanScheduler.plan(from: now, days: 14)
        XCTAssertEqual(plan.count, 14 * 5 - 2)              // فجر وظهر اليوم فاتوا
        XCTAssertEqual(plan.first?.prayer, .asr)
        XCTAssertTrue(plan.allSatisfy { $0.date > now })
        XCTAssertEqual(Set(plan.map(\.id)).count, plan.count)
        XCTAssertEqual(plan, AdhanScheduler.plan(from: now, days: 14))
        XCTAssertEqual(Format.time(plan[0].date), "2:45 م")
    }

    func testAdhanSoundFitsAlarmLimit() throws {
        let url = try XCTUnwrap(Bundle.main.url(forResource: "adhan", withExtension: "caf"))
        XCTAssertGreaterThan(try Data(contentsOf: url).count, 1_000_000)
    }
}
