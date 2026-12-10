package com.ehmarquez.ehlauncher

import android.app.role.RoleManager
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.ehmarquez.ehlauncher.ui.LauncherRoot
import com.ehmarquez.ehlauncher.ui.LauncherTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private val setup by lazy { getSharedPreferences("setup", MODE_PRIVATE) }

    // Counts how often the user said no, so the prompt stops after two refusals.
    private val roleRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != RESULT_OK) {
            setup.edit().putInt(KEY_DECLINES, setup.getInt(KEY_DECLINES, 0) + 1).apply()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LauncherTheme {
                LauncherRoot(viewModel)
            }
        }
        if (savedInstanceState == null) askToBeHomeApp()
    }

    /**
     * On a fresh start while another launcher is the default, ask to become the home app with
     * Android's own dialog. If that dialog is unavailable, open the Home app settings instead.
     */
    private fun askToBeHomeApp() {
        val roles = getSystemService(RoleManager::class.java)
        if (roles.isRoleHeld(RoleManager.ROLE_HOME)) return
        if (setup.getInt(KEY_DECLINES, 0) >= MAX_DECLINES) return
        val intent = if (roles.isRoleAvailable(RoleManager.ROLE_HOME)) {
            roles.createRequestRoleIntent(RoleManager.ROLE_HOME)
        } else {
            Intent(Settings.ACTION_HOME_SETTINGS)
        }
        runCatching { roleRequest.launch(intent) }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onHome()
    }

    // Pressing Home while the launcher is already showing delivers a new intent.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.onHome()
    }

    private companion object {
        const val KEY_DECLINES = "role_declines"
        const val MAX_DECLINES = 2
    }
}
