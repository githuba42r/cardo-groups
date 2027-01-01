package com.a42r.cardogroups

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.content.ComponentName
import android.content.Context
import android.content.res.ColorStateList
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
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.material.button.MaterialButton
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
    private var pairingDialog: CardoDialog? = null
    private var membersDialog: CardoDialog? = null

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
            CompanionLink.observe(this@MainActivity)
            offerCompanionLink()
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
        // Press and hold the connection line (or the members icon) to name or rename the current group.
        val renameGroup = View.OnLongClickListener {
            val id = group.callId
            if (id != null && service?.isLinkConnected == true) {
                it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                askGroupName(id)
                true
            } else {
                false
            }
        }
        binding.status.setOnLongClickListener(renameGroup)
        binding.membersButton.setOnLongClickListener(renameGroup)
        binding.micMute.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            val s = service ?: return@setOnClickListener
            s.setMicMuted(!s.micMuted) { renderMute() }
        }
        binding.groupMute.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            val s = service ?: return@setOnClickListener
            s.setGroupMuted(!s.groupMuted) { renderMute() }
        }
        binding.menu.setOnClickListener { showMenu(it) }

        if (hasBluetoothPermission()) startAndBind() else permissionRequest.launch(requestedPermissions())
    }

    private val companionPicker =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                CompanionLink.observe(this)
                Toast.makeText(this, R.string.companion_done, Toast.LENGTH_LONG).show()
            }
            companionAutoReconnect?.let { service?.setAutoReconnect(it) }
            companionAutoReconnect = null
        }
    private var companionAutoReconnect: Boolean? = null

    /**
     * Once per install, and only when connected, explains why the headset should be linked with Android and opens
     * Android's picker. Android shows the notification and mute buttons when the headset reconnects only if it is linked.
     */
    private fun offerCompanionLink() {
        val s = service ?: return
        if (!CompanionLink.supported(this) || CompanionLink.isLinked(this) || CardoDevices.companionDeclined(this)) return
        if (s.target == null) return
        CardoDialog(this)
            .title(R.string.companion_title)
            .message(getString(R.string.companion_message))
            .negative(getString(R.string.companion_not_now)) { CardoDevices.setCompanionDeclined(this, true) }
            .positive(getString(R.string.companion_link)) { startCompanionLink() }
            .show()
    }

    /** The headset stops advertising while the app is connected to it, so release it for the few seconds Android scans. */
    private fun startCompanionLink() {
        val s = service ?: return
        companionAutoReconnect = s.autoReconnect
        s.setAutoReconnect(false)
        CompanionLink.associate(
            this,
            onPick = { sender -> runOnUiThread { companionPicker.launch(IntentSenderRequest.Builder(sender).build()) } },
            onFailure = {
                runOnUiThread {
                    Toast.makeText(this, R.string.companion_not_found, Toast.LENGTH_LONG).show()
                    companionAutoReconnect?.let { service?.setAutoReconnect(it) }
                    companionAutoReconnect = null
                }
            },
        )
    }

    override fun onResume() {
        super.onResume()
        refreshHeadsetName()
        renderStatus()
        binding.mediaRow.visibility = if (CardoDevices.showMediaControls(this)) View.VISIBLE else View.GONE
        optimisticUntilMs = 0
        renderPlayback()
        // The state may have changed while the screen was off, and Android reports it late: look again shortly.
        renderPlaybackSoon()
    }

    // Listen from start to stop rather than resume to pause, so a change while the screen is locking or dimming is seen.
    override fun onStart() {
        super.onStart()
        getSystemService(AudioManager::class.java).registerAudioPlaybackCallback(playbackCallback, null)
        if (ActiveMedia.hasAccess(this)) {
            val manager = getSystemService(android.media.session.MediaSessionManager::class.java)
            runCatching {
                manager.addOnActiveSessionsChangedListener(sessionsListener, ComponentName(this, MediaListenerService::class.java))
            }
        }
    }

    override fun onStop() {
        runCatching {
            getSystemService(android.media.session.MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(sessionsListener)
        }
        unwatchControllers()
        getSystemService(AudioManager::class.java).unregisterAudioPlaybackCallback(playbackCallback)
        super.onStop()
    }

    private val sessionsListener = android.media.session.MediaSessionManager.OnActiveSessionsChangedListener {
        optimisticUntilMs = 0
        renderPlayback()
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
        watchControllers()
        showPlayback(
            if (controller?.playbackState != null) ActiveMedia.isPlaying(controller)
            else getSystemService(AudioManager::class.java).isMusicActive,
        )
    }

    private val watched = mutableListOf<android.media.session.MediaController>()
    private val controllerCallback = object : android.media.session.MediaController.Callback() {
        override fun onPlaybackStateChanged(state: android.media.session.PlaybackState?) {
            optimisticUntilMs = 0
            renderPlayback()
        }
    }

    /** With Notification access, follow every media app's own state; it is reported at once, unlike the audio stream. */
    private fun watchControllers() {
        val all = ActiveMedia.sessions(this)
        if (all.map { it.sessionToken } == watched.map { it.sessionToken }) return
        unwatchControllers()
        all.forEach { it.registerCallback(controllerCallback); watched += it }
    }

    private fun unwatchControllers() {
        watched.forEach { it.unregisterCallback(controllerCallback) }
        watched.clear()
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
            CardoDialog(this)
                .title(R.string.media_access_title)
                .message(getString(R.string.media_access_message))
                .positive(getString(R.string.media_access_allow)) {
                    startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
                .neutral(getString(R.string.media_access_default)) { openDefaultMusicApp() }
                .negative(getString(R.string.cancel))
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
        binding.micMute.alpha = if (binding.micMute.isEnabled) 1f else 0.4f
        binding.groupMute.alpha = if (binding.groupMute.isEnabled) 1f else 0.4f
        styleMute(binding.micMute, micMuted, R.drawable.ic_mic, R.drawable.ic_mic_off, R.string.mute_mic_label, R.string.mic_muted_label)
        styleMute(binding.groupMute, groupMuted, R.drawable.ic_volume_up, R.drawable.ic_volume_off, R.string.mute_group_label, R.string.group_muted_label)
        binding.micMute.contentDescription = getString(if (micMuted) R.string.unmute_mic else R.string.mute_mic)
        binding.groupMute.contentDescription = getString(if (groupMuted) R.string.unmute_group else R.string.mute_group)
    }

    /** Muted shows as a solid red button with the muted icon; otherwise the normal card with a teal icon. */
    private fun styleMute(button: MaterialButton, muted: Boolean, icon: Int, mutedIcon: Int, label: Int, mutedLabel: Int) {
        button.setIconResource(if (muted) mutedIcon else icon)
        button.setText(if (muted) mutedLabel else label)
        if (muted) {
            val red = ContextCompat.getColor(this, R.color.error_red)
            val on = ContextCompat.getColor(this, R.color.on_error_red)
            button.backgroundTintList = ColorStateList.valueOf(red)
            button.strokeColor = ColorStateList.valueOf(red)
            button.iconTint = ColorStateList.valueOf(on)
            button.setTextColor(on)
        } else {
            button.backgroundTintList = ContextCompat.getColorStateList(this, R.color.card_bg)
            button.strokeColor = ContextCompat.getColorStateList(this, R.color.outline_soft_state)
            button.iconTint = ContextCompat.getColorStateList(this, R.color.icon_action)
            button.setTextColor(ContextCompat.getColorStateList(this, R.color.text_action))
        }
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
        binding.switchGroup.isEnabled = idle && connected && service?.rememberedGroups()?.isNotEmpty() == true
        renderMute()
        binding.addRiders.isEnabled = idle && connected && group.groupRole == GroupRole.MASTER
        renderPairing()
        renderMembers()
    }

    /** Lists the group's members under the buttons, with names where the headset has reported them. */
    /** The icon next to the connection line, shown while the headset is in a group. Tap it for the member list. */
    private fun renderMembers() {
        val roster = currentRoster()
        val show = roster.rows.isNotEmpty() || roster.unreported > 0
        binding.membersButton.visibility = if (show) View.VISIBLE else View.GONE
        binding.membersButton.setOnClickListener { showMembers() }
        // Keep an open member list in step with what the headset reports.
        if (membersDialog != null) {
            membersDialog?.dismiss()
            membersDialog = null
            if (show) showMembers()
        }
    }

    private fun currentRoster(): Roster {
        val s = service
        return if (s != null && s.isLinkConnected) {
            GroupRoster.build(group, s.target?.address, s.targetName, s::customMemberName, s::cachedMemberName)
        } else {
            Roster(emptyList(), 0)
        }
    }

    /** The riders in the group: the name the headset reported (or one you gave them), otherwise Unknown. */
    private fun showMembers() {
        val s = service ?: return
        val roster = currentRoster()
        val count = group.groupSize ?: roster.rows.size
        val groupName = group.callId?.let { s.groupName(it) }
        val rows = roster.rows.map { row ->
            val tags = listOfNotNull(
                getString(R.string.member_you).takeIf { row.isYou },
                getString(R.string.member_leader).takeIf { row.isLeader },
            )
            DialogRow(
                title = row.name ?: getString(R.string.member_unnamed),
                subtitle = tags.joinToString(" · ").ifEmpty { null },
                icon = R.drawable.ic_add_riders,
                dim = row.name == null,
                clickable = !row.isYou,
            )
        }
        val dialog = CardoDialog(this)
            .title(if (groupName != null) "$groupName ($count)" else getString(R.string.members_title, count))
            .message(roster.unreported.takeIf { it > 0 }?.let { getString(R.string.members_unreported, it) })
            .rows(rows, onClick = { askMemberName(roster.rows[it]) })
        group.callId?.let { id -> dialog.neutral(getString(R.string.group_name_title)) { askGroupName(id) } }
        membersDialog = dialog.positive(getString(R.string.members_close)) {}.show()
        membersDialog?.onDismiss { membersDialog = null }
    }

    private fun askMemberName(row: RosterRow) {
        val s = service ?: return
        lateinit var dialog: CardoDialog
        dialog = CardoDialog(this)
            .title(R.string.member_name_title)
            .input(getString(R.string.member_name_hint), row.name.orEmpty(), 30)
            .negative(getString(R.string.cancel))
            .positive(getString(R.string.save)) {
                s.setCustomMemberName(row.address, dialog.inputText)
                renderMembers()
            }
            .show()
    }

    /** A modal explains what the headset is doing while it pairs, and goes away when the headset reports idle. */
    private fun renderPairing() {
        if (!group.isPairing) {
            pairingDialog?.let {
                it.dismiss()
                pairingDialog = null
                binding.root.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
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
        pairingMessage = message
        val dialog = pairingDialog
        if (dialog != null) {
            dialog.message(withCountdown(message))
            return
        }
        binding.root.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        val formingId = group.callId
        pairingDialog = CardoDialog(this)
            .title(if (leader) R.string.pairing_leader_title else R.string.pairing_member_title)
            .message(withCountdown(message))
            .centered()
            .pulse()
            .input(getString(R.string.start_group_name_hint), service?.groupNameBeingFormed.orEmpty(), 30)
            .noAutoFocus()
            .onInput { service?.nameGroupBeingFormed(it) }
            .cancelable(false)
            .positive(getString(R.string.stop_pairing)) { command(GroupCommand.CANCEL, "Stopped") }
            .show()
        binding.root.removeCallbacks(countdownTick)
        binding.root.postDelayed(countdownTick, 1000)
    }

    private var pairingMessage = ""
    private val countdownTick = object : Runnable {
        override fun run() {
            val dialog = pairingDialog ?: return
            dialog.message(withCountdown(pairingMessage))
            binding.root.postDelayed(this, 1000)
        }
    }

    /** A rough "time left" under the message: the headset closes the pairing window by itself after about three minutes. */
    private fun withCountdown(message: String): String {
        val started = service?.pairingStartedAtMs?.takeIf { it > 0 } ?: return message
        val left = ((started + CardoService.PAIRING_TIMEOUT_MS - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
        return message + "\n\n" + getString(R.string.pairing_time_left, left / 60, left % 60)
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
        val dialog = CardoDialog(this)
            .title(getString(R.string.update_downloading, info.version))
            .centered()
            .pulse()
            .cancelable(false)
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
        // In landscape the menu can be taller than the screen; cap its height so the ScrollView scrolls.
        val metrics = resources.displayMetrics
        menu.root.measure(
            View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.AT_MOST),
        )
        val maxHeight = (metrics.heightPixels * 0.9f).toInt()
        val popupHeight = if (menu.root.measuredHeight > maxHeight) maxHeight
            else ViewGroup.LayoutParams.WRAP_CONTENT
        val popup = PopupWindow(menu.root, ViewGroup.LayoutParams.WRAP_CONTENT, popupHeight, true)
        popup.elevation = 16f
        menu.autoSwitch.isChecked = service?.autoReconnect ?: true
        menu.autoSwitch.setOnCheckedChangeListener { _, checked -> service?.setAutoReconnect(checked) }
        menu.menuAuto.setOnClickListener { menu.autoSwitch.toggle() }
        fun item(view: View, action: () -> Unit) = view.setOnClickListener {
            popup.dismiss()
            action()
        }
        if (CompanionLink.supported(this) && !CompanionLink.isLinked(this) && service?.target != null) {
            menu.menuLink.visibility = View.VISIBLE
            item(menu.menuLink) { startCompanionLink() }
        }
        item(menu.menuChange) { showHeadsetChooser() }
        item(menu.menuSettings) { startActivity(Intent(this, SettingsActivity::class.java)) }
        item(menu.menuHelp) { showHelp() }
        service?.update?.let { u ->
            menu.menuUpdate.text = getString(R.string.menu_update, u.version)
            menu.menuUpdate.visibility = View.VISIBLE
            item(menu.menuUpdate) { startUpdate(u) }
        }
        val modeButtons = listOf(menu.themeSystem, menu.themeLight, menu.themeDark)
        menu.themeGroup.check(modeButtons[CardoDevices.themeMode(this)].id)
        menu.themeGroup.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            val mode = modeButtons.indexOfFirst { it.id == id }
            if (mode != CardoDevices.themeMode(this)) {
                CardoDevices.setThemeMode(this, mode)
                popup.dismiss()
                CardoApp.applyTheme(mode)
            }
        }
        item(menu.menuGuide) {
            startActivity(Intent(this, QuickGuideActivity::class.java))
        }
        item(menu.menuAbout) { startActivity(Intent(this, AboutActivity::class.java)) }
        popup.showAsDropDown(anchor)
    }

    /** The groups this headset has been in, on their own screen. */
    private fun showGroupPicker() {
        startActivity(Intent(this, SwitchGroupActivity::class.java))
    }

    /** Names a group. The name is kept on the phone against the group's id; blank removes it. */
    private fun askGroupName(callId: String) {
        val s = service ?: return
        lateinit var dialog: CardoDialog
        dialog = CardoDialog(this)
            .title(R.string.group_name_title)
            .input(getString(R.string.group_name_hint), s.groupName(callId).orEmpty(), 30)
            .negative(getString(R.string.cancel))
            .positive(getString(R.string.save)) {
                s.setGroupName(callId, dialog.inputText)
                renderStatus()
            }
            .show()
    }

    private fun showHelp() {
        CardoDialog(this)
            .title(R.string.help_title)
            .rows(
                listOf(
                    DialogRow(getString(R.string.card_start), getString(R.string.help_start), R.drawable.ic_start_group),
                    DialogRow(getString(R.string.card_add), getString(R.string.help_add), R.drawable.ic_add_riders),
                    DialogRow(getString(R.string.card_join), getString(R.string.help_join), R.drawable.ic_join_group),
                    DialogRow(getString(R.string.card_switch), getString(R.string.help_switch), R.drawable.ic_switch_group),
                    DialogRow(getString(R.string.mute_mic_label), getString(R.string.help_mute_mic), R.drawable.ic_mic_off),
                    DialogRow(getString(R.string.mute_group_label), getString(R.string.help_mute_group), R.drawable.ic_volume_off),
                    DialogRow(getString(R.string.help_members_title), getString(R.string.help_members), R.drawable.ic_add_riders),
                    DialogRow(getString(R.string.menu_title_help), getString(R.string.help_menu), R.drawable.ic_menu),
                ),
            )
            .positive(getString(android.R.string.ok)) {}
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
        var cancelled = false
        val searching = CardoDialog(this)
            .title(R.string.looking_for_headsets_title)
            .message(getString(R.string.looking_for_headsets_message))
            .centered()
            .pulse()
            .cancelable(false)
            .negative(getString(R.string.cancel)) { cancelled = true }
            .show()
        CardoDiscovery(adapter).scan(DISCOVERY_MS) { found ->
            renderStatus()
            if (cancelled || isDestroyed) return@scan
            searching.dismiss()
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
        val current = service?.target?.address
        val rows = choices.map { c ->
            val address = c.device.address
            val cardo = CardoModel.identify(CardoDevices.model(this, address), c.name, CardoDevices.isCardoAddress(address))
            DialogRow(
                title = c.name?.takeIf { it.isNotEmpty() } ?: address,
                subtitle = listOfNotNull(cardo?.let { it.model ?: "Cardo" }, "not paired".takeIf { !c.paired }).joinToString(" · ").ifEmpty { null },
                icon = R.drawable.ic_headset,
                image = cardo?.let { CardoModel.photo(it.model) },
                selected = address == current,
            )
        }
        CardoDialog(this)
            .title(R.string.choose_headset)
            .centered()
            .rows(rows, onClick = { which ->
                service?.chooseTarget(choices[which].device, choices[which].name)
                refreshHeadsetName()
            })
            .negative(getString(R.string.cancel))
            .show()
    }

    private fun command(command: GroupCommand, successStatus: String) {
        val s = service ?: return
        s.groupCommand(command) { result ->
            // The pairing dialog explains what is happening; the status line stays the connection line, with the group.
            onStatus(result.fold({ s.status }, { "Not connected" }))
        }
    }

    companion object {
        const val EXTRA_UPDATE = "update"
        private const val DISCOVERY_MS = 6_000L
    }
}