package cz.danopat.kulecnik

import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.Context
import java.util.concurrent.Executors

@SuppressLint("MissingPermission")
class BleKeyboardHelper(
    private val context: Context,
    private val onStatusChange: (String) -> Unit
) {
    private var hidDevice: BluetoothHidDevice? = null
    private var connectedDevice: BluetoothDevice? = null
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()

    // Standardní USB HID Report Descriptor pro klávesnici
    private val hidDescriptor = byteArrayOf(
        0x05, 0x01, // Usage Page (Generic Desktop)
        0x09, 0x06, // Usage (Keyboard)
        0xA1.toByte(), 0x01, // Collection (Application)
        0x05, 0x07, //   Usage Page (Key Codes)
        0x19, 0xE0.toByte(), //   Usage Minimum (224)
        0x29, 0xE7.toByte(), //   Usage Maximum (231)
        0x15, 0x00, //   Logical Minimum (0)
        0x25, 0x01, //   Logical Maximum (1)
        0x75, 0x01, //   Report Size (1)
        0x95.toByte(), 0x08, //   Report Count (8)
        0x81.toByte(), 0x02, //   Input (Data, Variable, Absolute) - Modifier byte
        0x95.toByte(), 0x01, //   Report Count (1)
        0x75, 0x08, //   Report Size (8)
        0x81.toByte(), 0x01, //   Input (Constant) - Reserved byte
        0x95.toByte(), 0x06, //   Report Count (6)
        0x75, 0x08, //   Report Size (8)
        0x15, 0x00, //   Logical Minimum (0)
        0x25, 0x65, //   Logical Maximum (101)
        0x05, 0x07, //   Usage Page (Key Codes)
        0x19, 0x00, //   Usage Minimum (0)
        0x29, 0x65, //   Usage Maximum (101)
        0x81.toByte(), 0x00, //   Input (Data, Array) - Key arrays (6 keys)
        0xC0.toByte()  // End Collection
    )

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            if (registered) {
                onStatusChange("Připraveno – spáruj telefon s ESP32 v nastavení Bluetooth")
                pluggedDevice?.let { hidDevice?.connect(it) }
            } else {
                onStatusChange("HID profil odregistrován")
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedDevice = device
                    onStatusChange("Připojeno k: ${device?.name ?: "ESP32"}")
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    connectedDevice = null
                    onStatusChange("Odpojeno (čekám na připojení ESP32)")
                }
            }
        }
    }

    fun start() {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            onStatusChange("Zapni prosím Bluetooth!")
            return
        }

        bluetoothAdapter.getProfileProxy(context, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                if (profile == BluetoothProfile.HID_DEVICE) {
                    hidDevice = proxy as BluetoothHidDevice
                    val sdp = BluetoothHidDeviceAppSdpSettings(
                        "Kulecnik Klavesnice",
                        "Ovladac kulecniku Dan Opat",
                        "Dan Opat",
                        BluetoothHidDevice.SUBCLASS1_KEYBOARD,
                        hidDescriptor
                    )
                    hidDevice?.registerApp(sdp, null, null, Executors.newSingleThreadExecutor(), callback)
                }
            }

            override fun onServiceDisconnected(profile: Int) {
                hidDevice = null
            }
        }, BluetoothProfile.HID_DEVICE)
    }

    fun sendKey(hidKeyCode: Byte) {
        val device = connectedDevice ?: return
        // Stisk klávesy
        hidDevice?.sendReport(device, 0, byteArrayOf(0, 0, hidKeyCode, 0, 0, 0, 0, 0))
        Thread.sleep(25)
        // Uvolnění klávesy
        hidDevice?.sendReport(device, 0, byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0))
        Thread.sleep(25)
    }

    fun stop() {
        hidDevice?.unregisterApp()
    }
}
