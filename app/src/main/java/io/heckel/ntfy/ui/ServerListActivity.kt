package io.heckel.ntfy.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import io.heckel.ntfy.util.formatDateShort
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import io.heckel.ntfy.R
import io.heckel.ntfy.app.Application
import io.heckel.ntfy.db.Repository
import io.heckel.ntfy.db.Server
import io.heckel.ntfy.util.Log
import io.heckel.ntfy.util.isDarkThemeOn

class ServerListActivity : AppCompatActivity(), AddServerFragment.AddServerListener, NotificationFragment.NotificationSettingsListener {
    private val repository by lazy { (application as Application).repository }
    private val viewModel by viewModels<ServerListViewModel> {
        ServerListViewModelFactory(repository)
    }

    private lateinit var menu: Menu
    private lateinit var serverList: RecyclerView
    private lateinit var emptyView: View
    private lateinit var fab: FloatingActionButton
    private lateinit var adapter: ServerListAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_server_list)

        Log.init(this)
        Log.d(TAG, "Create $this")

        val toolbarLayout = findViewById<AppBarLayout>(R.id.app_bar_drawer)
        val dynamicColors = repository.getDynamicColorsEnabled()
        val darkMode = isDarkThemeOn(this)
        val statusBarColor = Colors.statusBarNormal(this, dynamicColors, darkMode)
        val toolbarTextColor = Colors.toolbarTextColor(this, dynamicColors, darkMode)
        toolbarLayout.setBackgroundColor(statusBarColor)

        val toolbar = toolbarLayout.findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbar)
        toolbar.setTitleTextColor(toolbarTextColor)
        toolbar.overflowIcon?.setTint(toolbarTextColor)
        setSupportActionBar(toolbar)
        title = getString(R.string.server_list_title)

        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars =
            Colors.shouldUseLightStatusBar(dynamicColors, darkMode)

        emptyView = findViewById(R.id.server_list_empty)

        adapter = ServerListAdapter(
            onClick = { server -> onServerClick(server) },
            onLongClick = { server -> onServerLongClick(server) }
        )

        serverList = findViewById(R.id.server_list)
        serverList.adapter = adapter
        serverList.clipToPadding = false
        ViewCompat.setOnApplyWindowInsetsListener(serverList) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(bottom = systemBars.bottom)
            insets
        }

        fab = findViewById(R.id.server_list_fab)
        fab.setOnClickListener { onAddServerClick() }
        ViewCompat.setOnApplyWindowInsetsListener(fab) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val lp = view.layoutParams as androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
            lp.bottomMargin = systemBars.bottom
            view.layoutParams = lp
            insets
        }

        viewModel.servers.observe(this) { servers ->
            if (servers == null) return@observe
            adapter.submitList(servers)
            emptyView.visibility = if (servers.isEmpty()) View.VISIBLE else View.GONE
            serverList.visibility = if (servers.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch(Dispatchers.IO) {
            repository.syncServersFromSubscriptions()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!repository.getGroupByServer()) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        showHideNotificationMenuItems()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_server_list_action_bar, menu)
        this.menu = menu
        showHideNotificationMenuItems()
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.main_menu_notifications_enabled -> {
                onNotificationSettingsClick(enable = false)
                true
            }
            R.id.main_menu_notifications_disabled_forever -> {
                onNotificationSettingsClick(enable = true)
                true
            }
            R.id.main_menu_notifications_disabled_until -> {
                onNotificationSettingsClick(enable = true)
                true
            }
            R.id.main_menu_settings -> {
                startActivity(Intent(this, SettingsActivity::class.java))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showHideNotificationMenuItems() {
        if (!this::menu.isInitialized) return
        val mutedUntilSeconds = repository.getGlobalMutedUntil()
        runOnUiThread {
            val notificationsEnabledItem = menu.findItem(R.id.main_menu_notifications_enabled)
            val notificationsDisabledUntilItem = menu.findItem(R.id.main_menu_notifications_disabled_until)
            val notificationsDisabledForeverItem = menu.findItem(R.id.main_menu_notifications_disabled_forever)
            notificationsEnabledItem?.isVisible = mutedUntilSeconds == 0L
            notificationsDisabledForeverItem?.isVisible = mutedUntilSeconds == 1L
            notificationsDisabledUntilItem?.isVisible = mutedUntilSeconds > 1L
            if (mutedUntilSeconds > 1L) {
                val formattedDate = formatDateShort(mutedUntilSeconds)
                notificationsDisabledUntilItem?.title = getString(R.string.main_menu_notifications_disabled_until, formattedDate)
            }
        }
    }

    private fun onNotificationSettingsClick(enable: Boolean) {
        if (!enable) {
            val notificationFragment = NotificationFragment()
            notificationFragment.show(supportFragmentManager, NotificationFragment.TAG)
        } else {
            onNotificationMutedUntilChanged(Repository.MUTED_UNTIL_SHOW_ALL)
        }
    }

    override fun onNotificationMutedUntilChanged(mutedUntilTimestamp: Long) {
        repository.setGlobalMutedUntil(mutedUntilTimestamp)
        showHideNotificationMenuItems()
        when (mutedUntilTimestamp) {
            0L -> Toast.makeText(this, getString(R.string.notification_dialog_enabled_toast_message), Toast.LENGTH_LONG).show()
            1L -> Toast.makeText(this, getString(R.string.notification_dialog_muted_forever_toast_message), Toast.LENGTH_LONG).show()
            else -> {
                val formattedDate = formatDateShort(mutedUntilTimestamp)
                Toast.makeText(this, getString(R.string.notification_dialog_muted_until_toast_message, formattedDate), Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun onAddServerClick() {
        AddServerFragment.newInstance().show(supportFragmentManager, AddServerFragment.TAG)
    }

    override fun onAddServer(server: Server) {
        viewModel.addServer(server)
    }

    private fun onServerClick(server: Server) {
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_BASE_URL, server.baseUrl)
        }
        startActivity(intent)
    }

    private fun onServerLongClick(server: Server) {
        val options = arrayOf(
            getString(R.string.server_list_rename_title),
            getString(R.string.server_list_delete_title)
        )
        AlertDialog.Builder(this)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showRenameDialog(server)
                    1 -> showDeleteDialog(server)
                }
            }
            .show()
    }

    private fun showRenameDialog(server: Server) {
        val view = layoutInflater.inflate(R.layout.fragment_rename_server, null)
        val nameText: TextInputEditText = view.findViewById(R.id.rename_server_name_text)
        nameText.setText(server.displayName)
        nameText.selectAll()

        AlertDialog.Builder(this)
            .setTitle(R.string.server_list_rename_title)
            .setView(view)
            .setPositiveButton(R.string.server_list_rename_button) { _, _ ->
                val newName = nameText.text?.toString()?.trim()
                if (!newName.isNullOrEmpty()) {
                    viewModel.updateServer(server.copy(displayName = newName))
                }
            }
            .setNegativeButton(R.string.server_list_add_cancel, null)
            .show()
    }

    private fun showDeleteDialog(server: Server) {
        AlertDialog.Builder(this)
            .setTitle(R.string.server_list_delete_title)
            .setMessage(R.string.server_list_delete_message)
            .setPositiveButton(R.string.server_list_delete_button) { _, _ ->
                viewModel.removeServer(server.baseUrl)
            }
            .setNegativeButton(R.string.server_list_delete_cancel, null)
            .show()
    }

    companion object {
        private const val TAG = "NtfyServerList"
    }
}
