import XCTest

class MirabelleUITestCase: XCTestCase {
    let app = XCUIApplication(bundleIdentifier: "com.mirabelle.app.ios.development")

    override func setUp() {
        super.setUp()
        continueAfterFailure = false
        let runID = ProcessInfo.processInfo.environment["MIRABELLE_UI_RUN_ID"] ?? ""
        XCTAssertTrue(runID.range(of: "^[a-f0-9]{32}$", options: .regularExpression) != nil,
            "Start UI tests through scripts/ui/run.py ios")
        app.launchArguments.append("--mirabelle-ui-test")
        app.launch()
    }

    func tagged(_ name: String) -> XCUIElement {
        app.descendants(matching: .any).matching(identifier: name).firstMatch
    }

    func labeled(_ name: String) -> XCUIElement {
        app.descendants(matching: .any)
            .matching(NSPredicate(format: "label == %@", name)).firstMatch
    }

    func waitForElement(_ element: XCUIElement, timeout: TimeInterval = 20) -> Bool {
        element.exists || element.waitForExistence(timeout: timeout)
    }

    func expectText(_ text: String, timeout: TimeInterval = 20) {
        XCTAssertTrue(waitForElement(labeled(text), timeout: timeout), "Missing text: \(text)")
    }

    func expectShoppingItem(_ name: String) {
        expectText("Shopping list")
        let item = labeled(name)
        if waitForElement(item, timeout: 10) { return }
        for _ in 0..<8 {
            app.swipeUp(velocity: .slow)
            if waitForElement(item, timeout: 3) { return }
        }
        XCTFail("Missing shopping item: \(name)")
    }

    func expectTextAfterScrolling(_ text: String) {
        let element = labeled(text)
        for _ in 0..<8 {
            if waitForElement(element, timeout: 1) {
                waitForStableFrame(element)
                return
            }
            app.swipeUp(velocity: .slow)
        }
        XCTFail("Missing text after scrolling: \(text)")
    }

    func dismissKeyboardTutorial() {
        for owner in [app, XCUIApplication(bundleIdentifier: "com.apple.springboard")] {
            let tutorialButton = owner.buttons["Continue"].firstMatch
            if tutorialButton.exists {
                tutorialButton.tap()
                break
            }
        }
    }

