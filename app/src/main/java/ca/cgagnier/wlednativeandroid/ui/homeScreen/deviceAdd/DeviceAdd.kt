package ca.cgagnier.wlednativeandroid.ui.homeScreen.deviceAdd

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.cgagnier.wlednativeandroid.R
import ca.cgagnier.wlednativeandroid.service.ble.NearbyBleBoard
import ca.cgagnier.wlednativeandroid.ui.components.BleSignalIcon
import ca.cgagnier.wlednativeandroid.ui.components.blurredDialogProperties
import ca.cgagnier.wlednativeandroid.ui.components.deviceName
import org.koin.androidx.compose.koinViewModel

@Composable
fun DeviceAdd(
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    viewModel: DeviceAddViewModel = koinViewModel(),
) {
    val state = viewModel.state

    DisposableEffect(viewModel) {
        onDispose { viewModel.stopBleScan() }
    }

    val dismissRequest = {
        onDismissRequest()
        viewModel.clear()
    }

    Dialog(
        onDismissRequest = dismissRequest,
        properties = blurredDialogProperties(),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = modifier
                    .padding(16.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .fillMaxSize()
                    .height(IntrinsicSize.Max),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.add_a_device),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 16.dp),
                )

                when (state.step) {
                    is DeviceAddStep.Form -> step1AddressForm(
                        step = state.step,
                        viewModel = viewModel,
                        onDismissRequest = dismissRequest,
                    )

                    is DeviceAddStep.Adding -> step2Loading(
                        address = viewModel.selectedBoard?.let { it.name ?: stringResource(R.string.ble_unnamed_board) }
                            ?: viewModel.addressState.text.toString(),
                    )

                    is DeviceAddStep.Success -> step3Complete(
                        step = state.step,
                        onDismissRequest = dismissRequest,
                    )
                }
            }
        }
    }
}

@Composable
private fun step1AddressForm(step: DeviceAddStep.Form, viewModel: DeviceAddViewModel, onDismissRequest: () -> Unit) {
    val focusRequester = remember {
        FocusRequester()
    }
    val focusManager = LocalFocusManager.current

    LaunchedEffect("initialFocus") {
        focusRequester.requestFocus()
    }
    OutlinedTextField(
        state = viewModel.addressState,
        label = { Text(stringResource(R.string.ip_address_or_url)) },
        isError = step.addressError != null,
        supportingText = {
            if (step.addressError != null) {
                Text(stringResource(step.addressError))
            }
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Next,
            keyboardType = KeyboardType.Uri,
        ),
        onKeyboardAction = {
            focusManager.moveFocus(FocusDirection.Down)
        },
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
    )

    val nearbyBoards by viewModel.nearbyBoards.collectAsStateWithLifecycle()
    NearbyBoardPicker(
        state = NearbyBoardPickerState(
            boards = nearbyBoards,
            selectedBoard = viewModel.selectedBoard,
            isScanning = viewModel.isBleScanning,
            error = step.bleError,
        ),
        onScan = viewModel::startBleScan,
        onSelect = viewModel::selectBoard,
    )

    AddressFormActions(
        onCancel = onDismissRequest,
        onAdd = { viewModel.submitCreateDevice() },
    )
}

internal data class NearbyBoardPickerState(
    val boards: List<NearbyBleBoard>,
    val selectedBoard: NearbyBleBoard?,
    val isScanning: Boolean,
    @param:StringRes val error: Int?,
)

/** Bluetooth scan button next to a drop-down of the boards found, not paired yet; Add pairs the picked one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NearbyBoardPicker(
    state: NearbyBoardPickerState,
    onScan: () -> Unit,
    onSelect: (NearbyBleBoard) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val unnamed = stringResource(R.string.ble_unnamed_board)
    Row(
        modifier = modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onScan, enabled = !state.isScanning) {
            if (state.isScanning) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    painter = painterResource(R.drawable.baseline_bluetooth_searching_24),
                    contentDescription = stringResource(R.string.ble_scan),
                )
            }
        }
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = Modifier.weight(1f),
        ) {
            OutlinedTextField(
                value = state.selectedBoard?.let { it.name ?: unnamed }.orEmpty(),
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text(stringResource(R.string.ble_nearby_boards)) },
                isError = state.error != null,
                supportingText = state.error?.let { { Text(stringResource(it)) } },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                if (state.boards.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ble_no_boards_found)) },
                        onClick = {},
                        enabled = false,
                    )
                }
                state.boards.forEach { board ->
                    DropdownMenuItem(
                        text = { Text(board.name ?: unnamed) },
                        trailingIcon = { BleSignalIcon(rssi = board.rssi, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            onSelect(board)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AddressFormActions(onCancel: () -> Unit, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(onClick = onCancel) {
            Text(stringResource(R.string.cancel))
        }
        Button(onClick = onAdd) {
            Icon(
                painter = painterResource(R.drawable.baseline_add_24),
                contentDescription = stringResource(R.string.add_a_device),
            )
            Text(stringResource(R.string.add))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun step2Loading(address: String) {
    LoadingIndicator(
        modifier = Modifier.size(48.dp),
    )
    Text(
        stringResource(R.string.add_adding_device, address),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(12.dp),
        maxLines = 1,
        overflow = TextOverflow.MiddleEllipsis,
    )
}

@Composable
private fun step3Complete(step: DeviceAddStep.Success, onDismissRequest: () -> Unit) {
    Icon(
        modifier = Modifier
            .height(48.dp)
            .width(48.dp),
        painter = painterResource(id = R.drawable.baseline_add_task_24),
        contentDescription = stringResource(R.string.success),
        tint = Color(0xFF00b300), // Green
    )
    Text(
        stringResource(R.string.success),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 12.dp),
    )
    Text(
        stringResource(R.string.add_device_added, deviceName(step.device)),
        maxLines = 1,
        overflow = TextOverflow.MiddleEllipsis,
    )

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(
            onClick = {
                onDismissRequest()
            },
        ) {
            Text(stringResource(R.string.done))
        }
    }
}
