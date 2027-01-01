package com.a42r.cardogroups

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.text.format.DateUtils
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.a42r.cardogroups.databinding.ActivitySwitchGroupBinding
import com.a42r.cardogroups.databinding.ItemDialogRowBinding

/** The groups this headset has been in, as cards. Tap to switch, pencil to rename, press and hold to forget. */
class SwitchGroupActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySwitchGroupBinding
    private var service: CardoService? = null

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            service = (binder as CardoService.LocalBinder).service
            render()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySwitchGroupBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val basePadding = binding.root.paddingLeft
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(basePadding + bars.left, basePadding + bars.top, basePadding + bars.right, basePadding + bars.bottom)
            insets
        }
        binding.back.setOnClickListener { finish() }
        binding.startNew.setOnClickListener {
            val s = service ?: return@setOnClickListener
            it.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            s.groupCommand(GroupCommand.START) { }
            finish()
        }
        bindService(Intent(this, CardoService::class.java), connection, Context.BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        unbindService(connection)
        super.onDestroy()
    }

    private fun render() {
        val s = service ?: return
        binding.startNew.isEnabled = s.isLinkConnected
        val groups = s.rememberedGroups()
        val current = s.groupState.callId
        binding.groupList.removeAllViews()
        binding.emptyText.visibility = if (groups.isEmpty()) View.VISIBLE else View.GONE
        groups.forEach { g ->
            val leader = s.customMemberName(g.creatorAddress) ?: g.names[g.creatorAddress] ?: s.cachedMemberName(g.creatorAddress)
                ?: getString(R.string.member_unnamed).lowercase()
            val label = getString(R.string.group_label, g.size, leader)
            val name = s.groupName(g.callId)
            val isCurrent = g.callId == current
            val item = ItemDialogRowBinding.inflate(LayoutInflater.from(this), binding.groupList, false)
            item.rowIcon.setImageResource(R.drawable.ic_start_group)
            item.rowTitle.text = name ?: label
            item.rowSubtitle.text = listOfNotNull(
                label.takeIf { name != null },
                DateUtils.getRelativeTimeSpanString(g.lastSeenMs).toString(),
                getString(R.string.switch_current).takeIf { isCurrent },
            ).joinToString(" · ")
            item.rowSubtitle.visibility = View.VISIBLE
            item.root.isSelected = isCurrent
            item.rowCheck.visibility = if (isCurrent) View.VISIBLE else View.GONE
            item.rowEdit.visibility = View.VISIBLE
            item.rowEdit.setOnClickListener { askName(g.callId) }
            item.root.setOnClickListener { if (!isCurrent) confirmSwitch(g) }
            item.root.setOnLongClickListener { confirmForget(g); true }
            binding.groupList.addView(item.root)
        }
    }

    private fun askName(callId: String) {
        val s = service ?: return
        lateinit var dialog: CardoDialog
        dialog = CardoDialog(this)
            .title(R.string.group_name_title)
            .input(getString(R.string.group_name_hint), s.groupName(callId).orEmpty(), 30)
            .negative(getString(R.string.cancel))
            .positive(getString(R.string.save)) {
                s.setGroupName(callId, dialog.inputText)
                render()
            }
            .show()
    }

    private fun confirmSwitch(target: RememberedGroup) {
        CardoDialog(this)
            .title(R.string.switch_confirm_title)
            .message(getString(R.string.switch_confirm_message))
            .negative(getString(R.string.cancel))
            .positive(getString(R.string.switch_action)) {
                service?.switchToGroup(target) { result ->
                    runOnUiThread {
                        Toast.makeText(
                            this,
                            result.fold({ getString(R.string.switched) }, { "Switch failed: ${it.message}" }),
                            Toast.LENGTH_SHORT,
                        ).show()
                        if (result.isSuccess) finish()
                    }
                }
            }
            .show()
    }

    private fun confirmForget(group: RememberedGroup) {
        val connected = service?.isLinkConnected == true
        CardoDialog(this)
            .title(R.string.switch_delete)
            .message(getString(if (connected) R.string.switch_delete_message else R.string.switch_delete_offline))
            .negative(getString(R.string.cancel))
            .apply {
                if (connected) positive(getString(R.string.switch_delete)) {
                    service?.deleteGroup(group) { result ->
                        runOnUiThread {
                            if (result.isFailure) Toast.makeText(this@SwitchGroupActivity, "Delete failed: ${result.exceptionOrNull()?.message}", Toast.LENGTH_SHORT).show()
                            render()
                        }
                    }
                }
            }
            .neutral(getString(R.string.switch_forget)) {
                service?.forgetGroup(group.callId)
                render()
            }
            .show()
    }
}
