package com.a42r.cardogroups

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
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

        binding.startGroup.setOnClickListener { send(CaipPackets.startGroup, "Group started: ask riders to tap Join") }
        binding.addRiders.setOnClickListener { send(CaipPackets.addRiders, "Adding riders: ask them to tap Join") }
        binding.joinGroup.setOnClickListener { send(CaipPackets.joinGroup, "Joining: waiting for the group leader") }
        binding.switchGroup.setOnClickListener { showGroupPicker() }
        binding.menu.setOnClickListener { showMenu(it) }

        if (hasBluetoothPermission()) startAndBind() else permissionRequest.launch(requestedPermissions())
    }

    override fun onResume() {
        super.onResume()
        refreshHeadsetName()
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
        binding.startGroup.isEnabled = idle
        binding.joinGroup.isEnabled = idle
        binding.switchGroup.isEnabled = idle && connected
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
            .setNegativeButton(R.string.stop_pairing) { _, _ -> send(CaipPackets.cancelGrouping, "Stopped") }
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
        item(menu.menuLog) { startActivity(Intent(this, LogActivity::class.java)) }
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

    private fun send(packet: ByteArray, successStatus: String) {
        val s = service ?: return
        s.send(packet) { result ->
            onStatus(result.fold({ successStatus }, { "Not connected" }))
        }
    }

    private companion object {
        const val DISCOVERY_MS = 6_000L
    }
}