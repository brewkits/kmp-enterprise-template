import XCTest
@testable import KmpBase

/// Guards the iOS screenshot shield. It depends on UIKit's private layout of a secure
/// UITextField; if a new iOS changes it, these fail instead of the shield silently doing nothing.
final class ScreenShieldTests: XCTestCase {
    func test_protectedContainer_hostsContentInTheSecureCanvas() {
        let content = UIViewController()
        let container = ScreenShield.makeContainer(for: content, enabled: true)

        container.loadViewIfNeeded()

        let secure = try? XCTUnwrap(container as? SecureHostingController)
        XCTAssertEqual(secure?.isCaptureProof, true, "secure canvas not found on this iOS version")
        XCTAssertTrue(content.view.isDescendant(of: container.view))
        XCTAssertTrue(container.view.isUserInteractionEnabled)
    }

    func test_unprotectedContainer_isTheContentItself() {
        let content = UIViewController()

        XCTAssertTrue(ScreenShield.makeContainer(for: content, enabled: false) === content)
    }
}
