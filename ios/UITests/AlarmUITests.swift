import XCTest

final class AlarmUITests: XCTestCase {
    private func shot(_ name: String) {
        let a = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        a.name = name
        a.lifetime = .keepAlways
        add(a)
    }

    /// يسمح بالمنبهات، يجدول، ويتأكد إن المنبه يطلع والتطبيق مو مفتوح.
    func testAlarmFiresOutsideApp() {
        let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        let app = XCUIApplication()
        app.launch()
        let alert = springboard.alerts.firstMatch
        if alert.waitForExistence(timeout: 20) {
            shot("1-permission")
            alert.buttons.element(boundBy: alert.buttons.count - 1).tap()
        }
        XCTAssertTrue(app.descendants(matching: .any)["status"].waitForExistence(timeout: 30))
        shot("2-home")
        app.buttons["settings"].tap()
        XCTAssertTrue(app.switches.firstMatch.waitForExistence(timeout: 10))
        shot("3-settings")
        app.navigationBars.buttons.firstMatch.tap()
        XCTAssertTrue(app.buttons["test"].waitForExistence(timeout: 10))
        app.buttons["test"].tap()
        XCUIDevice.shared.press(.home)
        let fired = springboard.descendants(matching: .any)
            .matching(NSPredicate(format: "label CONTAINS %@", "تجربة الأذان")).firstMatch
        let appeared = fired.waitForExistence(timeout: 40)
        shot("4-alarm")
        if !appeared { print(springboard.debugDescription) }
        XCTAssertTrue(appeared)
    }
}
