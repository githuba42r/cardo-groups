package com.a42r.cardogroups

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.IBinder
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.a42r.cardogroups.databinding.ActivityQuickGuideBinding
import com.a42r.cardogroups.databinding.ItemDialogRowBinding
import com.a42r.cardogroups.databinding.ItemGuideActionBinding

/**
 * The device guide. It opens on a choice of the three headsets (the one you are connected to is highlighted); each one
 * has an index of sections, a list of topics for each section, then a page of steps with the unit's buttons marked on
 * a picture.
 */
class QuickGuideActivity : AppCompatActivity() {
    private lateinit var binding: ActivityQuickGuideBinding
    private var device: GuideDevice? = null
    private var section: GuideSection? = null
    private var topic: GuideTopic? = null

    /** The connected headset's guide device, shown highlighted on the chooser. */
    private var connected: GuideDevice? = null

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val s = (binder as CardoService.LocalBinder).service
            connected = if (s.isLinkConnected) GuideDevices.forModel(s.model) else null
            if (device == null) showDevices()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            connected = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQuickGuideBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val basePadding = binding.root.paddingLeft
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(basePadding + bars.left, basePadding + bars.top, basePadding + bars.right, basePadding + bars.bottom)
            insets
        }
        binding.back.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val d = device
                when {
                    topic != null && (section?.topics?.size ?: 0) > 1 -> showSection(section!!)
                    topic != null || section != null -> showIndex(d!!)
                    d != null -> showDevices()
                    else -> finish()
                }
            }
        })
        showDevices()
        bindService(Intent(this, CardoService::class.java), connection, Context.BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        unbindService(connection)
        super.onDestroy()
    }

    private fun showDevices() {
        device = null
        section = null
        topic = null
        binding.title.setText(R.string.guide_title)
        binding.subtitle.setText(R.string.guide_devices_subtitle)
        binding.list.removeAllViews()
        GuideDevices.all.forEach { d ->
            val mine = d.key == connected?.key
            val item = ItemDialogRowBinding.inflate(LayoutInflater.from(this), binding.list, false)
            item.rowImage.setImageResource(d.layout.photo)
            item.rowImage.visibility = View.VISIBLE
            item.rowIcon.visibility = View.GONE
            item.rowTitle.text = d.name
            item.rowSubtitle.text = if (mine) getString(R.string.guide_your_headset) + " · " + d.summary else d.summary
            item.rowSubtitle.visibility = View.VISIBLE
            item.root.isSelected = mine
            item.rowCheck.visibility = if (mine) View.VISIBLE else View.GONE
            item.root.setOnClickListener { showIndex(d) }
            binding.list.addView(item.root)
        }
        scrollToTop()
    }

    private fun showIndex(d: GuideDevice) {
        device = d
        section = null
        topic = null
        binding.title.text = d.name
        binding.subtitle.setText(R.string.guide_index_subtitle)
        binding.list.removeAllViews()
        if (d.sections.isEmpty()) {
            addNote(getString(R.string.guide_not_written))
        }
        d.sections.forEach { s -> addRow(s.title, s.summary, s.icon) { showSection(s) } }
        addNote(getString(R.string.guide_source_note))
        scrollToTop()
    }

    private fun showSection(s: GuideSection) {
        section = s
        topic = null
        if (s.topics.size == 1) return showTopic(s.topics.first())
        binding.title.text = s.title
        binding.subtitle.text = s.summary
        binding.list.removeAllViews()
        s.topics.forEach { t -> addRow(t.title, t.summary, s.icon) { showTopic(t) } }
        scrollToTop()
    }

    private fun showTopic(t: GuideTopic) {
        topic = t
        binding.title.text = t.title
        binding.subtitle.text = t.summary
        binding.list.removeAllViews()
        t.actions.forEach { addAction(it) }
        scrollToTop()
    }

    private fun addRow(title: String, text: String, icon: Int, onClick: () -> Unit) {
        val item = ItemDialogRowBinding.inflate(LayoutInflater.from(this), binding.list, false)
        item.rowIcon.setImageResource(icon)
        item.rowTitle.text = title
        item.rowSubtitle.text = text
        item.rowSubtitle.visibility = View.VISIBLE
        item.root.setOnClickListener { onClick() }
        binding.list.addView(item.root)
    }

    private fun addAction(action: GuideAction) {
        val item = ItemGuideActionBinding.inflate(LayoutInflater.from(this), binding.list, false)
        item.actionTitle.text = action.title
        item.actionText.text = action.text
        val layout = device?.layout
        if (layout != null && (action.controls.isNotEmpty() || action.roll != null)) {
            item.diagram.visibility = View.VISIBLE
            item.diagram.show(action, layout)
        }
        action.led?.let { led ->
            item.ledRow.visibility = View.VISIBLE
            item.ledText.text = led.text
            val dot = (14 * resources.displayMetrics.density).toInt()
            led.colors.forEach { color ->
                item.ledDots.addView(
                    View(this).apply {
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
                        layoutParams = LinearLayout.LayoutParams(dot, dot).apply { marginEnd = dot / 3 }
                    },
                )
            }
        }
        binding.list.addView(item.root)
    }

    private fun addNote(text: String) {
        binding.list.addView(
            TextView(this).apply {
                this.text = text
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                setPadding(8, 16, 8, 16)
            },
        )
    }

    private fun scrollToTop() = binding.scroll.scrollTo(0, 0)
}
