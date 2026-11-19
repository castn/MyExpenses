package org.totschnig.myexpenses.ui

import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.view.View
import androidx.core.os.BundleCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import com.google.android.material.button.MaterialButton
import org.totschnig.myexpenses.util.crashreporting.CrashHandler
import org.totschnig.myexpenses.util.ui.getActivity

abstract class ButtonWithDialog<T: DialogFragment> @JvmOverloads constructor(
        context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) : MaterialButton(
            context,
            attrs,
            defStyleAttr
        ) {

    abstract val fragmentTag: String

    var dialogShown = false

    private fun showDialog() {
        val picker = buildDialog()
        attachListener(picker)
        picker.show((context.getActivity() as FragmentActivity).supportFragmentManager, fragmentTag)
        dialogShown = true
    }

    abstract fun buildDialog(): T

    override fun onSaveInstanceState(): Parcelable = Bundle().apply {
        putParcelable(STATE_SUPER, super.onSaveInstanceState())
        putBoolean(STATE_DIALOG_SHOWN, dialogShown)
        saveState(this)
    }

    /** Subclasses add the value they show, read back in [restoreState] */
    protected open fun saveState(state: Bundle) {}

    protected open fun restoreState(state: Bundle) {}

    override fun onRestoreInstanceState(state: Parcelable?) {
        val bundle = state as? Bundle
        super.onRestoreInstanceState(
            bundle?.let {
                BundleCompat.getParcelable(it, STATE_SUPER, Parcelable::class.java)
            } ?: state
        )
        bundle?.let {
            dialogShown = it.getBoolean(STATE_DIALOG_SHOWN)
            restoreState(it)
        }
        update()
        if (dialogShown) {
            reAttachListener((context.getActivity() as FragmentActivity).supportFragmentManager)
        }
    }

    abstract fun update()

    abstract fun attachListener(dialogFragment: T)

    private fun reAttachListener(supportFragmentManager: FragmentManager) {
        (supportFragmentManager.findFragmentByTag(fragmentTag) as? T)?.apply {
            attachListener(this)
        } ?: kotlin.run {
            CrashHandler.report(Exception("reAttachListener failed"))
        }
    }

    protected val host: Host
        get() {
            var context = context
            while (context is ContextWrapper) {
                if (context is Host) {
                    return context
                }
                context = context.baseContext
            }
            throw IllegalStateException("Host context does not implement interface")
        }

    interface Host {
        fun onValueSet(view: View)
    }

    open fun onClick() {
        showDialog()
    }

    final override fun setOnClickListener(l: OnClickListener?) {
        super.setOnClickListener(l)
    }

    init {
        setOnClickListener { onClick() }
    }
}

private const val STATE_SUPER = "superState"
private const val STATE_DIALOG_SHOWN = "dialogShown"
