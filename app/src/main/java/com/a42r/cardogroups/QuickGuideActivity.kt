package com.a42r.cardogroups

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.a42r.cardogroups.databinding.ActivityQuickGuideBinding
import com.a42r.cardogroups.databinding.ItemDialogRowBinding

/** A short pocket guide for the headset's own buttons: pick Edge, Bold or Slim, then read the everyday actions. */
class QuickGuideActivity : AppCompatActivity() {
    private data class Model(val key: String, @StringRes val name: Int, @StringRes val summary: Int, val actions: List<Pair<Int, Int>>)

    private val models = listOf(
        Model(
            "edge", R.string.guide_edge, R.string.guide_edge_summary,
            listOf(
                R.string.guide_onoff to R.string.guide_edge_onoff,
                R.string.guide_pairing to R.string.guide_edge_pairing,
                R.string.guide_volume to R.string.guide_edge_volume,
                R.string.guide_mute to R.string.guide_edge_mute,
                R.string.guide_group to R.string.guide_edge_group,
                R.string.guide_media to R.string.guide_edge_media,
            ),
        ),
        Model(
            "bold", R.string.guide_bold, R.string.guide_bold_summary,
            listOf(
                R.string.guide_onoff to R.string.guide_bold_onoff,
                R.string.guide_volume to R.string.guide_bold_volume,
                R.string.guide_buttons to R.string.guide_bold_buttons,
                R.string.guide_group to R.string.guide_bold_group,
                R.string.guide_mute to R.string.guide_bold_mute,
            ),
        ),
        Model(
            "slim", R.string.guide_slim, R.string.guide_slim_summary,
            listOf(
                R.string.guide_buttons to R.string.guide_slim_buttons,
                R.string.guide_volume to R.string.guide_slim_volume,
                R.string.guide_onoff to R.string.guide_slim_onoff,
                R.string.guide_group to R.string.guide_slim_group,
                R.string.guide_mute to R.string.guide_slim_mute,
            ),
        ),
    )

    private lateinit var binding: ActivityQuickGuideBinding
    private var open: Model? = null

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
                if (open != null) showPicker() else finish()
            }
        })
        val start = models.firstOrNull { it.key == intent.getStringExtra(EXTRA_MODEL) }
        if (start != null) showModel(start) else showPicker()
    }

    private fun showPicker() {
        open = null
        binding.title.setText(R.string.guide_title)
        binding.subtitle.setText(R.string.guide_pick)
        binding.list.removeAllViews()
        models.forEach { m ->
            addRow(getString(m.name), getString(m.summary), R.drawable.ic_headset) { showModel(m) }
        }
        addVoice()
    }

    private fun showModel(model: Model) {
        open = model
        binding.title.setText(model.name)
        binding.subtitle.setText(R.string.guide_actions)
        binding.list.removeAllViews()
        model.actions.forEach { (title, text) -> addRow(getString(title), getString(text), iconFor(title), null) }
        addVoice()
    }

    private fun addVoice() {
        addRow(getString(R.string.guide_voice), getString(R.string.guide_voice_text), R.drawable.ic_mic, null)
    }

    @DrawableRes
    private fun iconFor(title: Int) = when (title) {
        R.string.guide_mute -> R.drawable.ic_mic_off
        R.string.guide_group -> R.drawable.ic_start_group
        R.string.guide_media -> R.drawable.ic_play_pause
        R.string.guide_volume -> R.drawable.ic_volume_up
        else -> R.drawable.ic_headset
    }

    private fun addRow(title: String, text: String, @DrawableRes icon: Int, onClick: (() -> Unit)?) {
        val item = ItemDialogRowBinding.inflate(LayoutInflater.from(this), binding.list, false)
        item.rowIcon.setImageResource(icon)
        item.rowTitle.text = title
        item.rowSubtitle.text = text
        item.rowSubtitle.visibility = View.VISIBLE
        if (onClick != null) {
            item.root.setOnClickListener { onClick() }
        } else {
            item.root.isClickable = false
            item.root.isFocusable = false
            item.root.foreground = null
        }
        binding.list.addView(item.root)
    }

    companion object {
        const val EXTRA_MODEL = "model"

        /** The guide key for a model name such as "PT Edge", or null if it is not one of the three. */
        fun keyFor(model: String?): String? = when {
            model == null -> null
            model.contains("edge", ignoreCase = true) -> "edge"
            model.contains("bold", ignoreCase = true) -> "bold"
            model.contains("slim", ignoreCase = true) -> "slim"
            else -> null
        }
    }
}
