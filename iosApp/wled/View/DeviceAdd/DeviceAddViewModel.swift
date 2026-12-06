//
//  DeviceAddViewModel.swift
//  WLED
//
//  Created by Christophe Gagnier on 2025-12-21.
//

import Foundation
import Observation
import Shared

@MainActor
@Observable
final class DeviceAddViewModel {

    var address: String = ""
    var currentStep: Step = .form()
    private let firstContactService: DeviceFirstContactService
    private let addressValidator: AddressValidator
    private let nearbyBleBoards: NearbyBleBoards
    @ObservationIgnored private var bleScan: BleScanRound?

    init(
        firstContactService: DeviceFirstContactService = AppDatabase.shared.deviceFirstContactService,
        addressValidator: AddressValidator = AppDatabase.shared.addressValidator,
        nearbyBleBoards: NearbyBleBoards = AppDatabase.shared.nearbyBleBoards
    ) {
        self.firstContactService = firstContactService
        self.addressValidator = addressValidator
        self.nearbyBleBoards = nearbyBleBoards
    }

    /// Scans for BLE boards while the add-device screen is shown (only while BLE is enabled and available).
    func startBleScan() {
        if bleScan?.isActive == true { return }
        bleScan = nearbyBleBoards.startContinuousScan()
    }

    func stopBleScan() {
        bleScan?.stop()
        bleScan = nil
    }

    func submitCreateDevice() {
        guard let valid = addressValidator.validate(rawAddress: address) as? AddressValidationResult.Valid else {
            currentStep = .form(errorMessage: Error.enterValidAddress)
            return
        }
        let sanitizedAddress = valid.sanitizedAddress
        Task {
            await findDevice(sanitizedAddress: sanitizedAddress)
        }
    }

    /// Starts searching for the device and adds it, if one is found
    private func findDevice(sanitizedAddress: String) async {
        currentStep = .adding
        do {
            let newDevice = try await firstContactService.fetchAndUpsertDevice(
                rawAddress: sanitizedAddress
            )
            currentStep = .success(device: newDevice)
        } catch let error {
            print("Error: \(error)")
            currentStep = .form(errorMessage: Error.cantConnect)
        }
    }

    // MARK: - State enum
    enum Step: Equatable {
        case form(errorMessage: String = "")
        case adding
        case success(device: Device)

        var isForm: Bool {
            if case .form = self { return true }
            return false
        }
    }

    // MARK: - Struct with magic stuff
    struct Error {
        static let enterValidAddress = String(localized: "Please enter a valid address")
        static let cantConnect = String(localized: "Could not connect to the device. Verify the address")
    }
}
