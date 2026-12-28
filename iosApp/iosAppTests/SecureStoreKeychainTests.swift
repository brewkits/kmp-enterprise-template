import XCTest
import Security
import ComposeApp

/// The secure store keeps the session tokens in the Keychain. They must be readable while the
/// phone is locked (background token refresh) and must not move to another device through a
/// backup, so every item has to carry kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly.
///
/// Earlier builds created the vault without a class, so KVault used its default,
/// kSecAttrAccessibleWhenUnlocked, and it never changes the class of an existing item. These
/// tests write such a legacy item and check that the upgrade moves it without touching its value.
final class SecureStoreKeychainTests: XCTestCase {
    private let service = "com.kmp.base.secure_store"
    private let account = "accessibility_probe"

    override func tearDown() {
        SecItemDelete([
            kSecClass: kSecClassGenericPassword,
            kSecAttrService: service,
            kSecAttrAccount: account,
        ] as CFDictionary)
        super.tearDown()
    }

    func test_upgrade_movesALegacyItemToAfterFirstUnlockThisDeviceOnly_andKeepsItsValue() throws {
        let value = Data("legacy-token".utf8)
        let addStatus = SecItemAdd([
            kSecClass: kSecClassGenericPassword,
            kSecAttrService: service,
            kSecAttrAccount: account,
            kSecValueData: value,
            kSecAttrAccessible: kSecAttrAccessibleWhenUnlocked,
        ] as CFDictionary, nil)
        XCTAssertEqual(addStatus, errSecSuccess, "Keychain unavailable: is the test host signed?")
        XCTAssertEqual(probeAttribute(kSecAttrAccessible) as? String, kSecAttrAccessibleWhenUnlocked as String)

        XCTAssertEqual(SecureStoreDiagnostics.shared.upgradeStoredItems(), errSecSuccess)

        XCTAssertEqual(
            probeAttribute(kSecAttrAccessible) as? String,
            kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly as String
        )
        XCTAssertEqual(probeValue(), value)
        XCTAssertEqual(SecureStoreDiagnostics.shared.storedAccessibility(), "AFTER_FIRST_UNLOCK_THIS_DEVICE_ONLY")
    }

    private func probeAttribute(_ key: CFString) -> Any? {
        var result: CFTypeRef?
        let status = SecItemCopyMatching([
            kSecClass: kSecClassGenericPassword,
            kSecAttrService: service,
            kSecAttrAccount: account,
            kSecReturnAttributes: true,
            kSecMatchLimit: kSecMatchLimitOne,
        ] as CFDictionary, &result)
        guard status == errSecSuccess, let attributes = result as? [CFString: Any] else { return nil }
        return attributes[key]
    }

    private func probeValue() -> Data? {
        var result: CFTypeRef?
        let status = SecItemCopyMatching([
            kSecClass: kSecClassGenericPassword,
            kSecAttrService: service,
            kSecAttrAccount: account,
            kSecReturnData: true,
            kSecMatchLimit: kSecMatchLimitOne,
        ] as CFDictionary, &result)
        return status == errSecSuccess ? result as? Data : nil
    }
}
