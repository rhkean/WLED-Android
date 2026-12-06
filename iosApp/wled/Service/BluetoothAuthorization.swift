import CoreBluetooth
import Observation
import SwiftUI

/// Tracks and requests Bluetooth access for the "Enable Bluetooth (BLE)" setting.
///
/// iOS shows its Bluetooth prompt the first time the app creates a `CBCentralManager`, so ``request(onAllowed:)``
/// creates one only when access hasn't been decided yet.
@MainActor
@Observable
final class BluetoothAuthorization: NSObject {

    private(set) var status: CBManagerAuthorization = CBManager.authorization

    @ObservationIgnored private var centralManager: CBCentralManager?
    @ObservationIgnored private var pendingOnAllowed: (() -> Void)?

    var isAllowed: Bool { status == .allowedAlways }

    /// The user (or a device policy) refused access; only the Settings app can change it.
    var isDenied: Bool { status == .denied || status == .restricted }

    /// Calls `onAllowed` once access is granted: right away if it already is, after the system prompt otherwise.
    /// Does nothing when access was denied.
    func request(onAllowed: @escaping () -> Void) {
        refresh()
        if isAllowed {
            onAllowed()
            return
        }
        guard status == .notDetermined else { return }
        pendingOnAllowed = onAllowed
        if centralManager == nil {
            // The power alert is off: a disabled Bluetooth radio is handled where BLE is used, not here
            centralManager = CBCentralManager(
                delegate: self,
                queue: nil,
                options: [CBCentralManagerOptionShowPowerAlertKey: false]
            )
        }
    }

    /// A toggle binding for a setting that needs Bluetooth access: it reads as off while access is missing,
    /// and turning it on asks for access first (the setting turns on only once access is granted).
    func settingBinding(_ setting: Binding<Bool>) -> Binding<Bool> {
        Binding(
            get: { setting.wrappedValue && self.isAllowed },
            set: { enabled in
                if enabled {
                    self.request { setting.wrappedValue = true }
                } else {
                    setting.wrappedValue = false
                }
            }
        )
    }

    /// Re-reads the current access, e.g. when the app returns from the Settings app.
    func refresh() {
        status = CBManager.authorization
        if isAllowed, let onAllowed = pendingOnAllowed {
            pendingOnAllowed = nil
            onAllowed()
        }
    }
}

extension BluetoothAuthorization: CBCentralManagerDelegate {
    nonisolated func centralManagerDidUpdateState(_ central: CBCentralManager) {
        // Called on the main queue (queue: nil above) once the user answers the prompt
        MainActor.assumeIsolated {
            refresh()
        }
    }
}
