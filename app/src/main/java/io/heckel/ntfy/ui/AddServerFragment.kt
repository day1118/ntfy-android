package io.heckel.ntfy.ui

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import io.heckel.ntfy.R
import io.heckel.ntfy.db.Server
import io.heckel.ntfy.util.validUrl

class AddServerFragment : DialogFragment() {
    private lateinit var listener: AddServerListener

    interface AddServerListener {
        fun onAddServer(server: Server)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        listener = activity as AddServerListener
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val view = requireActivity().layoutInflater.inflate(R.layout.fragment_add_server, null)
        val urlLayout: TextInputLayout = view.findViewById(R.id.add_server_url_layout)
        val urlText: TextInputEditText = view.findViewById(R.id.add_server_url_text)
        val nameText: TextInputEditText = view.findViewById(R.id.add_server_name_text)

        val dialog = AlertDialog.Builder(requireActivity())
            .setTitle(R.string.server_list_add_title)
            .setView(view)
            .setPositiveButton(R.string.server_list_add_button, null)
            .setNegativeButton(R.string.server_list_add_cancel, null)
            .create()

        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)

        dialog.setOnShowListener {
            val addButton: Button = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            addButton.setOnClickListener {
                val baseUrl = urlText.text?.toString()?.trim() ?: ""
                if (!validUrl(baseUrl)) {
                    urlLayout.error = getString(R.string.server_list_add_url_error)
                    return@setOnClickListener
                }
                urlLayout.error = null
                val displayName = nameText.text?.toString()?.trim().let {
                    if (it.isNullOrEmpty()) baseUrl else it
                }
                listener.onAddServer(Server(baseUrl, displayName, 0))
                dialog.dismiss()
            }
        }

        return dialog
    }

    companion object {
        const val TAG = "AddServerFragment"

        fun newInstance(): AddServerFragment {
            return AddServerFragment()
        }
    }
}
