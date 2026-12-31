package com.a42r.cardogroups

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.view.KeyEvent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.widget.LinearLayout
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.a42r.cardogroups.databinding.ActivityMainBinding
import com.a42r.cardogroups.databinding.PopupMenuBinding

@SuppressLint("MissingPermission")
class MainActivity : AppCompatActivity(), CardoService.Listener {
    private lateinit var binding: ActivityMainBinding
    private var service: CardoService? = null
    private var chooserShown = false
    private var statusText = ""
    private var group = GroupState()
    private var pairingDialog: AlertDialog? = null

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val s = (binder as CardoService.LocalBinder).service
            service = s
            s.addListener(this@MainActivity)
            group = s.groupState
            onBattery(s.battery)
            onStatus(s.status)
            refreshHeadsetName()
            if (s.target == null && !chooserShown) showHeadsetChooser()
            consumeUpdateRequest()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
        }
    }

    private val permissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (hasBluetoothPermission()) startAndBind() else onStatus(getString(R.string.permission_needed))
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        // Edge-to-edge (targetSdk 36): keep the 16dp layout padding and add the system bar insets on top.
        val basePadding = binding.root.paddingLeft
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(basePadding + bars.left, basePadding + bars.top, basePadding + bars.right, basePadding + bars.bottom)
            insets
        }

        binding.startGroup.setOnClickListener { command(GroupCommand.START, "Group started: ask riders to tap Join") }
        binding.addRiders.setOnClickListener { command(GroupCommand.ADD_RIDERS, "Adding riders: ask them to tap Join") }
        binding.joinGroup.setOnClickListener { command(GroupCommand.JOIN, "Joining: waiting for the group leader") }
        binding.switchGroup.setOnClickListener { showGroupPicker() }
        binding.mediaPrevious.setOnClickListener { mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
        binding.mediaPlayPause.setOnClickListener {
            val playing = getSystemService(AudioManager::class.java).isMusicActive
            mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            // Show the result at once; Android reports a stopped stream a moment late, so look again shortly.
            showPlayback(!playing)
            optimisticUntilMs = System.currentTimeMillis() + 3_000
            renderPlaybackSoon()
        }
        binding.mediaPlayPause.setOnLongClickListener { openMediaApp(); true }
        binding.mediaNext.setOnClickListener { mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) }
        // With auto reconnect off nothing connects by itself: tapping the status line connects once.
        binding.status.setOnClickListener {
            if (service?.isLinkConnected == false) service?.connectOnDemand()
        }
        binding.micMute.setOnClickListener {
            val s = service ?: return@setOnClickListener
            s.setMicMuted(!s.micMuted) { renderMute() }
        }
        binding.groupMute.setOnClickListener {
            val s = service ?: return@setOnClickListener
            s.setGroupMuted(!s.groupMuted) { renderMute() }
        }
        binding.menu.setOnClickListener { showMenu(it) }

        if (hasBluetoothPermission()) startAndBind() else permissionRequest.launch(requestedPermissions())
    }

    override fun onResume() {
        super.onResume()
        refreshHeadsetName()
        binding.mediaRow.visibility = if (CardoDevices.showMediaControls(this)) View.VISIBLE else View.GONE
        renderPlayback()
        getSystemService(AudioManager::class.java).registerAudioPlaybackCallback(playbackCallback, null)
    }

    override fun onPause() {
        watchController(null)
        getSystemService(AudioManager::class.java).unregisterAudioPlaybackCallback(playbackCallback)
        super.onPause()
    }

    override fun onDestroy() {
        pairingDialog?.dismiss()
        pairingDialog = null
        service?.removeListener(this)
        if (service != null) unbindService(serviceConnection)
        service = null
        super.onDestroy()
    }

    override fun onStatus(status: String) {
        statusText = status
        renderStatus()
    }

    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
            renderPlayback()
            renderPlaybackSoon()
        }
    }

    private val playbackRender = Runnable { renderPlayback() }

    /** isMusicActive keeps reporting a stream as active for a short time after it stops, so re-read it a few times. */
    private fun renderPlaybackSoon() {
        binding.root.removeCallbacks(playbackRender)
        for (delay in longArrayOf(400, 1200, 2500, 3200)) binding.root.postDelayed(playbackRender, delay)
    }

    /** The play/pause button shows what it will do: pause while music is playing, play otherwise. */
    /** After the user presses play/pause the icon shows the expected result until Android's slow report catches up. */
    private var optimisticUntilMs = 0L

    private fun renderPlayback() {
        if (System.currentTimeMillis() < optimisticUntilMs) return
        val controller = ActiveMedia.current(this)
        watchController(controller)
        showPlayback(
            if (controller?.playbackState != null) ActiveMedia.isPlaying(controller)
            else getSystemService(AudioManager::class.java).isMusicActive,
        )
    }

    private var watched: android.media.session.MediaController? = null
    private val controllerCallback = object : android.media.session.MediaController.Callback() {
        override fun onPlaybackStateChanged(state: android.media.session.PlaybackState?) {
            optimisticUntilMs = 0
            renderPlayback()
        }
    }

    /** With Notification access, follow the playing app's own state; it is reported at once, unlike the audio stream. */
    private fun watchController(controller: android.media.session.MediaController?) {
        if (controller?.sessionToken == watched?.sessionToken) return
        watched?.unregisterCallback(controllerCallback)
        watched = controller
        controller?.registerCallback(controllerCallback)
    }

    private fun showPlayback(playing: Boolean) {
        binding.mediaPlayPause.setIconResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        binding.mediaPlayPause.contentDescription = getString(if (playing) R.string.media_pause else R.string.media_play)
    }

    /**
     * Long press on play/pause: open the app that is playing. That needs Notification access (see [ActiveMedia]); without
     * it, offer to grant it, or fall back to the phone's default music app.
     */
    private fun openMediaApp() {
        if (!ActiveMedia.hasAccess(this)) {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.media_access_title)
                .setMessage(R.string.media_access_message)
                .setPositiveButton(R.string.media_access_allow) { _, _ ->
                    startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
                .setNeutralButton(R.string.media_access_default) { _, _ -> openDefaultMusicApp() }
                .setNegativeButton(R.string.cancel, null)
                .show()
            return
        }
        val controller = ActiveMedia.current(this)
        // The app's launcher entry is the dependable way; its session activity is a PendingIntent that Android may
        // refuse to start for us, silently.
        val launch = controller?.let { packageManager.getLaunchIntentForPackage(it.packageName) }
        val opened = launch != null && runCatching { startActivity(launch) }.isSuccess ||
            controller?.sessionActivity?.let { runCatching { it.send() }.isSuccess } == true
        if (!opened) openDefaultMusicApp()
    }

    private fun openDefaultMusicApp() {
        val intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_media_app, Toast.LENGTH_SHORT).show()
        }
    }

    /** Sends a media key to whatever the phone is playing, as a headset button would. */
    private fun mediaKey(code: Int) {
        val audio = getSystemService(AudioManager::class.java)
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    override fun onMute() = renderMute()

    /** The mute buttons show what pressing them would do: a crossed icon while muted, plain while live. */
    private fun renderMute() {
        val s = service
        val connected = s?.isLinkConnected == true
        val micMuted = s?.micMuted == true
        val groupMuted = s?.groupMuted == true
        binding.micMute.isEnabled = connected && s?.supportsMicMute == true
        binding.groupMute.isEnabled = connected
        binding.micMute.setIconResource(if (micMuted) R.drawable.ic_mic_off else R.drawable.ic_mic)
        binding.micMute.contentDescription = getString(if (micMuted) R.string.unmute_mic else R.string.mute_mic)
        binding.groupMute.setIconResource(if (groupMuted) R.drawable.ic_volume_off else R.drawable.ic_volume_up)
        binding.groupMute.contentDescription = getString(if (groupMuted) R.string.unmute_group else R.string.mute_group)
    }

    override fun onBattery(battery: Battery?) {
        binding.battery.visibility = if (battery == null) View.GONE else View.VISIBLE
        battery ?: return
        binding.battery.text = getString(if (battery.charging) R.string.battery_charging else R.string.battery_level, battery.percent)
    }

    override fun onGroup(state: GroupState) {
        group = state
        refreshHeadsetName()
        renderStatus()
    }

    /** The headset's group role is shown on the connection status line once it has reported one. */
    private fun renderStatus() {
        val role = service?.groupLabel(group)
        val connected = service?.isLinkConnected == true
        refreshHeadsetName()
        binding.status.text = if (role != null && statusText.startsWith("Connected")) "$statusText · $role" else statusText
        // While the headset is pairing nothing else may be started. Outside pairing, only a group leader can add
        // riders; the service resets the role to unknown when the link drops.
        val idle = !group.isPairing
        binding.startGroup.isEnabled = idle && connected
        binding.joinGroup.isEnabled = idle && connected
        binding.switchGroup.isEnabled = idle && connected
        renderMute()
        binding.addRiders.isEnabled = idle && connected && group.groupRole == GroupRole.MASTER
        renderPairing()
        renderMembers()
    }

    /** Lists the group's members under the buttons, with names where the headset has reported them. */
    private fun renderMembers() {
        val s = service
        val roster = if (s != null && s.isLinkConnected) {
            GroupRoster.build(group, s.target?.address, s.targetName, s::customMemberName, s::cachedMemberName)
        } else {
            Roster(emptyList(), 0)
        }
        val show = roster.rows.isNotEmpty() || roster.unreported > 0
        binding.membersTitle.visibility = if (show) View.VISIBLE else View.GONE
        binding.membersScroll.visibility = if (show) View.VISIBLE else View.GONE
        binding.members.removeAllViews()
        if (!show) return
        val count = group.groupSize ?: roster.rows.size
        val groupName = group.callId?.let { s?.groupName(it) }
        binding.membersTitle.text = if (groupName != null) "$groupName ($count)" else getString(R.string.members_title, count)
        // Tap the heading to name or rename this group.
        binding.membersTitle.setOnClickListener { group.callId?.let(::askGroupName) }
        roster.rows.forEach { binding.members.addView(memberRow(it)) }
        if (roster.unreported > 0) {
            binding.members.addView(TextView(this).apply {
                text = getString(R.string.members_unreported, roster.unreported)
                setPadding(0, 12, 0, 12)
            })
        }
    }

    private fun memberRow(row: RosterRow): View {
        val tags = listOfNotNull(
            getString(R.string.member_you).takeIf { row.isYou },
            getString(R.string.member_leader).takeIf { row.isLeader },
        )
        val known = row.name != null
        val title = (row.name ?: getString(R.string.member_unnamed)) + if (tags.isEmpty()) "" else "  ·  ${tags.joinToString(", ")}"
        return TextView(this).apply {
            text = title
            setPadding(0, 16, 0, 16)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
            // Unknown riders are greyed out; tap one to give them a name, which is kept against their address.
            if (!known) alpha = 0.5f
            if (!row.isYou) setOnClickListener { askMemberName(row) }
        }
    }

    private fun askMemberName(row: RosterRow) {
        val s = service ?: return
        val input = android.widget.EditText(this).apply {
            setText(row.name.orEmpty())
            setSelection(text.length)
            hint = getString(R.string.member_name_hint)
            filters = arrayOf(android.text.InputFilter.LengthFilter(30))
            setSingleLine()
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.member_name_title)
            .setView(input, 48, 16, 48, 0)
            .setPositiveButton(R.string.save) { _, _ ->
                s.setCustomMemberName(row.address, input.text.toString())
                renderMembers()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** A modal explains what the headset is doing while it pairs, and goes away when the headset reports idle. */
    private fun renderPairing() {
        if (!group.isPairing) {
            pairingDialog?.let {
                it.dismiss()
                pairingDialog = null
                Toast.makeText(this, R.string.pairing_finished, Toast.LENGTH_SHORT).show()
            }
            return
        }
        val leader = group.pairingRole == GroupRole.MASTER
        val message = getString(
            when {
                leader && group.pairingEvent == PairingEvent.NEW_MEMBER -> R.string.pairing_leader_joined
                leader -> R.string.pairing_leader_waiting
                group.pairingEvent == PairingEvent.NEW_MEMBER -> R.string.pairing_member_joined
                group.pairingEvent == PairingEvent.REJECTED -> R.string.pairing_member_rejected
                group.pairingEvent == PairingEvent.FULL -> R.string.pairing_member_full
                else -> R.string.pairing_member_trying
            },
        )
        val dialog = pairingDialog
        if (dialog != null) {
            dialog.setMessage(message)
            return
        }
        pairingDialog = AlertDialog.Builder(this)
            .setTitle(if (leader) R.string.pairing_leader_title else R.string.pairing_member_title)
            .setMessage(message)
            .setCancelable(false)
            .setNegativeButton(R.string.stop_pairing) { _, _ -> command(GroupCommand.CANCEL, "Stopped") }
            .create()
            .also { it.show() }
    }

    override fun onLog(line: String) = Unit

    private fun requestedPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT)
        }

    private fun hasBluetoothPermission() =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private fun startAndBind() {
        CardoService.start(this)
        bindService(Intent(this, CardoService::class.java), serviceConnection, Context.BIND_AUTO_CREATE)
    }

    /** Downloads the release APK and opens the system installer. */
    private fun startUpdate(info: UpdateInfo) {
        if (!Updates.ensureInstallAllowed(this)) {
            Toast.makeText(this, R.string.update_allow, Toast.LENGTH_LONG).show()
            return
        }
        val dialog = AlertDialog.Builder(this)
            .setMessage(getString(R.string.update_downloading, info.version))
            .setCancelable(false)
            .show()
        Thread {
            val file = runCatching { Updates.download(applicationContext, info) }.getOrNull()
            runOnUiThread {
                dialog.dismiss()
                if (isDestroyed) return@runOnUiThread
                if (file != null) Updates.install(this, file) else Toast.makeText(this, R.string.update_failed, Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    override fun onUpdate(update: UpdateInfo?) {}

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeUpdateRequest()
    }

    /** The notification's Update action opens the app with this extra; start the update once the service is bound. */
    private fun consumeUpdateRequest() {
        if (!intent.getBooleanExtra(EXTRA_UPDATE, false)) return
        val update = service?.update ?: return
        intent.removeExtra(EXTRA_UPDATE)
        startUpdate(update)
    }

    /** The hamburger menu. A popup window rather than a PopupMenu, so Auto reconnect can be a switch. */
    private fun showMenu(anchor: View) {
        val menu = PopupMenuBinding.inflate(layoutInflater)
        val popup = PopupWindow(menu.root, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true)
        popup.elevation = 16f
        menu.autoSwitch.isChecked = service?.autoReconnect ?: true
        menu.autoSwitch.setOnCheckedChangeListener { _, checked -> service?.setAutoReconnect(checked) }
        menu.menuAuto.setOnClickListener { menu.autoSwitch.toggle() }
        fun item(view: View, action: () -> Unit) = view.setOnClickListener {
            popup.dismiss()
            action()
        }
        item(menu.menuChange) { showHeadsetChooser() }
        item(menu.menuSettings) { startActivity(Intent(this, SettingsActivity::class.java)) }
        item(menu.menuHelp) { showHelp() }
        service?.update?.let { u ->
            menu.menuUpdate.text = getString(R.string.menu_update, u.version)
            menu.menuUpdate.visibility = View.VISIBLE
            item(menu.menuUpdate) { startUpdate(u) }
        }
        item(menu.menuAbout) { startActivity(Intent(this, AboutActivity::class.java)) }
        popup.showAsDropDown(anchor)
    }

    /** Lists the groups this headset has been in. Tap one to switch to it; press and hold to forget it. */
    private fun showGroupPicker() {
        val s = service ?: return
        val groups = s.rememberedGroups()
        if (groups.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle(R.string.switch_title)
                .setMessage(R.string.switch_none)
                .setPositiveButton(android.R.string.ok, null)
                .show()
            return
        }
        val labels = groups.map { g ->
            val leader = s.customMemberName(g.creatorAddress) ?: g.names[g.creatorAddress] ?: s.cachedMemberName(g.creatorAddress)
                ?: getString(R.string.member_unnamed).lowercase()
            val seen = android.text.format.DateUtils.getRelativeTimeSpanString(g.lastSeenMs)
            val current = if (g.callId == group.callId) " · ${getString(R.string.switch_current)}" else ""
            val label = getString(R.string.group_label, g.size, leader)
            val name = s.groupName(g.callId)
            if (name != null) "$name\n$label · $seen$current" else "$label\n$seen$current"
        }
        lateinit var dialog: AlertDialog
        dialog = AlertDialog.Builder(this)
            .setTitle(R.string.switch_title)
            .setItems(labels.toTypedArray()) { _, which ->
                if (groups[which].callId != group.callId) confirmSwitch(groups[which])
            }
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.show()
        dialog.listView.setOnItemLongClickListener { _, _, which, _ ->
            dialog.dismiss()
            val picked = groups[which]
            AlertDialog.Builder(this)
                .setItems(arrayOf(getString(R.string.group_rename), getString(R.string.switch_forget))) { _, action ->
                    if (action == 0) askGroupName(picked.callId) else confirmForget(picked)
                }
                .show()
            true
        }
    }

    private fun confirmForget(group: RememberedGroup) {
        AlertDialog.Builder(this)
            .setTitle(R.string.switch_forget)
            .setMessage(R.string.switch_forget_message)
            .setPositiveButton(R.string.switch_forget) { _, _ -> service?.forgetGroup(group.callId) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Names a group. The name is kept on the phone against the group's id; blank removes it. */
    private fun askGroupName(callId: String) {
        val s = service ?: return
        val input = android.widget.EditText(this).apply {
            setText(s.groupName(callId).orEmpty())
            setSelection(text.length)
            hint = getString(R.string.group_name_hint)
            filters = arrayOf(android.text.InputFilter.LengthFilter(30))
            setSingleLine()
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.group_name_title)
            .setView(input, 48, 16, 48, 0)
            .setPositiveButton(R.string.save) { _, _ ->
                s.setGroupName(callId, input.text.toString())
                renderStatus()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmSwitch(target: RememberedGroup) {
        AlertDialog.Builder(this)
            .setTitle(R.string.switch_confirm_title)
            .setMessage(R.string.switch_confirm_message)
            .setPositiveButton(R.string.switch_action) { _, _ ->
                service?.switchToGroup(target) { result ->
                    onStatus(result.fold({ getString(R.string.switched) }, { "Switch failed: ${it.message}" }))
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showHelp() {
        AlertDialog.Builder(this)
            .setTitle(R.string.help_title)
            .setMessage(getText(R.string.help_text))
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun refreshHeadsetName() {
        binding.headsetName.text = service?.headsetTitle ?: getString(R.string.no_headset_selected)
    }

    /**
     * Offers headsets found advertising over BLE (paired or not) plus every paired device, Cardo-looking ones first,
     * so a new model is never stuck and the headset does not need to be paired to this phone beforehand.
     */
    private fun showHeadsetChooser() {
        chooserShown = true
        val adapter = getSystemService(BluetoothManager::class.java).adapter
        if (adapter == null) {
            onStatus(getString(R.string.no_headsets))
            return
        }
        onStatus(getString(R.string.looking_for_headsets))
        CardoDiscovery(adapter).scan(DISCOVERY_MS) { found ->
            renderStatus()
            presentChooser(found, adapter.bondedDevices.orEmpty())
        }
    }

    private fun presentChooser(found: List<CardoDiscovery.Found>, bonded: Set<BluetoothDevice>) {
        data class Choice(val device: BluetoothDevice, val name: String?, val paired: Boolean)
        val choices = (found.map { Choice(it.device, it.name ?: it.device.name, it.device.bondState == BluetoothDevice.BOND_BONDED) } +
            bonded.map { Choice(it, it.name, true) })
            .distinctBy { it.device.address }
            .sortedWith(compareBy({ !CardoDevices.isCardoAddress(it.device.address) }, { it.name.orEmpty() }))
        if (choices.isEmpty()) {
            onStatus(getString(R.string.no_headsets))
            return
        }
        val labels = choices.map { c ->
            val base = c.name?.takeIf { it.isNotEmpty() } ?: c.device.address
            val tags = listOfNotNull("Cardo".takeIf { CardoDevices.isCardoAddress(c.device.address) }, "not paired".takeIf { !c.paired })
            if (tags.isEmpty()) base else "$base  (${tags.joinToString(", ")})"
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.choose_headset)
            .setItems(labels.toTypedArray()) { _, which ->
                service?.chooseTarget(choices[which].device, choices[which].name)
                refreshHeadsetName()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun command(command: GroupCommand, successStatus: String) {
        val s = service ?: return
        s.groupCommand(command) { result ->
            onStatus(result.fold({ successStatus }, { "Not connected" }))
        }
    }

    companion object {
        const val EXTRA_UPDATE = "update"
        private const val DISCOVERY_MS = 6_000L
    }
}