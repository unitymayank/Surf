package com.surf.music.core.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.surf.music.core.model.AudioOutputDevice
import com.surf.music.core.model.OutputDeviceType
import com.surf.music.core.model.UsbDacState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Monitors active audio output routes (Speaker, Wired, Bluetooth, USB DAC)
 * and computes bit-perfect capability flags without blocking the main thread.
 */
class AudioDeviceMonitor(context: Context) {

    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _devices = MutableStateFlow<List<AudioOutputDevice>>(emptyList())
    val devices: StateFlow<List<AudioOutputDevice>> = _devices.asStateFlow()

    private val _activeDevice = MutableStateFlow<AudioOutputDevice?>(null)
    val activeDevice: StateFlow<AudioOutputDevice?> = _activeDevice.asStateFlow()

    private val _usbDacState = MutableStateFlow(UsbDacState())
    val usbDacState: StateFlow<UsbDacState> = _usbDacState.asStateFlow()

    private var registered = false

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refresh()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refresh()
        }
    }

    fun start() {
        if (registered) return
        registered = true
        runCatching {
            audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        }
        refresh()
    }

    fun stop() {
        if (!registered) return
        registered = false
        runCatching {
            audioManager.unregisterAudioDeviceCallback(callback)
        }
    }

    fun refresh() {
        val rawDevices = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrDefault(emptyArray())

        val mapped = rawDevices.mapNotNull { info ->
            val type = mapDeviceType(info.type) ?: return@mapNotNull null
            val rates = info.sampleRates.toList().filter { it > 0 }.sorted()
            val maxRate = rates.lastOrNull() ?: 48_000
            val maxChannels = info.channelCounts.maxOrNull() ?: 2
            val isUsbDac = type == OutputDeviceType.USB_DAC
            AudioOutputDevice(
                id = "${type.name}_${info.id}",
                name = info.productName?.toString()?.takeIf { it.isNotBlank() } ?: defaultName(type),
                type = type,
                sampleRateHz = maxRate,
                bitDepth = if (isUsbDac) 24 else 16,
                channels = maxChannels,
                isActive = false,
                supportsBitPerfect = isUsbDac
            )
        }

        val active = mapped.firstOrNull { it.type == OutputDeviceType.USB_DAC }
            ?: mapped.firstOrNull { it.type == OutputDeviceType.WIRED_HEADPHONES }
            ?: mapped.firstOrNull { it.type == OutputDeviceType.BLUETOOTH_LE_AUDIO }
            ?: mapped.firstOrNull { it.type == OutputDeviceType.BLUETOOTH_A2DP }
            ?: mapped.firstOrNull { it.type == OutputDeviceType.PHONE_SPEAKER }
            ?: AudioOutputDevice(
                id = "default_speaker",
                name = "Device Speaker",
                type = OutputDeviceType.PHONE_SPEAKER,
                sampleRateHz = 48_000,
                bitDepth = 16,
                channels = 2,
                isActive = true
            )

        _devices.value = mapped.map { it.copy(isActive = it.id == active.id) }
        _activeDevice.value = active.copy(isActive = true)

        val usbInfo = rawDevices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (usbInfo != null) {
            val rates = usbInfo.sampleRates.toList().filter { it > 0 }.sorted()
            _usbDacState.value = UsbDacState(
                isConnected = true,
                deviceName = usbInfo.productName?.toString()?.ifBlank { "USB Audio DAC" } ?: "USB Audio DAC",
                bitPerfectEnabled = _usbDacState.value.bitPerfectEnabled,
                bitPerfectActive = _usbDacState.value.bitPerfectEnabled,
                negotiatedSampleRateHz = rates.lastOrNull() ?: 96_000,
                negotiatedBitDepth = 24,
                supportedSampleRatesHz = rates.ifEmpty { listOf(44_100, 48_000, 96_000, 192_000) },
                exclusiveModeRequested = _usbDacState.value.bitPerfectEnabled,
                statusMessage = if (_usbDacState.value.bitPerfectEnabled) {
                    "Bit-Perfect USB direct output ready"
                } else {
                    "USB DAC connected (mixer mode)"
                }
            )
        } else {
            _usbDacState.value = _usbDacState.value.copy(
                isConnected = false,
                deviceName = null,
                bitPerfectActive = false,
                negotiatedSampleRateHz = 0,
                negotiatedBitDepth = 0,
                statusMessage = "No USB DAC detected"
            )
        }
    }

    fun setBitPerfectEnabled(enabled: Boolean) {
        val current = _usbDacState.value
        _usbDacState.value = current.copy(
            bitPerfectEnabled = enabled,
            bitPerfectActive = enabled && current.isConnected,
            exclusiveModeRequested = enabled,
            statusMessage = when {
                enabled && current.isConnected -> "Bit-Perfect USB direct output active"
                enabled -> "Armed: will engage on USB DAC connect"
                current.isConnected -> "USB DAC connected (mixer mode)"
                else -> "No USB DAC detected"
            }
        )
    }

    private fun mapDeviceType(type: Int): OutputDeviceType? = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> OutputDeviceType.PHONE_SPEAKER
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> OutputDeviceType.WIRED_HEADPHONES
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> OutputDeviceType.BLUETOOTH_A2DP
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_HEADSET -> OutputDeviceType.USB_DAC
        else -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
            ) {
                OutputDeviceType.BLUETOOTH_LE_AUDIO
            } else {
                null
            }
        }
    }

    private fun defaultName(type: OutputDeviceType): String = when (type) {
        OutputDeviceType.PHONE_SPEAKER -> "Device Speaker"
        OutputDeviceType.WIRED_HEADPHONES -> "Wired Headphones"
        OutputDeviceType.BLUETOOTH_A2DP -> "Bluetooth Audio"
        OutputDeviceType.BLUETOOTH_LE_AUDIO -> "LE Audio Device"
        OutputDeviceType.USB_DAC -> "USB Hi-Res DAC"
        OutputDeviceType.CAST_OR_REMOTE -> "Cast Device"
    }
}
