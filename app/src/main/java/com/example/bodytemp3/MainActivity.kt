package com.example.bodytemp3

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.example.bodytemp3.nfc.Ntag5NfcReader
import com.example.bodytemp3.nfc.Ntag5SensorState
import com.example.bodytemp3.ui.BioTempApp
import com.example.bodytemp3.ui.BioTempViewModel
import com.example.bodytemp3.ui.theme.BioTempTheme
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity(), NfcAdapter.ReaderCallback {

    private val viewModel: BioTempViewModel by viewModels()
    private val ntag5Reader = Ntag5NfcReader()

    private var nfcAdapter: NfcAdapter? = null
    private val nfcExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val isForeground = AtomicBoolean(false)
    private var activeReadTask: Future<*>? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setRemindersEnabled(true)
        } else {
            viewModel.setRemindersEnabled(false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        nfcAdapter = NfcAdapter.getDefaultAdapter(this)

        setContent {
            BioTempTheme {
                BioTempApp(
                    viewModel = viewModel,
                    onOpenNfcSettings = { openNfcSettings() },
                    onToggleReminders = { enable -> handleReminderToggle(enable) }
                )
            }
        }

        handleNfcIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNfcIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        isForeground.set(true)

        val adapter = nfcAdapter
        when {
            adapter == null -> {
                viewModel.updateSensorState(Ntag5SensorState.NfcUnavailable)
            }

            !adapter.isEnabled -> {
                viewModel.updateSensorState(Ntag5SensorState.NfcDisabled)
            }

            else -> {
                val current = viewModel.uiState.value.sensorState
                if (current is Ntag5SensorState.NfcDisabled || current is Ntag5SensorState.NfcUnavailable) {
                    viewModel.updateSensorState(Ntag5SensorState.WaitingForTag)
                }

                val extras = Bundle().apply {
                    // Delay Android's background presence checks so they do not interrupt
                    // the 50 ms TMP117 I2C one-shot conversion window.
                    putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 5000)
                }
                adapter.enableReaderMode(
                    this,
                    this,
                    NfcAdapter.FLAG_READER_NFC_V or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK,
                    extras
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        isForeground.set(false)
        activeReadTask?.cancel(true)
        activeReadTask = null
        nfcAdapter?.disableReaderMode(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        nfcExecutor.shutdownNow()
    }

    override fun onTagDiscovered(tag: Tag) {
        startContinuousRead(tag)
    }

    private fun handleReminderToggle(enable: Boolean) {
        if (!enable) {
            viewModel.setRemindersEnabled(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.setRemindersEnabled(true)
    }

    private fun handleNfcIntent(intent: Intent?) {
        if (intent == null) return
        val tag: Tag? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }
        if (tag != null) {
            startContinuousRead(tag)
        }
    }

    private fun startContinuousRead(tag: Tag) {
        activeReadTask?.cancel(true)
        activeReadTask = nfcExecutor.submit {
            ntag5Reader.readContinuously(
                tag = tag,
                shouldContinue = { isForeground.get() && !Thread.currentThread().isInterrupted },
                onState = { state -> viewModel.updateSensorState(state) }
            )
        }
    }

    private fun openNfcSettings() {
        try {
            startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                // Device has no wireless settings activity
            }
        }
    }
}
