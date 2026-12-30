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
        binding.saveModel.setOnClickListener {
            service?.setModel(binding.modelInput.text?.toString().orEmpty())
            Toast.makeText(this, R.string.model_saved, Toast.LENGTH_SHORT).show()
        }
        bindService(Intent(this, CardoService::class.java), serviceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        service?.removeListener(this)
        unbindService(serviceConnection)
        service = null
        super.onDestroy()
    }

    private fun showCurrentName() {
        if (!nameEdited) binding.nameInput.setText(service?.targetName.orEmpty())
        if (binding.modelInput.text.isNullOrEmpty()) binding.modelInput.setText(service?.model.orEmpty())
    }

    private fun saveName() {
        val s = service ?: return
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
            result.onSuccess { nameEdited = false }
        }
    }

    override fun onGroup(state: GroupState) = showCurrentName()

    override fun onStatus(status: String) = Unit

    override fun onLog(line: String) = Unit
}
