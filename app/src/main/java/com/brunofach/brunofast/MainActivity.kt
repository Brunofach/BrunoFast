package com.brunofach.brunofast

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import com.brunofach.brunofast.data.Repository
import com.brunofach.brunofast.notify.Notifier
import com.brunofach.brunofast.ui.BrunoFastTheme
import com.brunofach.brunofast.ui.DisclaimerScreen
import com.brunofach.brunofast.ui.FastScreen
import com.brunofach.brunofast.ui.ProfileForm
import com.brunofach.brunofast.ui.SettingsScreen
import com.brunofach.brunofast.ui.StatsScreen
import com.brunofach.brunofast.ui.TodayScreen
import com.brunofach.brunofast.ui.WeightScreen
import kotlin.math.abs

class MainActivity : ComponentActivity(), SensorEventListener {

    private lateinit var repo: Repository
    private var sensorManager: SensorManager? = null
    private var stepSensor: Sensor? = null
    private var stepPermission = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repo = Repository.get(this)
        Notifier.createChannels(this)
        sensorManager = getSystemService(SensorManager::class.java)
        stepSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        stepPermission.value = hasStepPermission()

        setContent {
            BrunoFastTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    App(
                        repo = repo,
                        hasStepSensor = stepSensor != null,
                        stepPermissionGranted = stepPermission.value,
                        onStepPermissionResult = { granted ->
                            stepPermission.value = granted
                            if (granted) startSteps()
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        stepPermission.value = hasStepPermission()
        startSteps()
    }

    override fun onPause() {
        super.onPause()
        sensorManager?.unregisterListener(this)
    }

    private fun hasStepPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) ==
            PackageManager.PERMISSION_GRANTED

    private fun startSteps() {
        val s = stepSensor ?: return
        if (!hasStepPermission() || repo.current.profile == null) return
        sensorManager?.unregisterListener(this)
        sensorManager?.registerListener(this, s, SensorManager.SENSOR_DELAY_NORMAL)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_STEP_COUNTER) {
            val v = event.values[0]
            if (abs(v - repo.current.stepLastSensorValue) >= 1f) repo.onStepSensor(v)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

private enum class Tab(val label: String, val icon: ImageVector) {
    FAST("Digiuno", Icons.Filled.Home),
    TODAY("Oggi", Icons.Filled.DateRange),
    WEIGHT("Peso", Icons.Filled.Favorite),
    STATS("Statistiche", Icons.AutoMirrored.Filled.List),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun App(
    repo: Repository,
    hasStepSensor: Boolean,
    stepPermissionGranted: Boolean,
    onStepPermissionResult: (Boolean) -> Unit,
) {
    val state by repo.state.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current

    var disclaimerAccepted by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(Tab.FAST) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var editingProfile by rememberSaveable { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val stepLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onStepPermissionResult(granted)
    }

    fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun requestSteps() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            stepLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        } else onStepPermissionResult(true)
    }

    val profile = state.profile

    // ----- primo avvio -----
    if (profile == null) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            if (!disclaimerAccepted) {
                DisclaimerScreen(onAccept = { disclaimerAccepted = true })
            } else {
                ProfileForm(
                    initial = null,
                    currentWeightOverride = null,
                    title = "Il tuo profilo",
                    saveLabel = "Inizia",
                    onSave = { p, _ ->
                        repo.saveProfile(p)
                        requestNotifications()
                        Notifier.rescheduleAll(context)
                    },
                )
            }
        }
        return
    }

    BackHandler(enabled = showSettings || editingProfile) {
        if (editingProfile) editingProfile = false else showSettings = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            editingProfile -> "Modifica profilo"
                            showSettings -> "Impostazioni"
                            else -> if (tab == Tab.FAST) "BrunoFast" else tab.label
                        }
                    )
                },
                navigationIcon = {
                    if (showSettings || editingProfile) {
                        IconButton(onClick = { if (editingProfile) editingProfile = false else showSettings = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                        }
                    }
                },
                actions = {
                    if (!showSettings && !editingProfile) {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Filled.Settings, contentDescription = "Impostazioni")
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!showSettings && !editingProfile) {
                NavigationBar {
                    Tab.values().forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when {
                editingProfile -> ProfileForm(
                    initial = profile,
                    currentWeightOverride = state.currentWeight,
                    title = "Profilo e obiettivo",
                    saveLabel = "Salva",
                    onSave = { p, w ->
                        repo.update { it.copy(profile = p) }
                        val cur = repo.current.currentWeight
                        if (cur == null || abs(cur - w) > 0.05) repo.addWeight(w)
                        editingProfile = false
                        Notifier.rescheduleAll(context)
                    },
                    onCancel = { editingProfile = false },
                )
                showSettings -> SettingsScreen(
                    state = state,
                    repo = repo,
                    onEditProfile = { editingProfile = true },
                    onRequestNotificationPermission = { requestNotifications() },
                )
                else -> when (tab) {
                    Tab.FAST -> FastScreen(state, repo)
                    Tab.TODAY -> TodayScreen(
                        state = state,
                        repo = repo,
                        hasStepSensor = hasStepSensor,
                        stepPermissionGranted = stepPermissionGranted,
                        onRequestStepPermission = { requestSteps() },
                    )
                    Tab.WEIGHT -> WeightScreen(state, repo)
                    Tab.STATS -> StatsScreen(state)
                }
            }
        }
    }
}