    @discardableResult
    func scrollTowardAndWait(_ element: XCUIElement, formField: Bool = false) -> CGRect {
        dismissKeyboardTutorial()
        let keyboardVisible = app.keyboards.firstMatch.exists
        let height = app.frame.height
        let targetY = height * (keyboardVisible || formField ? 0.33 : 0.55)
        let midY = element.frame.midY
        let isAbove = midY < targetY
        let distance = min(abs(midY - targetY), height * (keyboardVisible ? 0.12 : 0.3))
        let startY = isAbove ? (keyboardVisible ? 0.27 : 0.35) : (keyboardVisible ? 0.39 : 0.7)
        let endY = startY + (isAbove ? distance / height : -distance / height)
        let start = app.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: startY))
        let end = app.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: endY))
        start.press(forDuration: 0.1, thenDragTo: end, withVelocity: .slow, thenHoldForDuration: 0.2)
        return waitForStableFrame(element)
    }

    @discardableResult
    func waitForStableFrame(_ element: XCUIElement) -> CGRect {
        var previous = element.frame
        var stableSamples = 0
        for _ in 0..<12 {
            Thread.sleep(forTimeInterval: 0.25)
            let current = element.frame
            let stable = abs(current.minY - previous.minY) < 1 && abs(current.maxY - previous.maxY) < 1
            stableSamples = stable ? stableSamples + 1 : 0
            if stableSamples == 2 { return current }
            previous = current
        }
        return previous
    }

    func reveal(_ element: XCUIElement) {
        for _ in 0..<12 {
            if element.isHittable { return }
            scrollTowardAndWait(element)
        }
        XCTAssertTrue(element.isHittable,
            "Control remains hidden: \(element.identifier), frame: \(element.frame)")
    }

    func tapTag(_ name: String) {
        let element = tagged(name)
        XCTAssertTrue(waitForElement(element), "Missing control: \(name)")
        if name.hasSuffix("-save") {
            waitForStableFrame(element)
            XCTAssertTrue(element.isHittable || element.wait(for: \.isHittable, toEqual: true, timeout: 10),
                "Control remains hidden: \(name), frame: \(element.frame)")
        } else {
            reveal(element)
        }
        element.tap()
    }

    func tapLabel(_ name: String) {
        let element = labeled(name)
        XCTAssertTrue(waitForElement(element), "Missing control: \(name)")
        reveal(element)
        element.tap()
    }

    func revealFormField(_ field: XCUIElement) {
        var frame = waitForStableFrame(field)
        for _ in 0..<40 {
            let height = app.frame.height
            let bottom = height * 0.46
            if frame.minY > height * 0.23 && frame.maxY < bottom && field.isHittable {
                return
            }
            frame = scrollTowardAndWait(field, formField: true)
        }
        XCTFail("Form field remains hidden: \(field.identifier), frame: \(field.frame)")
    }

    func waitForFieldValue(_ field: XCUIElement, containing value: String) -> Bool {
        let deadline = ProcessInfo.processInfo.systemUptime + 8
        repeat {
            if (field.value as? String)?.contains(value) == true { return true }
            Thread.sleep(forTimeInterval: 0.25)
        } while ProcessInfo.processInfo.systemUptime < deadline
        return (field.value as? String)?.contains(value) == true
    }

    func enter(_ value: String, in name: String, replacing: Bool = false) {
        let field = tagged(name)
        XCTAssertTrue(waitForElement(field), "Missing field: \(name)")
        let isFormField = name.hasPrefix("recipe-") || name.hasSuffix("-name")
        if isFormField {
            revealFormField(field)
        } else {
            reveal(field)
        }
        let tapOffset = name.hasPrefix("recipe-")
            ? CGVector(dx: 0.5, dy: 0.5) : CGVector(dx: 0.75, dy: 0.72)
        let keyboard = app.keyboards.firstMatch
        let hadKeyboard = isFormField && keyboard.exists
        field.coordinate(withNormalizedOffset: tapOffset).tap()
        if isFormField {
            dismissKeyboardTutorial()
            if !hadKeyboard {
                for _ in 0..<2 {
                    if waitForElement(keyboard, timeout: 1) { break }
                    field.coordinate(withNormalizedOffset: tapOffset).tap()
                    dismissKeyboardTutorial()
                }
                XCTAssertTrue(keyboard.exists,
                    "Keyboard did not open for \(name)")
            }
        }
        if replacing, let old = field.value as? String, !old.isEmpty {
            app.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: old.count))
        }
        app.typeText(value)
        if name != "auth-password" {
            XCTAssertTrue(waitForFieldValue(field, containing: value), "Text did not reach \(name)")
        }
    }
}

final class MirabelleMainUITests: MirabelleUITestCase {
    func editCollection(_ tab: String, from oldName: String, to newName: String,
                        title: String, field: String, save: String) {
        tapTag(tab)
        tapLabel(oldName)
        tapLabel("Edit")
        expectText(title)
        enter(newName, in: field, replacing: true)
        tapTag(save)
        expectText(newName)
    }

    func testSeededCatalogTabs() {
        expectText("Lemon Rice")
        tapTag("nav-wines")
        expectText("Ruby Hill")
        tapTag("nav-drinks")
        expectText("Juniper Gin")
        tapTag("nav-cocktails")
        expectText("Lime Fizz")
        tapTag("nav-dinners")
        expectText("Sunday Supper")
        tapTag("nav-settings")
        expectText("Import / Export")
        tapTag("nav-recipes")
        expectText("Carrot Soup")
    }

    func testRecipeValidationAndSave() {
        tapTag("recipe-add")
        expectText("New Recipe")
        enter("UI Test Pasta", in: "recipe-name")
        tapTag("recipe-save")
        expectText("Add an ingredient")
        expectText("Add a step")

        enter("20", in: "recipe-time")
        enter("2", in: "recipe-servings")
        enter("Pasta", in: "recipe-ingredient-0")
        enter("100", in: "recipe-quantity-0")
        enter("g", in: "recipe-unit-0")
        enter("Boil the pasta.", in: "recipe-step-0")
        tapTag("recipe-save")
        expectText("UI Test Pasta")
        tapLabel("UI Test Pasta")
        expectText("Boil the pasta.")
        tapTag("recipe-shopping")
        expectText("Added to shopping list")
        tapTag("nav-shopping")
        expectShoppingItem("Pasta")
        tapTag("nav-recipes")
        tapLabel("UI Test Pasta")
        tapTag("recipe-edit")
        enter("UI Test Pasta Edited", in: "recipe-name", replacing: true)
        tapTag("recipe-save")
        expectText("UI Test Pasta Edited")
        app.terminate()
        app.launch()
        expectText("UI Test Pasta Edited")
    }

