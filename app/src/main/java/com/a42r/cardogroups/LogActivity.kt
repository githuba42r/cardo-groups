package com.a42r.cardogroups

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.a42r.cardogroups.databinding.ActivityLogBinding

/** Shows every packet sent to and received from the headset, live. */
class LogActivity : AppCompatActivity(), CardoService.Listener {
    private lateinit var binding: ActivityLogBinding
    private var service: CardoService? = null

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val s = (binder as CardoService.LocalBinder).service
            service = s
            s.addListener(this@LogActivity)
            binding.log.text = s.logLines.joinToString("\n", postfix = if (s.logLines.isEmpty()) "" else "\n")
            scrollToEnd()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLogBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val basePadding = binding.root.paddingLeft
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(basePadding + bars.left, basePadding + bars.top, basePadding + bars.right, basePadding + bars.bottom)
            insets
        }
        binding.back.setOnClickListener { finish() }
        bindService(Intent(this, CardoService::class.java), serviceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        service?.removeListener(this)
        unbindService(serviceConnection)
        service = null
        super.onDestroy()
    }

    override fun onLog(line: String) {
        binding.log.append(line + "\n")
        scrollToEnd()
    }

    override fun onStatus(status: String) = Unit

    override fun onGroup(state: GroupState) = Unit

    private fun scrollToEnd() {
        binding.logScroll.post { binding.logScroll.fullScroll(View.FOCUS_DOWN) }
    }
}
