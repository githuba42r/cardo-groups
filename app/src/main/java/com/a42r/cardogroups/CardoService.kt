package com.a42r.cardogroups

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.Manifest
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Keeps the headset link warm in the background: remembers the last Cardo, connects when one shows up
 * on the phone's Bluetooth stack, and reconnects if the link drops while it is still nearby.
 */
@SuppressLint("MissingPermission")
class CardoService : Service() {
    interface Listener {
        fun onStatus(status: String)
        fun onLog(line: String)
        fun onGroup(state: GroupState)
        fun onBattery(battery: Battery?) {}
        fun onMute() {}
        fun onUpdate(update: UpdateInfo?) {}
    }

    inner class LocalBinder : Binder() {
        val service: CardoService get() = this@CardoService
    }

    private val main = Handler(Looper.getMainLooper())

    /** A newer release on GitHub, or null. Checked at start and every few hours. */
    @Volatile var update: UpdateInfo? = null
        private set
    private val updateCheck = object : Runnable {
        override fun run() {
            worker.execute {
                val found = Updates.check()
                main.post {
                    update = found
                    listeners.forEach { it.onUpdate(found) }
                    refreshNotification()
                }
            }
            main.postDelayed(this, UPDATE_CHECK_INTERVAL_MS)
        }
    }
    private val worker = Executors.newSingleThreadExecutor()
    private val listeners = CopyOnWriteArrayList<Listener>()
    private val connecting = AtomicBoolean(false)
    /** Opcodes the headset has acknowledged, in order; used while replaying a remembered group. */
    private val acks = LinkedBlockingQueue<Int>()
    private val batteryTracker = BatteryTracker()
    private val alerts by lazy { MuteAlerts(this) }
    /** Decoder state for PACKTALK BOLD and SLIM headsets (CAIP9). Unused for other models. */
    private val caip9 = Caip9Session { target?.address }
    private val pairingTimeout = Runnable { endPairingTimeout() }
    /** Configuration blocks the headset has reported, in order; used while backing up or restoring settings. */
    private val configReplies = LinkedBlockingQueue<ConfigRecord>()
    private lateinit var connection: CardoConnection
    private lateinit var adapter: BluetoothAdapter
    private lateinit var scanner: BlePresenceScanner
    @Volatile private var lastAttemptMs = 0L
    /** Set when the user declines pairing, so the phone is not asked again until they act. */
    @Volatile private var pairingBlocked = false
    @Volatile private var wasBonding = false

    /** Main-thread only. */
    val logLines = ArrayDeque<String>()

    @Volatile var status = "Starting…"
        private set
    @Volatile var target: BluetoothDevice? = null
        private set
    val isLinkConnected: Boolean get() = connection.isConnected

    @Volatile var targetName: String? = null
        private set

    /** The model and name for the title, such as "PT Edge: PhilG". */
    val headsetTitle: String?
        get() = CardoModel.title(target?.let { CardoDevices.model(this, it.address) }, targetName)

    val model: String? get() = target?.let { CardoDevices.model(this, it.address) }

    /** PACKTALK BOLD and SLIM use the older CAIP9 protocol over classic RFCOMM; this has not been tested on a real unit. */
    val usesCaip9: Boolean get() = Caip9Models.usesCaip9(model)

    /** Renaming the headset and settings backup are only implemented for CAIP64 headsets (the Edge). */
    val supportsSettings: Boolean get() = !usesCaip9

    /** Remembers the model if [name] is a factory model name; a renamed headset keeps the model it was first seen with. */
    private fun learnModel(name: String?) {
        val address = target?.address ?: return
        CardoModel.parse(name)?.let { if (CardoDevices.model(this, address) != it) CardoDevices.saveModel(this, address, it) }
    }
    @Volatile var battery: Battery? = null
        private set

    /** Whether this headset's microphone is muted (reported by the headset) and the group is muted (tracked here). */
    @Volatile var micMuted = false
        private set
    @Volatile var groupMuted = false
        private set

    /** The microphone mute has only been found for CAIP64 headsets. */
    val supportsMicMute: Boolean get() = !usesCaip9

    fun setMicMuted(muted: Boolean, onResult: (Result<Unit>) -> Unit) {
        if (!supportsMicMute) return onResult(Result.failure(IOException("Not supported for this headset")))
        send(CaipPackets.micMute(muted)) { result ->
            // The headset echoes the new state, which onData records; assume it took effect meanwhile.
            if (result.isSuccess) setMute(mic = muted)
            onResult(result)
        }
    }

    fun setGroupMuted(muted: Boolean, onResult: (Result<Unit>) -> Unit) {
        // CAIP9 can only toggle, so send it only when the wanted state differs from the one we believe in.
        if (usesCaip9 && muted == groupMuted) return onResult(Result.success(Unit))
        send(if (usesCaip9) Caip9Packets.toggleGroupMute else CaipPackets.groupMute(muted)) { result ->
            if (result.isSuccess) setMute(group = muted)
            onResult(result)
        }
    }