    func testShoppingAndCookingFromRecipe() {
        expectText("Lemon Rice")
        tapLabel("Lemon Rice")
        expectText("Rinse the rice.")
        tapTag("recipe-shopping")
        expectText("Added to shopping list")
        tapTag("nav-shopping")
        expectShoppingItem("Rice")
        tapTag("nav-recipes")
        tapLabel("Lemon Rice")
        tapTag("recipe-cook")
        expectText("Rinse the rice.")
        tapLabel("Next")
        expectText("Cook the rice.")
    }

    func testSettingsAndImportControls() {
        tapTag("nav-settings")
        expectText("Import / Export")
        expectText("Language")
        let importButton = tagged("settings-import")
        XCTAssertTrue(waitForElement(importButton), "Import control is hidden")
        reveal(importButton)
        waitForStableFrame(importButton)
        importButton.tap()
        let cancel = app.buttons["Cancel"].firstMatch
        XCTAssertTrue(cancel.wait(for: \.isHittable, toEqual: true, timeout: 30),
            "Archive picker did not open")
        cancel.tap()
        XCTAssertTrue(cancel.waitForNonExistence(timeout: 15), "Archive picker did not close")
        expectText("Import / Export")
        expectTextAfterScrolling("Import measurement units")
        tapLabel("Import measurement units")
        enter("aax", in: "unit-input")
        tapLabel("Add")
        expectText("Added aax")
        tapTag("unit-delete-aax")
        expectText("Deleted aax")
    }

    func testZEditCollectionsAndReopen() {
        editCollection("nav-wines", from: "Ruby Hill", to: "Ruby Hill Edited",
                       title: "Edit Wine", field: "wine-name", save: "wine-save")
        editCollection("nav-drinks", from: "Juniper Gin", to: "Juniper Gin Edited",
                       title: "Edit Drink", field: "drink-name", save: "drink-save")
        editCollection("nav-cocktails", from: "Lime Fizz", to: "Lime Fizz Edited",
                       title: "Edit Cocktail", field: "cocktail-name", save: "cocktail-save")
        editCollection("nav-dinners", from: "Sunday Supper", to: "Sunday Supper Edited",
                       title: "Edit Dinner", field: "dinner-name", save: "dinner-save")

        app.terminate()
        app.launch()
        editCollection("nav-wines", from: "Ruby Hill Edited", to: "Ruby Hill",
                       title: "Edit Wine", field: "wine-name", save: "wine-save")
        editCollection("nav-drinks", from: "Juniper Gin Edited", to: "Juniper Gin",
                       title: "Edit Drink", field: "drink-name", save: "drink-save")
        editCollection("nav-cocktails", from: "Lime Fizz Edited", to: "Lime Fizz",
                       title: "Edit Cocktail", field: "cocktail-name", save: "cocktail-save")
        editCollection("nav-dinners", from: "Sunday Supper Edited", to: "Sunday Supper",
                       title: "Edit Dinner", field: "dinner-name", save: "dinner-save")
    }
}

final class MirabelleAuthUITests: MirabelleUITestCase {
    func testInvalidLoginThenRelaunchAndLogout() {
        expectText("Sign in")
        enter("ui-tester", in: "auth-username")
        enter("incorrect-password", in: "auth-password")
        tapTag("auth-login")
        expectText("Invalid credentials.")

        enter("Mirabelle-ui-test-42", in: "auth-password", replacing: true)
        tapTag("auth-login")
        XCTAssertTrue(tagged("nav-recipes").waitForExistence(timeout: 20))
        app.terminate()
        app.launch()
        XCTAssertTrue(tagged("nav-recipes").waitForExistence(timeout: 20))
        tapTag("nav-settings")
        tapTag("settings-logout")
        if !tagged("auth-login").waitForExistence(timeout: 5) {
            tapTag("settings-logout")
        }
        XCTAssertTrue(tagged("auth-login").waitForExistence(timeout: 20))
        app.terminate()
        app.launch()
        XCTAssertTrue(tagged("auth-login").waitForExistence(timeout: 20))
        XCTAssertFalse(tagged("nav-recipes").exists)
    }
}
