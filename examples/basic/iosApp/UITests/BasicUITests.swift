import XCTest

final class BasicUITests: XCTestCase {
    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    func testEventAndKotlinError() throws {
        let app = XCUIApplication()
        app.launch()

        let webView = app.webViews.firstMatch
        XCTAssertTrue(webView.waitForExistence(timeout: 20))

        webView.swipeUp()
        webView.swipeUp()

        let emit = app.buttons["Emit from Vue"]
        XCTAssertTrue(emit.waitForExistence(timeout: 10))
        emit.tap()

        let ack = app.staticTexts
            .containing(NSPredicate(format: "label CONTAINS %@", "Kotlin received: hello from Vue"))
            .firstMatch
        XCTAssertTrue(ack.waitForExistence(timeout: 10))

        let failure = app.buttons["Throw in Kotlin"]
        XCTAssertTrue(failure.waitForExistence(timeout: 10))
        failure.tap()

        let error = app.staticTexts
            .containing(NSPredicate(format: "label CONTAINS %@", "DEMO_FAILURE"))
            .firstMatch
        XCTAssertTrue(error.waitForExistence(timeout: 10))
    }
}
