package com.a42r.cardogroups

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.a42r.cardogroups.databinding.ActivitySettingsBinding

/** App settings. The first one renames the headset itself (its Bluetooth name). */
class SettingsActivity : AppCompatActivity(), CardoService.Listener {
    private lateinit var binding: ActivitySettingsBinding
    private var service: CardoService? = null
    private var nameEdited = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val s = (binder as CardoService.LocalBinder).service
            service = s
            s.addListener(this@SettingsActivity)
            showCurrentName()
            showBackup()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val basePadding = binding.root.paddingLeft
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(basePadding + bars.left, basePadding + bars.top, basePadding + bars.right, basePadding + bars.bottom)
            insets
        }
        binding.back.setOnClickListener { finish() }
        binding.nameInput.setOnFocusChangeListener { _, focused -> if (focused) nameEdited = true }
        binding.saveName.setOnClickListener { saveName() }
        binding.voicePrompts.isChecked = CardoDevices.voicePrompts(this)
        binding.muteChime.isChecked = CardoDevices.muteChime(this)
        binding.voicePrompts.setOnCheckedChangeListener { _, on -> CardoDevices.setVoicePrompts(this, on) }
        binding.muteChime.setOnCheckedChangeListener { _, on ->
            CardoDevices.setMuteChime(this, on)
            service?.onAlertSettingsChanged()
        }
        binding.showMediaControls.isChecked = CardoDevices.showMediaControls(this)
        binding.showMediaControls.setOnCheckedChangeListener { _, on -> CardoDevices.setShowMediaControls(this, on) }
        binding.keepPhoneMedia.isChecked = CardoDevices.keepPhoneMedia(this)
        binding.keepPhoneMedia.setOnCheckedChangeListener { _, on -> CardoDevices.setKeepPhoneMedia(this, on) }
        binding.backUpNow.setOnClickListener { backUp() }
        binding.restoreBackup.setOnClickListener { confirmRestore() }
        bindService(Intent(this, CardoService::class.java), serviceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        service?.removeListener(this)
        unbindService(serviceConnection)
        service = null
        super.onDestroy()
    }

    private fun showBackup() {
        val latest = service?.settingsBackups()?.firstOrNull()
        binding.backupInfo.text = if (latest == null) {
            getString(R.string.backup_none)
        } else {
            getString(R.string.backup_last, android.text.format.DateUtils.getRelativeTimeSpanString(latest.createdMs), latest.params.size)
        }
        binding.restoreBackup.isEnabled = latest != null
    }

    private fun unsupported() = Toast.makeText(this, R.string.settings_unsupported, Toast.LENGTH_LONG).show()

    private fun backUp() {
        val s = service ?: return
        if (!s.supportsSettings) return unsupported()
        if (!s.isLinkConnected) {
            Toast.makeText(this, R.string.name_needs_connection, Toast.LENGTH_LONG).show()
            return
        }
        binding.backUpNow.isEnabled = false
        s.backUpSettings { result ->
            binding.backUpNow.isEnabled = true
            Toast.makeText(this, result.fold({ getString(R.string.backup_done) }, { getString(R.string.backup_failed, it.message) }), Toast.LENGTH_LONG).show()
            showBackup()
        }
    }

    private fun confirmRestore() {
        val s = service ?: return
        if (!s.supportsSettings) return unsupported()
        val backup = s.settingsBackups().firstOrNull() ?: return
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.backup_restore_title)
            .setMessage(R.string.backup_restore_message)
            .setPositiveButton(R.string.backup_restore) { _, _ ->
                s.restoreSettings(backup) { result ->
                    Toast.makeText(
                        this,
                        result.fold({ getString(R.string.backup_restored, it) }, { getString(R.string.backup_failed, it.message) }),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showCurrentName() {
        if (!nameEdited) binding.nameInput.setText(service?.targetName.orEmpty())
    }

    private fun saveName() {
        val s = service ?: return
        if (!s.supportsSettings) return unsupported()
        val name = binding.nameInput.text?.toString()?.trim().orEmpty()
        if (name.isEmpty()) return
        if (!s.isLinkConnected) {
            Toast.makeText(this, R.string.name_needs_connection, Toast.LENGTH_LONG).show()
            return
        }
        s.renameHeadset(name) { result ->
            Toast.makeText(
                this,
                result.fold({ getString(R.string.name_saved) }, { getString(R.string.name_needs_connection) }),
                Toast.LENGTH_SHORT,
            ).show()
            if (result.isSuccess) finish()
            result.onSuccess { nameEdited = false }
        }
    }

    override fun onGroup(state: GroupState) = showCurrentName()

    override fun onStatus(status: String) = Unit

    override fun onLog(line: String) = Unit
}
