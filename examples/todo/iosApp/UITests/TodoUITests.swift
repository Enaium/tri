import XCTest

final class TodoUITests: XCTestCase {
    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    func testAddAndDeleteTodo() throws {
        let app = XCUIApplication()
        app.launch()

        let field = app.textFields["Todo title"]
        XCTAssertTrue(field.waitForExistence(timeout: 20))
        field.tap()
        field.typeText("Buy milk")

        app.buttons["Add"].tap()

        let item = app.staticTexts["Buy milk"]
        XCTAssertTrue(item.waitForExistence(timeout: 10))

        app.buttons["Delete"].tap()

        let empty = app.staticTexts
            .containing(NSPredicate(format: "label CONTAINS %@", "Nothing here yet"))
            .firstMatch
        XCTAssertTrue(empty.waitForExistence(timeout: 10))
    }
}
