package org.totschnig.myexpenses.ui

import android.content.Context
import android.os.Bundle
import android.util.AttributeSet
import androidx.core.os.BundleCompat
import com.google.android.material.timepicker.MaterialTimePicker
import org.totschnig.myexpenses.injector
import org.totschnig.myexpenses.preference.PrefKey
import org.totschnig.myexpenses.util.timeFormatter
import org.totschnig.myexpenses.util.ui.preferredTimePickerBuilder
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class TimeButton @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : ButtonWithDialog<MaterialTimePicker>(context, attrs, defStyleAttr) {

    @JvmField
    var time: LocalTime

    init {
        time = LocalTime.now()
    }

    override fun saveState(state: Bundle) {
        state.putSerializable(STATE_TIME, time)
    }

    override fun restoreState(state: Bundle) {
        BundleCompat.getSerializable(state, STATE_TIME, LocalTime::class.java)?.let { time = it }
    }

    private val timeFormatter: DateTimeFormatter by lazy { context.timeFormatter }

    override fun buildDialog() = preferredTimePickerBuilder(context)
        .setHour(time.hour)
        .setMinute(time.minute)
        .build()

    override fun update() {
        text = time.format(timeFormatter)
    }

    fun setTime(time: LocalTime) {
        this.time = time
        update()
    }

    override val fragmentTag: String
        get() = "date_button"

    override fun attachListener(dialogFragment: MaterialTimePicker) {
        dialogFragment.addOnPositiveButtonClickListener {
            context.injector.prefHandler().putInt(PrefKey.TIME_PICKER_INPUT_MODE, dialogFragment.inputMode)
            setTime(LocalTime.of(dialogFragment.hour, dialogFragment.minute))
        }
        dialogFragment.addOnDismissListener {
            dialogShown = false
        }
    }
}
private const val STATE_TIME = "time"
