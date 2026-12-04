import XCTest
@testable import TripMate

final class SmokeTests: XCTestCase {
    func testBundleLoads() {
        XCTAssertNotNil(Bundle(for: SmokeTests.self))
    }
}
