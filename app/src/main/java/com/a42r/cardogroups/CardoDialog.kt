package com.a42r.cardogroups

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.text.InputFilter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import androidx.annotation.DrawableRes
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.a42r.cardogroups.databinding.DialogCardoBinding
import com.a42r.cardogroups.databinding.ItemDialogRowBinding

/** One row of a [CardoDialog] list: an icon in a teal circle, a title, an optional subtitle and a check mark. */
data class DialogRow(
    val title: String,
    val subtitle: String? = null,
    @DrawableRes val icon: Int = R.drawable.ic_start_group,
    val selected: Boolean = false,
    /** A photo shown instead of the icon circle, such as a headset. */
    @DrawableRes val image: Int? = null,
    /** Greyed out, such as a rider whose name is not known. */
    val dim: Boolean = false,
    /** False for a row that only shows information. */
    val clickable: Boolean = true,
)

/**
 * The app's modal: rounded card on the teal theme with a title, optional message, text field or list of rows, and
 * large Cancel / Save style buttons. Every dialog in the app is built with this so they all look the same.
 */
class CardoDialog(private val activity: Activity) {
    private val binding = DialogCardoBinding.inflate(LayoutInflater.from(activity))
    private var dialog: AlertDialog? = null
    private var cancelable = true
    private val pulses = mutableListOf<ValueAnimator>()

    val inputText: String get() = binding.dialogInput.text?.toString().orEmpty()

    fun title(text: CharSequence?) = apply { binding.dialogTitle.text = text }
    fun title(res: Int) = title(activity.getString(res))

    fun message(text: CharSequence?) = apply {
        binding.dialogMessage.text = text
        binding.dialogMessage.visibility = if (text.isNullOrEmpty()) View.GONE else View.VISIBLE
    }

    fun centered() = apply {
        binding.dialogTitle.textAlignment = View.TEXT_ALIGNMENT_CENTER
        binding.dialogMessage.textAlignment = View.TEXT_ALIGNMENT_CENTER
    }

    private var focusInput = true

    /** Calls [onChange] with the text each time it changes. */
    fun onInput(onChange: (String) -> Unit) = apply {
        binding.dialogInput.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: android.text.Editable?) = onChange(s?.toString().orEmpty())
        })
    }

    /** Keeps the keyboard down until the user taps the field. */
    fun noAutoFocus() = apply { focusInput = false }

    fun input(hint: String, text: String, maxLength: Int) = apply {
        binding.dialogInputLayout.visibility = View.VISIBLE
        binding.dialogInputLayout.hint = hint
        binding.dialogInput.setText(text)
        binding.dialogInput.setSelection(text.length)
        binding.dialogInput.filters = arrayOf(InputFilter.LengthFilter(maxLength))
    }

    fun rows(rows: List<DialogRow>, onClick: ((Int) -> Unit)? = null, onLongClick: ((Int) -> Unit)? = null) = apply {
        binding.dialogRows.removeAllViews()
        rows.forEachIndexed { i, row ->
            val item = ItemDialogRowBinding.inflate(LayoutInflater.from(activity), binding.dialogRows, false)
            if (row.image != null) {
                item.rowImage.setImageResource(row.image)
                item.rowImage.visibility = View.VISIBLE
                item.rowIcon.visibility = View.GONE
            } else {
                item.rowIcon.setImageResource(row.icon)
            }
            item.rowTitle.text = row.title
            item.rowSubtitle.text = row.subtitle
            item.rowSubtitle.visibility = if (row.subtitle.isNullOrEmpty()) View.GONE else View.VISIBLE
            item.rowCheck.visibility = if (row.selected) View.VISIBLE else View.GONE
            item.root.isSelected = row.selected
            if (row.dim) item.root.alpha = 0.5f
            if (onClick != null && row.clickable) {
                item.root.setOnClickListener { dismiss(); onClick(i) }
            } else {
                item.root.isClickable = false
                item.root.isFocusable = false
                item.root.foreground = null
            }
            if (onLongClick != null) item.root.setOnLongClickListener { dismiss(); onLongClick(i); true }
            binding.dialogRows.addView(item.root)
        }
    }

    fun positive(label: String, onClick: () -> Unit) = apply {
        binding.dialogPositive.text = label
        binding.dialogPositive.visibility = View.VISIBLE
        binding.dialogPositive.setOnClickListener { dismiss(); onClick() }
    }

    fun negative(label: String, onClick: (() -> Unit)? = null) = apply {
        binding.dialogNegative.text = label
        binding.dialogNegative.visibility = View.VISIBLE
        binding.dialogNegative.setOnClickListener { dismiss(); onClick?.invoke() }
    }

    fun neutral(label: String, onClick: () -> Unit) = apply {
        binding.dialogNeutral.text = label
        binding.dialogNeutral.visibility = View.VISIBLE
        binding.dialogNeutral.setOnClickListener { dismiss(); onClick() }
    }

    /** Shows the pulsing teal ring used while the headset is pairing. */
    fun pulse() = apply { binding.pulseHost.visibility = View.VISIBLE }

    fun cancelable(value: Boolean) = apply { cancelable = value }

    fun show() = apply {
        val built = MaterialAlertDialogBuilder(activity).setView(binding.root).setCancelable(cancelable).create()
        built.window?.apply {
            setBackgroundDrawable(InsetDrawable(ColorDrawable(Color.TRANSPARENT), (16 * activity.resources.displayMetrics.density).toInt()))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setSoftInputMode(
                (if (focusInput) WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE else WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN) or
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            )
        }
        built.setOnDismissListener { pulses.forEach { it.cancel() } }
        dialog = built
        built.show()
        if (binding.pulseHost.visibility == View.VISIBLE) startPulse()
        if (focusInput && binding.dialogInputLayout.visibility == View.VISIBLE) binding.dialogInput.requestFocus()
    }

    /** Runs when the dialog goes away for any reason, including a tap outside it. */
    fun onDismiss(action: () -> Unit) = apply { dialog?.setOnDismissListener { pulses.forEach { it.cancel() }; action() } }

    fun dismiss() {
        dialog?.dismiss()
    }

    private fun startPulse() {
        listOf(binding.ring1 to 0L, binding.ring2 to 700L).forEach { (ring, delay) ->
            val animator = ValueAnimator.ofFloat(0.55f, 1f).apply {
                duration = 1_400
                startDelay = delay
                repeatCount = ObjectAnimator.INFINITE
                addUpdateListener {
                    val f = it.animatedValue as Float
                    ring.scaleX = f
                    ring.scaleY = f
                    ring.alpha = 1f - (f - 0.55f) / 0.45f
                }
            }
            pulses += animator
            animator.start()
        }
    }
}