    private fun setMute(mic: Boolean = micMuted, group: Boolean = groupMuted, announce: Boolean = true) {
        if (mic == micMuted && group == groupMuted) return
        val micChanged = mic != micMuted
        val groupChanged = group != groupMuted
        micMuted = mic
        groupMuted = group
        if (announce) {
            if (micChanged) alerts.speak(getString(if (mic) R.string.say_mic_muted else R.string.say_mic_on))
            if (groupChanged) alerts.speak(getString(if (group) R.string.say_group_muted else R.string.say_group_on))
        }
        main.post {
            updateChime()
            listeners.forEach { it.onMute() }
            refreshNotification()
        }
    }

    /** Beeps every [CHIME_INTERVAL_MS] while something is muted and the setting is on. Main thread. */
    private fun updateChime() {
        main.removeCallbacks(chime)
        if ((micMuted || groupMuted) && CardoDevices.muteChime(this)) main.postDelayed(chime, CHIME_INTERVAL_MS)
    }

    /** Called when the alert settings change. */
    fun onAlertSettingsChanged() = main.post { updateChime() }

    private val chime = object : Runnable {
        override fun run() {
            if (!micMuted && !groupMuted) return
            alerts.beep(group = !micMuted && groupMuted)
            main.postDelayed(this, CHIME_INTERVAL_MS)
        }
    }
    @Volatile var groupState = GroupState()
        private set
    private var retryDelayMs = RETRY_MIN_MS
    private val retryConnect = Runnable { autoConnect() }

