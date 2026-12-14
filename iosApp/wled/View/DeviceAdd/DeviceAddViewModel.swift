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

    var address: String = "" {
        // Typing an address replaces the picked board
        didSet { if !address.isEmpty { selectedBoard = nil } }
    }
    /// Boards found over Bluetooth that aren't paired yet, for the menu.
    var nearbyBoards: [NearbyBleBoard] = []
    /// The board picked in the menu: Add pairs it instead of contacting ``address``.
    var selectedBoard: NearbyBleBoard?
    /// A Bluetooth scan started by ``startBleScan()`` is running.
    var isBleScanning = false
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

    func observeNearbyBoards() async {
        for await boards in nearbyBleBoards.sortedBoards {
            guard !Task.isCancelled else { break }
            nearbyBoards = boards
        }
    }

    /// Scans for Bluetooth boards for 15 seconds (only while BLE is enabled and available).
    func startBleScan() {
        if bleScan?.isActive == true { return }
        let scan = nearbyBleBoards.startScanRound(seconds: NearbyBleBoards.companion.ADD_DEVICE_SCAN_SECONDS)
        bleScan = scan
        isBleScanning = true
        Task {
            try? await scan.join()
            if bleScan === scan { isBleScanning = false }
        }
    }

    func stopBleScan() {
        bleScan?.stop()
        bleScan = nil
        isBleScanning = false
    }

    func selectBoard(_ board: NearbyBleBoard) {
        address = ""
        selectedBoard = board
    }

    /// What the "Adding" step shows: the picked board's name, or the address.
    var addingLabel: String {
        selectedBoard?.displayName ?? address
    }

    func submitCreateDevice() {
        if let board = selectedBoard {
            Task { await pair(board) }
            return
        }
        guard let valid = addressValidator.validate(rawAddress: address) as? AddressValidationResult.Valid else {
            currentStep = .form(errorMessage: Error.enterValidAddress)
            return
        }
        let sanitizedAddress = valid.sanitizedAddress
        Task {
            await findDevice(sanitizedAddress: sanitizedAddress)
        }
    }

    private func pair(_ board: NearbyBleBoard) async {
        currentStep = .adding
        let result = try? await nearbyBleBoards.pair(bleId: board.bleId)
        // The board leaves the found list whatever the result
        selectedBoard = nil
        if let paired = result as? BlePairingResult.Paired {
            currentStep = .success(device: paired.device)
        } else {
            currentStep = .form(errorMessage: result?.message ?? Error.cantConnect)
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
