package org.totschnig.myexpenses.activity

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentResultListener
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.totschnig.myexpenses.fragment.ConfirmTagDialogFragment
import org.totschnig.myexpenses.fragment.TagList.Companion.KEY_TAG_LIST

class TagHandler(private val host: SelectionHost) : FragmentResultListener {

    private val activity get() = host.activity

    init {
        activity.supportFragmentManager.setFragmentResultListener(CONFIRM_MAP_TAG_REQUEST, activity, this)
    }

    private val getTags =
        activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                ConfirmTagDialogFragment().also {
                    it.arguments = result.data!!.extras
                }.show(activity.supportFragmentManager, "CONFIRM")
            }
        }

    fun tag() {
        activity.lifecycleScope.launch {
            if (host.checkSealed(host.viewModel.selectionState.value.map { it.id })) {
                getTags.launch(Intent(activity, ManageTags::class.java).apply {
                    action = Action.SELECT_MAPPING.name
                })
            }
        }
    }

    override fun onFragmentResult(requestKey: String, result: Bundle) {
        with(host) {
            viewModel.tag(
                viewModel.selectionState.value.map { it.id },
                result.getParcelableArrayList(KEY_TAG_LIST)!!,
                result.getBoolean(KEY_REPLACE, false)
            )
            finishActionMode()
        }
    }

    companion object {
        const val KEY_REPLACE = "replace"
        const val CONFIRM_MAP_TAG_REQUEST = "confirmMapTag"
    }
}