    private val bluetoothEvents = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            } ?: return
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> onDeviceSeen(device)
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> onDeviceGone(device)
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> onBondChanged(
                    device,
                    intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE),
                )
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        running = this
        adapter = getSystemService(BluetoothManager::class.java).adapter
        createChannel()
        main.post(updateCheck)
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
        )
        // BLE only: a classic (RFCOMM) link would bring up the phone's audio profiles and steal audio from the MotoEye.
        connection = CardoConnection(
            ble = BleTransport(this, ::log, ::onData, ::onLinkClosed),
            classic = RfcommTransport(::onData, ::onLinkClosed),
            classic9 = RfcommTransport(::onData, ::onLinkClosed, RfcommTransport.CAIP9_UUIDS, RfcommTransport.CAIP9_CHANNEL),
            onLog = ::log,
        )
        scanner = BlePresenceScanner(adapter, ::onHeadsetAdvertising, ::log)
        refreshNotification()
        ContextCompat.registerReceiver(
            this, bluetoothEvents,
            IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        restoreTarget()
        scanConnectedDevices()
        autoConnect()
        updateScan()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // The mute buttons on the notification.
        when (intent?.action) {
            ACTION_TOGGLE_MIC -> if (::connection.isInitialized && connection.isConnected) setMicMuted(!micMuted) { }
            ACTION_TOGGLE_GROUP_MUTE -> if (::connection.isInitialized && connection.isConnected) setGroupMuted(!groupMuted) { }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = LocalBinder()

    override fun onDestroy() {
        if (running === this) running = null
        scanner.stop()
        main.removeCallbacks(chime)
        main.removeCallbacks(updateCheck)
        alerts.shutdown()
        unregisterReceiver(bluetoothEvents)
        connection.close()
        worker.shutdownNow()
        super.onDestroy()
    }

    fun addListener(l: Listener) {
        listeners.add(l)
    }

    fun removeListener(l: Listener) {
        listeners.remove(l)
    }

    /** The user picked this headset by hand: remember it and connect now. */
    fun chooseTarget(device: BluetoothDevice, name: String? = device.name) {
        connection.close()
        pairingBlocked = false
        adoptTarget(device, name)
        retryDelayMs = RETRY_MIN_MS
        requestConnect()
        updateScan()
    }

    private fun connectNow(device: BluetoothDevice) {
        val caip9 = usesCaip9
        connection.connect(device, classicLinkUp = !caip9 && isClassicLinkUp(device), caip9 = caip9)
    }

    /**
     * Starts, joins, extends or cancels a group, in the protocol of the connected headset. [onResult] runs on the main
     * thread. CAIP9 headsets never say when their pairing window opens or closes, so the pairing state is kept here:
     * set when the command went out, and cleared by cancel, by the headset's reports, or after three minutes.
     */
    /** A name typed while the group is forming. It is applied once the headset reports the new group's id. */
    private var pendingGroupName: String? = null
    private var pendingGroupOldId: String? = null

    /** When the last pairing window opened, for the countdown; the window closes by itself after [PAIRING_TIMEOUT_MS]. */
    @Volatile var pairingStartedAtMs = 0L
        private set

    /** The name the group being formed will get: the suggested "Group N" until one is typed. */
    val groupNameBeingFormed: String? get() = pendingGroupName

    /** Names the group that is being started or joined. Blank names are ignored. Takes effect at once if the group is known. */
    fun nameGroupBeingFormed(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        pendingGroupName = trimmed
        applyGroupNames(groupState)
    }

    /** Applies a typed name to a newly reported group, otherwise gives an unnamed group its default "Group N" name. */
    private fun applyGroupNames(state: GroupState) {
        val id = state.callId ?: return
        val pending = pendingGroupName
        if (pending != null && id != pendingGroupOldId) {
            setGroupName(id, pending)
            pendingGroupName = null
            main.post { listeners.forEach { it.onGroup(state) } }
        } else {
            CardoDevices.defaultGroupName(this, id)?.let { setGroupName(id, it) }
        }
    }

    fun groupCommand(command: GroupCommand, onResult: (Result<Unit>) -> Unit) {
        if (command != GroupCommand.CANCEL) pairingStartedAtMs = System.currentTimeMillis()
        if (command == GroupCommand.CANCEL) {
            // Stopping as soon as everyone has joined can come before the headset reports the new group, so keep the
            // typed name a little longer for it.
            main.postDelayed({ pendingGroupName = null }, 15_000)
        }
        if (command == GroupCommand.START || command == GroupCommand.JOIN) {
            // A new group starts with the next unused "Group N"; typing a name in the dialog replaces it.
            pendingGroupName = CardoDevices.nextGroupName(this)
            pendingGroupOldId = groupState.callId
        }
        val packet = if (usesCaip9) Caip9Packets.forCommand(command) else when (command) {
            GroupCommand.START -> CaipPackets.startGroup
            GroupCommand.JOIN -> CaipPackets.joinGroup
            GroupCommand.ADD_RIDERS -> CaipPackets.addRiders
            GroupCommand.CANCEL -> CaipPackets.cancelGrouping
        }
        send(packet) { result ->
            if (result.isSuccess && usesCaip9) {
                setGroupState(caip9.onCommand(command, groupState))
                main.removeCallbacks(pairingTimeout)
                if (command != GroupCommand.CANCEL) main.postDelayed(pairingTimeout, PAIRING_TIMEOUT_MS)
            }
            onResult(result)
        }
    }

    /** Connects once now, even with auto reconnect off (tapping the status line). */
    fun connectOnDemand() {
        pairingBlocked = false
        retryDelayMs = RETRY_MIN_MS
        requestConnect()
    }

    private fun endPairingTimeout() {
        if (!caip9.isPairing) return
        log("Pairing timed out")
        send(Caip9Packets.cancelGrouping) {}
        setGroupState(caip9.endPairing(groupState))
    }

    private fun setGroupState(next: GroupState) {
        if (next == groupState) return
        groupState = next
        refreshNotification()
        main.post { listeners.forEach { it.onGroup(next) } }
    }

    /** Sends one packet, connecting first if the warm link was lost. [onResult] runs on the main thread. */
    fun send(packet: ByteArray, onResult: (Result<Unit>) -> Unit) {
        pairingBlocked = false
        val device = target
        worker.execute {
            val result = runCatching {
                if (device == null) throw IOException("No headset selected")
                if (!connection.isConnected) {
                    setStatus("Connecting…")
                    connectNow(device)
                    onConnected()
                }
                connection.send(packet)
            }
            result.exceptionOrNull()?.let { log("Send failed: ${it.message}") }
            main.post { onResult(result) }
        }
    }

    fun rememberedGroups(): List<RememberedGroup> = GroupStore.load(this)

    fun forgetGroup(callId: String) = GroupStore.forget(this, callId)

    /**
     * Deletes a group from the headset as well as from the app. The headset can only delete the group it is in, so a
     * group it is not in is switched to first, and the headset goes back to the group it was in once the delete is done
     * (unless that was the group deleted). The app forgets the group only once the headset has taken the delete.
     */
    fun deleteGroup(group: RememberedGroup, onResult: (Result<Unit>) -> Unit) {
        val previousId = groupState.callId
        fun sendDelete() {
            send(if (usesCaip9) Caip9Packets.deleteGroup else CaipPackets.deleteGroup) { result ->
                if (result.isSuccess) {
                    log("Deleted group ${group.callId} from the headset")
                    GroupStore.forget(this, group.callId)
                }
                val previous = previousId?.takeIf { it != group.callId }?.let { id -> rememberedGroups().firstOrNull { it.callId == id } }
                if (result.isSuccess && previous != null) switchToGroup(previous, onResult) else onResult(result)
            }
        }
        if (groupState.callId == group.callId) sendDelete()
        else switchToGroup(group) { switched -> switched.fold({ sendDelete() }, { onResult(Result.failure(it)) }) }
    }

    /**
     * Puts a remembered group back on the headset by replaying the frames it reported for it: the group info, then each
     * member-list sequence, waiting for the headset to acknowledge every one. [onResult] runs on the main thread.
     */
    fun switchToGroup(group: RememberedGroup, onResult: (Result<Unit>) -> Unit) {
        worker.execute {
            val result = runCatching {
                if (!connection.isConnected) throw IOException("Not connected")
                sendAndAwaitAck(CaipPackets.fromHex(group.groupInfoHex), if (usesCaip9) ACK_CAIP9 else 0xD5)
                group.memberFrames.forEach { sendAndAwaitAck(CaipPackets.fromHex(it), if (usesCaip9) ACK_CAIP9 else 0xD7) }
                log("Switched to group ${group.callId}")
            }
            result.exceptionOrNull()?.let { log("Switch failed: ${it.message}") }
            main.post { onResult(result) }
        }
    }

    private fun sendAndAwaitAck(packet: ByteArray, opcode: Int) {
        acks.clear()
        connection.send(packet)
        val deadline = System.currentTimeMillis() + ACK_TIMEOUT_MS
        while (true) {
            val left = deadline - System.currentTimeMillis()
            val acked = if (left > 0) acks.poll(left, TimeUnit.MILLISECONDS) else null
            if (acked == null) throw IOException("The headset did not acknowledge the group")
            if (acked == opcode) return
        }
    }

    /** Renames the headset itself. It answers with its new name, which [onData] adopts. [onResult] runs on the main thread. */
    fun renameHeadset(name: String, onResult: (Result<Unit>) -> Unit) {
        if (!supportsSettings) return onResult(Result.failure(IOException("Not supported for this headset")))
        send(CaipPackets.setFriendlyName(name)) { result ->
            result.onSuccess { send(CaipPackets.getFriendlyName) {} }
            onResult(result)
        }
    }

    /**
     * True when the headset already has a classic (A2DP or hands-free) link to this phone. A control link over that
     * adds nothing to the audio setup, and skips BLE. Must not run on the main thread.
     */
    private fun isClassicLinkUp(device: BluetoothDevice): Boolean {
        val up = java.util.concurrent.atomic.AtomicBoolean(false)
        val profiles = listOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET)
        val done = java.util.concurrent.CountDownLatch(profiles.size)
        profiles.forEach { profile ->
            val asked = adapter.getProfileProxy(this, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(p: Int, proxy: BluetoothProfile) {
                    if (proxy.connectedDevices.any { it.address == device.address }) up.set(true)
                    adapter.closeProfileProxy(p, proxy)
                    done.countDown()
                }

                override fun onServiceDisconnected(p: Int) = Unit
            }, profile)
            if (!asked) done.countDown()
        }
        done.await(2, TimeUnit.SECONDS)
        return up.get()
    }

    private fun restoreTarget() {
        val bonded = adapter.bondedDevices.orEmpty()
        // The saved headset need not be paired: BLE control only needs its address.
        val saved = CardoDevices.lastAddress(this)?.let { runCatching { adapter.getRemoteDevice(it) }.getOrNull() }
        val device = saved ?: bonded.filter { CardoDevices.isCardoAddress(it.address) }.singleOrNull()
        if (device != null) adoptTarget(device, CardoDevices.lastName(this).takeIf { saved != null } ?: device.name)
        else setStatus("No headset selected")
    }

    private fun adoptTarget(device: BluetoothDevice, name: String? = device.name) {
        target = device
        targetName = name ?: device.name
        learnModel(targetName)
        learnModel(device.name)
        CardoDevices.saveLast(this, device.address, targetName)
        setStatus(disconnectedStatus())
    }

    /** Same approach as Cardo Connect: ask the A2DP profile which devices are already connected. */
    private fun scanConnectedDevices() {
        adapter.getProfileProxy(this, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                proxy.connectedDevices.forEach { main.post { onDeviceSeen(it) } }
                adapter.closeProfileProxy(profile, proxy)
            }

            override fun onServiceDisconnected(profile: Int) = Unit
        }, BluetoothProfile.A2DP)
    }

    private fun onDeviceSeen(device: BluetoothDevice) {
        val current = target
        if (current == null || current.address != device.address) {
            // A different Cardo appeared; the most recently seen one wins.
            if (!CardoDevices.isCardoAddress(device.address)) return
            adoptTarget(device)
        }
        retryDelayMs = RETRY_MIN_MS
        autoConnect()
    }

    private fun onDeviceGone(device: BluetoothDevice) {
        if (device.address != target?.address) return
        connection.close()
        resetGroup()
        clearBattery()
        setStatus(disconnectedStatus())
        scheduleRetry()
        updateScan()
    }

    private fun onLinkClosed() {
        resetGroup()
        clearBattery()
        setStatus(disconnectedStatus())
        scheduleRetry()
        updateScan()
    }

    private fun onBondChanged(device: BluetoothDevice, state: Int) {
        if (device.address != target?.address) return
        when (state) {
            BluetoothDevice.BOND_BONDING -> {
                wasBonding = true
                setStatus("Confirm the pairing request on your phone")
            }
            BluetoothDevice.BOND_BONDED -> {
                wasBonding = false
                setStatus("Paired")
                retryDelayMs = RETRY_MIN_MS
                requestConnect()
            }
            BluetoothDevice.BOND_NONE -> if (wasBonding) {
                wasBonding = false
                pairingBlocked = true
                setStatus("Pairing was declined. Tap a button to try again.")
            }
        }
    }

    /** Scan for the headset's advertisements only while we have a headset and no link. */
    private fun updateScan() {
        val device = target
        // BOLD and SLIM headsets are not found by BLE advertisement; they reconnect when their classic link comes up.
        if (device == null || !autoReconnect || connection.isConnected || !canScan() || usesCaip9) {
            scanner.stop()
        } else {
            scanner.start(device.address)
        }
    }

    private fun canScan() =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED

    /** The headset is advertising, so it can accept a connection: connect now, but not more than once every few seconds. */
    private fun onHeadsetAdvertising() {
        val now = System.currentTimeMillis()
        if (now - lastAttemptMs < ADVERT_RETRY_GAP_MS) return
        main.post { autoConnect() }
    }

    /** Whether the service connects to the headset by itself when it shows up. Buttons still connect on demand. */
    val autoReconnect: Boolean get() = CardoDevices.autoReconnect(this)

    fun setAutoReconnect(enabled: Boolean) {
        CardoDevices.setAutoReconnect(this, enabled)
        if (enabled) {
            retryDelayMs = RETRY_MIN_MS
            autoConnect()
        } else {
            main.removeCallbacks(retryConnect)
            // Let go of the headset so another app (such as Cardo Connect) can use its connection.
            worker.execute {
                connection.close()
                resetGroup()
                clearBattery()
                setStatus(disconnectedStatus())
            }
        }
        updateScan()
    }

    private fun autoConnect() {
        if (autoReconnect) requestConnect()
    }

    /** Tries to connect now. On failure the presence scan (or, without scan permission, a backoff timer) triggers the next try. */
    private fun requestConnect() {
        val device = target ?: return
        if (pairingBlocked || connection.isConnected || !connecting.compareAndSet(false, true)) return
        lastAttemptMs = System.currentTimeMillis()
        worker.execute {
            try {
                setStatus("Connecting…")
                connectNow(device)
                retryDelayMs = RETRY_MIN_MS
                onConnected()
            } catch (e: PairingRequiredException) {
                // Android starts pairing by itself; onBondChanged reconnects once it completes.
                setStatus("Confirm the pairing request on your phone")
            } catch (e: IOException) {
                log("Connect failed: ${e.message}")
                setStatus(disconnectedStatus())
                scheduleRetry()
                main.post { updateScan() }
            } finally {
                connecting.set(false)
            }
        }
    }

    /**
     * Polling the radio with connection attempts drains the battery, so when the presence scan is running the next
     * attempt waits for the headset's advertisement. Timed retries are only the fallback when scanning is unavailable.
     */
    private fun scheduleRetry() {
        if (!autoReconnect || canScan() || usesCaip9) return
        val delay = retryDelayMs
        retryDelayMs = (retryDelayMs * 2).coerceAtMost(RETRY_MAX_MS)
        main.removeCallbacks(retryConnect)
        main.postDelayed(retryConnect, delay)
    }

    private fun onConnected() {
        resetGroup()
        setStatus("Connected (${connection.transportName})")
        updateScan()
        if (usesCaip9) return
        runCatching { connection.send(CaipPackets.getFriendlyName) }
        // The model comes from the serial number. Writes are one at a time, so wait for the name request to finish.
        main.postDelayed({
            worker.execute {
                runCatching { connection.send(CaipPackets.getSerialNumber) }.onFailure { log("Serial request failed: ${it.message}") }
            }
        }, 1500)
    }

    private fun onData(bytes: ByteArray) {
        // Empty parameter updates (40 00) carry nothing; ignore them so a burst cannot flood the log.
        if (bytes.size % 2 == 0 && bytes.indices.all { bytes[it].toInt() == if (it % 2 == 0) 0x40 else 0 }) return
        log("← ${CaipPackets.hex(bytes)}")
        if (usesCaip9) return onDataCaip9(bytes)
        CaipDecoder.serialNumber(bytes)?.let { serial ->
            val address = target?.address
            val model = CardoModel.fromSerial(serial)
            if (address != null && model != null && CardoDevices.model(this, address) != model) {
                CardoDevices.saveModel(this, address, model)
                log("Model: $model")
                refreshNotification()
                main.post { listeners.forEach { it.onGroup(groupState) } }
            }
        }
        CaipDecoder.acknowledgedOpcodes(bytes).forEach { acks.offer(it) }
        CaipDecoder.configRecords(bytes).forEach { configReplies.offer(it) }
        CaipDecoder.battery(bytes)?.let(::onBatteryReport)
        CaipDecoder.micMuted(bytes)?.let { setMute(mic = it) }
        CaipDecoder.mediaSource(bytes)?.let(::onMediaSource)
        // The headset sends the next member-list sequence only after the previous one is acknowledged.
        val sequences = CaipDecoder.memberListSequences(bytes)
        if (sequences.isNotEmpty()) worker.execute {
            sequences.forEach { runCatching { connection.send(CaipPackets.acknowledgeSequence(0xD7, it)) } }
        }
        applyGroupState(CaipDecoder.decodeAll(groupState, bytes))
    }

    /** What the headset is playing (Edge only). With "keep phone media" on, a switch to the radio is undone at once. */
    @Volatile var mediaSource: MediaSource? = null
        private set
    private var revertAttempts = 0
    @Volatile private var revertInFlight = false
    /** The headset was playing phone music before it went to the radio, so music is resumed once it is back. */
    private var resumeMusic = false
    private var wasPlayingMusic = false
    private var lastRevertMs = 0L

    private fun onMediaSource(source: MediaSource) {
        if (source != mediaSource) log("Source: ${if (source.isRadio) "radio" else if (source.state == 4) "phone media" else "idle"} (state ${source.state})")
        mediaSource = source
        main.post {
            if (!source.isRadio) {
                main.removeCallbacks(revertRunnable)
                revertAttempts = 0
                if (source.state == 4) wasPlayingMusic = true
                if (resumeMusic && source.state == 1) {
                    resumeMusic = false
                    log("Back on phone media: resuming music")
                    // The phone's own "play" key: it only plays, and does not depend on the headset passing it on.
                    val audio = getSystemService(android.media.AudioManager::class.java)
                    audio.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_PLAY))
                    audio.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_MEDIA_PLAY))
                }
            } else if (CardoDevices.keepPhoneMedia(this)) {
                // A radio that has been left alone for a while gets a fresh set of attempts.
                if (System.currentTimeMillis() - lastRevertMs > REVERT_RESET_MS) revertAttempts = 0
                scheduleRevert()
            }
        }
    }

    private val revertRunnable = Runnable { revertNow() }

    /** Acts as soon as the gap since the last attempt allows, so a radio frame that arrives early is not forgotten. */
    private fun scheduleRevert() {
        main.removeCallbacks(revertRunnable)
        val wait = (lastRevertMs + REVERT_GAP_MS - System.currentTimeMillis()).coerceAtLeast(0)
        main.postDelayed(revertRunnable, wait)
    }

    /** Radio off twice, then the media/radio toggle once; each only while the headset still reports the radio. */
    private fun revertNow() {
        if (mediaSource?.isRadio != true || !connection.isConnected || !CardoDevices.keepPhoneMedia(this)) return
        // The previous command may still be queued behind other writes (just after connecting); do not stack another.
        if (revertInFlight) {
            main.postDelayed(revertRunnable, REVERT_GAP_MS)
            return
        }
        if (revertAttempts >= MAX_REVERTS) {
            log("Still on the radio after $MAX_REVERTS attempts; giving up for now")
            return
        }
        revertAttempts++
        lastRevertMs = System.currentTimeMillis()
        if (revertAttempts == 1) {
            // Back on phone media means the music: press play whether or not it was seen playing before.
            resumeMusic = true
            wasPlayingMusic = false
            alerts.speak(getString(R.string.say_back_to_phone))
        }
        val packet = if (revertAttempts < MAX_REVERTS) CaipPackets.radioOff else CaipPackets.mediaRadioToggle
        log("Radio selected: switching back to phone media (attempt $revertAttempts of $MAX_REVERTS)")
        revertInFlight = true
        worker.execute {
            runCatching { connection.send(packet) }.onFailure { log("Switch back failed: ${it.message}") }
            revertInFlight = false
        }
        // Look again once the headset has had time to answer.
        main.postDelayed(revertRunnable, REVERT_GAP_MS)
    }

    private fun onBatteryReport(report: Battery) {
        batteryTracker.onReport(System.currentTimeMillis(), report)?.let { reading ->
            if (reading != battery) {
                battery = reading
                refreshNotification()
                main.post { listeners.forEach { it.onBattery(reading) } }
            }
        }
    }

    /** CAIP9 (PACKTALK BOLD and SLIM): decode into the same group state and battery the Edge produces. */
    private fun onDataCaip9(bytes: ByteArray) {
        val update = caip9.onBytes(bytes, groupState)
        update.log.forEach(::log)
        if (update.groupWriteAck) acks.offer(ACK_CAIP9)
        update.battery?.let(::onBatteryReport)
        val address = target?.address
        val model = Caip9Models.fromHsType(update.hsType)
        if (address != null && model != null && CardoDevices.model(this, address) != model) {
            CardoDevices.saveModel(this, address, model)
            log("Model: $model")
        }
        if (update.requests.isNotEmpty()) worker.execute {
            update.requests.forEach { runCatching { connection.send(it) } }
        }
        applyGroupState(update.state)
    }

    private fun applyGroupState(next: GroupState) {
        if (next != groupState) {
            val before = groupState
            // The member-info frame can still carry the factory name after a rename, which identifies the model.
            target?.let { next.names[it.address]?.let(::learnModel) }
            val name = next.friendlyName
            if (name != null && name != before.friendlyName) adoptHeadsetName(name)
            groupState = next
            applyGroupNames(next)
            if (next.isComplete && (!before.isComplete || next.groupInfoHex != before.groupInfoHex ||
                    next.memberFrames != before.memberFrames || next.names != before.names)) {
                GroupStore.fromState(next)?.let {
                    GroupStore.remember(this, it)
                    log("Remembered group ${it.callId} (${it.size} riders)")
                }
            }
            if (next.names != before.names) CardoDevices.saveMemberNames(this, next.names)
            log("Group: ${next.role}, node ${next.nodeId}, size ${next.groupSize}, members ${next.members.size}, names ${next.names}")
            refreshNotification()
            main.post { listeners.forEach { it.onGroup(next) } }
        }
    }

    /** The headset reported its own name (or was renamed): remember it as the display name. */
    /** A member's name from an earlier session, if the headset ever reported it. */
    fun groupName(callId: String): String? = CardoDevices.groupName(this, callId)

    fun setGroupName(callId: String, name: String) {
        CardoDevices.saveGroupName(this, callId, name)
        refreshNotification()
    }

    fun customMemberName(address: String): String? = CardoDevices.customMemberName(this, address)

    fun setCustomMemberName(address: String, name: String) = CardoDevices.saveCustomMemberName(this, address, name)

    fun cachedMemberName(address: String): String? = CardoDevices.memberName(this, address)

    private fun adoptHeadsetName(name: String) {
        log("Headset name: $name")
        targetName = name
        learnModel(name)
        target?.let { CardoDevices.saveLast(this, it.address, name) }
    }

    private fun clearBattery() {
        batteryTracker.reset()
        battery = null
        refreshNotification()
        main.post { listeners.forEach { it.onBattery(null) } }
    }

    fun settingsBackups(): List<SettingsBackup> = SettingsBackups.load(this)

    /** Reads each configuration block from the headset and stores a copy on the phone. [onResult] runs on the main thread. */
    fun backUpSettings(onResult: (Result<SettingsBackup>) -> Unit) {
        if (!supportsSettings) return onResult(Result.failure(IOException("Not supported for this headset")))
        worker.execute {
            val result = runCatching {
                if (!connection.isConnected) throw IOException("Not connected")
                val params = linkedMapOf<Int, String>()
                (SettingsBackups.RESTORABLE_TYPES + SettingsBackups.INFO_TYPES).forEach { type ->
                    readConfig(type)?.let { params[type] = CaipPackets.hex(it).replace(" ", "") }
                }
                if (0 !in params) throw IOException("The headset did not report its settings")
                val address = target?.address ?: throw IOException("No headset selected")
                SettingsBackup(System.currentTimeMillis(), targetName, model, address, params).also {
                    SettingsBackups.add(this, it)
                    log("Backed up ${params.size} settings blocks: ${params.keys.joinToString { k -> "%02X".format(k) }}")
                }
            }
            result.exceptionOrNull()?.let { log("Backup failed: ${it.message}") }
            main.post { onResult(result) }
        }
    }

    /** Writes a backup's blocks back to the headset, one at a time, checking the headset reports each one afterwards. */
    fun restoreSettings(backup: SettingsBackup, onResult: (Result<Int>) -> Unit) {
        if (!supportsSettings) return onResult(Result.failure(IOException("Not supported for this headset")))
        worker.execute {
            val result = runCatching {
                if (!connection.isConnected) throw IOException("Not connected")
                var written = 0
                SettingsBackups.RESTORABLE_TYPES.forEach { type ->
                    val hex = backup.params[type] ?: return@forEach
                    val payload = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
                    configReplies.clear()
                    connection.send(CaipPackets.setParam(type, payload))
                    val echoed = readConfig(type)
                    if (echoed == null || !echoed.contentEquals(payload)) throw IOException("The headset did not accept setting %02X".format(type))
                    written++
                }
                log("Restored $written settings blocks")
                written
            }
            result.exceptionOrNull()?.let { log("Restore failed: ${it.message}") }
            main.post { onResult(result) }
        }
    }

    /** Asks for one configuration block and waits for the headset's report of it; null if it does not exist. */
    private fun readConfig(type: Int): ByteArray? {
        configReplies.clear()
        connection.send(CaipPackets.getParam(type))
        val deadline = System.currentTimeMillis() + CONFIG_TIMEOUT_MS
        while (true) {
            val left = deadline - System.currentTimeMillis()
            val record = if (left > 0) configReplies.poll(left, TimeUnit.MILLISECONDS) else null
            if (record == null) return null
            if (record.type == type) return record.payload
        }
    }

    private fun resetGroup() {
        caip9.reset()
        main.removeCallbacks(pairingTimeout)
        setMute(mic = false, group = false, announce = false)
        mediaSource = null
        revertAttempts = 0
        resumeMusic = false
        wasPlayingMusic = false
        groupState = GroupState()
        refreshNotification()
        main.post { listeners.forEach { it.onGroup(GroupState()) } }
    }

    private fun log(line: String) {
        Log.d(TAG, line)
        main.post {
            logLines.addLast(line)
            while (logLines.size > MAX_LOG_LINES) logLines.removeFirst()
            listeners.forEach { it.onLog(line) }
        }
    }

    /** The status while there is no link: whether the app is waiting for the headset or has been told not to. */
    private fun disconnectedStatus(): String = when {
        !autoReconnect -> "Auto connect off"
        target != null -> "Waiting for ${targetName ?: target?.address}"
        else -> "Not connected"
    }

    private fun setStatus(text: String) {
        status = text
        refreshNotification()
        main.post { listeners.forEach { it.onStatus(text) } }
    }

    /**
     * Shows the notification only while the headset is connected: it is the foreground-service notification, so it is
     * removed (and the service drops to background) when the link is down. If Android refuses to promote the service
     * again from the background, the same notification is posted as an ordinary ongoing one.
     */
    private fun refreshNotification() {
        main.post {
            val manager = getSystemService(NotificationManager::class.java)
            if (connection.isConnected) {
                runCatching {
                    ServiceCompat.startForeground(
                        this, NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
                    )
                }.onFailure {
                    // Android 12+ refuses to make a background service a foreground one again (for example when the headset
                    // reconnects while the app is closed). Show the same notification as an ordinary ongoing one instead.
                    log("Foreground promotion refused (${it.message}); posting a normal notification")
                    runCatching { manager.notify(NOTIFICATION_ID, buildNotification()) }
                }
            } else {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                manager.cancel(NOTIFICATION_ID)
            }
        }
    }

    /** What the status line and notification say about the group: its name if it has one, otherwise the role. */
    fun groupLabel(state: GroupState = groupState): String? {
        state.callId?.let { id -> groupName(id)?.let { return it } }
        val size = state.groupSize?.takeIf { it > 1 }?.let { " of $it" }.orEmpty()
        return when (state.role) {
            GroupRole.MASTER -> getString(R.string.role_leader) + size
            GroupRole.MEMBER -> getString(R.string.role_member) + size
            GroupRole.IDLE -> getString(R.string.role_none)
            GroupRole.UNKNOWN -> null
        }
    }

    /** The group line of the notification: "Group: Sunday ride · leader", or "Not in a group". */
    private fun notificationGroupLine(): String {
        val state = groupState
        val id = state.callId
        val role = when (state.role) {
            GroupRole.MASTER -> getString(R.string.role_leader).lowercase()
            GroupRole.MEMBER -> getString(R.string.role_member).lowercase()
            else -> null
        }
        if (role == null && id == null) return getString(R.string.role_none)
        val name = id?.let { groupName(it) }
        val size = state.groupSize?.takeIf { it > 1 }?.let { getString(R.string.notification_riders, it) }
        return getString(R.string.notification_group, listOfNotNull(name, role, size).joinToString(" · "))
    }

    private fun notificationBattery(): String? =
        battery?.let { getString(if (it.charging) R.string.battery_charging else R.string.battery_level, it.percent) }

    /** One line: the group and the battery. */
    private fun notificationText(): String = listOfNotNull(notificationGroupLine(), notificationBattery()).joinToString(" · ")

    /** The expanded notification: the group, then the connection mode and battery. */
    private fun notificationDetail(): String =
        notificationGroupLine() + "\n" + listOfNotNull(status, notificationBattery()).joinToString(" · ")

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle(headsetTitle ?: getString(R.string.app_name))
            .setContentText(notificationText())
            .setStyle(NotificationCompat.BigTextStyle().bigText(notificationDetail()))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        val mic = PendingIntent.getService(
            this, 2, Intent(this, CardoService::class.java).setAction(ACTION_TOGGLE_MIC), PendingIntent.FLAG_IMMUTABLE,
        )
        val groupMute = PendingIntent.getService(
            this, 3, Intent(this, CardoService::class.java).setAction(ACTION_TOGGLE_GROUP_MUTE), PendingIntent.FLAG_IMMUTABLE,
        )
        if (supportsMicMute) {
            builder.addAction(0, getString(if (micMuted) R.string.notification_unmute_mic else R.string.notification_mute_mic), mic)
        }
        builder.addAction(0, getString(if (groupMuted) R.string.notification_unmute_group else R.string.notification_mute_group), groupMute)
        update?.let {
            val install = PendingIntent.getActivity(
                this, 1, Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_UPDATE, true),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            builder.setSubText(getString(R.string.notification_update, it.version))
                .addAction(0, getString(R.string.update_action), install)
        }
        return builder.build()
    }

    companion object {
        private const val TAG = "CardoGroups"
        private const val CHANNEL_ID = "headset"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_TOGGLE_MIC = "com.a42r.cardogroups.TOGGLE_MIC"
        private const val ACTION_TOGGLE_GROUP_MUTE = "com.a42r.cardogroups.TOGGLE_GROUP_MUTE"
        private const val MAX_LOG_LINES = 200
        private const val ACK_TIMEOUT_MS = 3_000L
        private const val CHIME_INTERVAL_MS = 30_000L
        private const val UPDATE_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
        private const val REVERT_GAP_MS = 2_500L
        private const val REVERT_RESET_MS = 30_000L
        private const val MAX_REVERTS = 3
        /** Stands in for the opcode of a CAIP9 group-write acknowledgement in the [acks] queue. */
        private const val ACK_CAIP9 = 0x1A5
        const val PAIRING_TIMEOUT_MS = 180_000L
        private const val CONFIG_TIMEOUT_MS = 2_000L
        private const val ADVERT_RETRY_GAP_MS = 5_000L
        private const val RETRY_MIN_MS = 3_000L
        private const val RETRY_MAX_MS = 30_000L

        /** The live service, or null when the system has stopped it. */
        @Volatile var running: CardoService? = null
            private set

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, CardoService::class.java))
        }
    }
}
