package com.alvarotc.sleepnfc

import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.alvarotc.sleepnfc.core.isLocked
import com.alvarotc.sleepnfc.ui.theme.ThemeMode
import com.alvarotc.sleepnfc.ui.theme.ThemeStore
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import com.alvarotc.sleepnfc.ui.MainScreen
import com.alvarotc.sleepnfc.ui.theme.SleepTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private var nfc: NfcAdapter? = null
    private val themeStore by lazy { ThemeStore(this) }
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { vm.onNotificationPermissionResult() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nfc = NfcAdapter.getDefaultAdapter(this)
        enableEdgeToEdge()
        setContent {
            val themeMode by themeStore.mode.collectAsState(initial = ThemeMode.SYSTEM)
            SleepTheme(themeMode) {
                val state by vm.ui.collectAsState()
                MainScreen(state, vm, themeMode) { mode -> lifecycleScope.launch { themeStore.set(mode) } }
            }
        }
        askForNotificationsOnLock()
        // Only a fresh launch: not on recreation, not when re-launched from recents history.
        if (savedInstanceState == null) handleNfcIntent(intent)
    }

    /** The lock notification needs the permission on Android 13+: ask when a lock turns on, not at first launch. */
    private fun askForNotificationsOnLock() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.ui.map { it.loaded && it.snapshot.state.isLocked }.distinctUntilChanged().collect { locked ->
                    if (locked && vm.shouldAskNotificationPermission()) {
                        notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNfcIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
        // Reader mode: while the app is open, tags come here instead of the system dispatch.
        nfc?.enableReaderMode(
            this,
            { tag: Tag -> vm.onTag(tag) },
            NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V,
            null,
        )
    }

    override fun onPause() {
        super.onPause()
        nfc?.disableReaderMode(this)
    }

    private fun handleNfcIntent(intent: Intent?) {
        if (intent == null || intent.action != NfcAdapter.ACTION_NDEF_DISCOVERED) return
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val tag = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        } ?: return
        val messages = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)?.filterIsInstance<NdefMessage>()?.toTypedArray()
        }
        // Consume the intent so it can never be replayed.
        setIntent(Intent(this, MainActivity::class.java))
        vm.onTag(tag, NfcCodec.secretFrom(messages?.firstOrNull()))
    }
}
