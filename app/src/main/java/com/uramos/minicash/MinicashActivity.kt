package com.uramos.minicash

import com.uramos.minicash.data.Ledger
import com.uramos.minicash.i18n.AppStrings
import com.uramos.minicash.R
import com.uramos.minicash.ui.utils.applyRefreshRateLimit
import com.uramos.minicash.widget.updateMinicashWidgets
import androidx.compose.runtime.LaunchedEffect
import android.view.WindowManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.uramos.minicash.ui.screens.settings.UpdateDialog
import com.uramos.minicash.ui.screens.settings.appVersionName
import androidx.appcompat.app.AppCompatActivity
import android.os.SystemClock
import com.uramos.minicash.ui.security.LockScreen
import com.uramos.minicash.ui.security.canUseAppLock
import com.uramos.minicash.ui.security.showAppLockPrompt
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.room.Room
import com.uramos.minicash.data.local.MinicashDatabase
import com.uramos.minicash.data.local.backup.AutoBackupManager
import com.uramos.minicash.data.preferences.UserPreferences
import com.uramos.minicash.data.preferences.effectiveIcon
import java.time.LocalDate
import com.uramos.minicash.ui.navigation.MainScreen
import com.uramos.minicash.ui.screens.budget.BudgetViewModel
import com.uramos.minicash.ui.screens.credits.CreditsViewModel
import com.uramos.minicash.ui.screens.home.HomeViewModel
import com.uramos.minicash.ui.screens.onboarding.OnboardingScreen
import com.uramos.minicash.ui.screens.onboarding.OnboardingViewModel
import com.uramos.minicash.ui.screens.reports.ReportsViewModel
import com.uramos.minicash.ui.screens.settings.SettingsViewModel
import com.uramos.minicash.ui.screens.transactions.TransactionsViewModel
import com.uramos.minicash.ui.theme.MinicashTheme
import com.uramos.minicash.ui.transactions.AddTransactionViewModel
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

// AppCompatActivity (que ya es una FragmentActivity) sirve al diálogo biométrico del sistema y al cambio de idioma por app
class MinicashActivity : AppCompatActivity() {

    private val session: AppSessionViewModel by viewModels()
    private val updates: UpdateViewModel by viewModels {
        viewModelFactory { initializer { UpdateViewModel(UserPreferences(applicationContext), appVersionName(applicationContext)) } }
    }
    private var promptShowing = false
    private var openingOtherScreen = false
    private lateinit var db: MinicashDatabase
    private lateinit var userPreferences: UserPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        // El splash se queda hasta saber si la app arranca bloqueada, para no mostrar un destello de otra pantalla
        installSplashScreen().setKeepOnScreenCondition { session.lockStatus == LockStatus.CHECKING }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Solo al abrirla de verdad: al recrearse (o al volver desde Recientes) el intent sigue trayendo el atajo ya atendido
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
            session.pendingShortcut = intent.extractShortcutAction()
        }

        db = MinicashDatabase.getDatabase(applicationContext)

        userPreferences = UserPreferences(applicationContext)

        // Una sola lectura bloqueante del tema, mientras el sistema aún muestra el splash: así el primer cuadro
        // ya sale con el color y la barra configurados y no hay un destello con los valores predeterminados.
        val themeSnapshot = runBlocking { userPreferences.themeSnapshot() }

        lifecycleScope.launch(Dispatchers.IO) {
            com.uramos.minicash.data.worker.CreditPaymentScheduler.schedule(
                applicationContext,
                userPreferences.creditReminderHour.first(),
                userPreferences.creditReminderMinute.first()
            )
            val enabled = userPreferences.dailyReminderEnabled.first()
            if (enabled) {
                val hour = userPreferences.dailyReminderHour.first()
                val minute = userPreferences.dailyReminderMinute.first()
                com.uramos.minicash.data.worker.ReminderScheduler.scheduleDailyReminder(applicationContext, hour, minute)
            }
        }

        // Los ViewModels se conservan al girar la pantalla. La clave lleva el idioma: algunos guardan textos ya
        // traducidos y al cambiarlo deben crearse de nuevo.
        val ledger = Ledger(db)
        val factory = viewModelFactory {
            initializer {
                OnboardingViewModel(
                    accountDao = db.accountDao(),
                    categoryDao = db.categoryDao(),
                    userPreferences = userPreferences
                )
            }
            initializer {
                HomeViewModel(
                    ledger = ledger,
                    accountDao = db.accountDao(),
                    transactionDao = db.transactionDao(),
                    categoryDao = db.categoryDao(),
                    userPreferences = userPreferences
                )
            }
            initializer {
                AddTransactionViewModel(
                    ledger = ledger,
                    accountDao = db.accountDao(),
                    categoryDao = db.categoryDao(),
                    transactionDao = db.transactionDao()
                )
            }
            initializer {
                TransactionsViewModel(
                    ledger = ledger,
                    transactionDao = db.transactionDao(),
                    accountDao = db.accountDao(),
                    categoryDao = db.categoryDao(),
                    userPreferences = userPreferences
                )
            }
            initializer {
                BudgetViewModel(
                    ledger = ledger,
                    budgetDao = db.budgetDao(),
                    accountDao = db.accountDao(),
                    transactionDao = db.transactionDao(),
                    categoryDao = db.categoryDao()
                )
            }
            initializer {
                CreditsViewModel(
                    creditDao = db.creditDao(),
                    accountDao = db.accountDao(),
                    transactionDao = db.transactionDao(),
                    creditInstitutionDao = db.creditInstitutionDao(),
                    database = db
                )
            }
            initializer {
                ReportsViewModel(transactionDao = db.transactionDao(), categoryDao = db.categoryDao())
            }
            initializer {
                SettingsViewModel(
                    accountDao = db.accountDao(),
                    categoryDao = db.categoryDao(),
                    userPreferences = userPreferences,
                    database = db,
                    initialNavBarStyle = themeSnapshot.navBarStyle
                )
            }
        }
        val provider = ViewModelProvider(this, factory)
        val language = resources.configuration.locales[0].toLanguageTag()
        fun <T : ViewModel> retained(type: Class<T>): T = provider["$language:${type.name}", type]

        val onboardingViewModel = retained(OnboardingViewModel::class.java)
        val homeViewModel = retained(HomeViewModel::class.java)
        val addTransactionViewModel = retained(AddTransactionViewModel::class.java)
        val transactionsViewModel = retained(TransactionsViewModel::class.java)
        val budgetViewModel = retained(BudgetViewModel::class.java)
        val creditsViewModel = retained(CreditsViewModel::class.java)
        val reportsViewModel = retained(ReportsViewModel::class.java)
        val settingsViewModel = retained(SettingsViewModel::class.java)

        setContent {
            val themeMode by userPreferences.themeMode.collectAsStateWithLifecycle(initialValue = themeSnapshot.themeMode)
            val fontPreference by userPreferences.fontPreference.collectAsStateWithLifecycle(initialValue = themeSnapshot.fontPreference)
            val useDynamicColor by userPreferences.useDynamicColor.collectAsStateWithLifecycle(initialValue = themeSnapshot.useDynamicColor)
            val isAmoledMode by userPreferences.isAmoledMode.collectAsStateWithLifecycle(initialValue = themeSnapshot.isAmoledMode)
            val hideInRecents by userPreferences.hideInRecents.collectAsStateWithLifecycle(initialValue = false)
            // FLAG_SECURE oculta la vista previa en multitarea; como efecto secundario también bloquea las capturas
            LaunchedEffect(hideInRecents) {
                if (hideInRecents) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            val refreshRateLimit by userPreferences.refreshRateLimit.collectAsStateWithLifecycle(initialValue = 0)
            LaunchedEffect(refreshRateLimit) { applyRefreshRateLimit(window, refreshRateLimit) }
            val accentColorHex by userPreferences.accentColorHex.collectAsStateWithLifecycle(initialValue = themeSnapshot.accentColorHex)

            MinicashTheme(
                themeMode = themeMode,
                dynamicColor = useDynamicColor,
                isAmoledMode = isAmoledMode,
                accentColorHex = accentColorHex,
                fontPreference = fontPreference
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    // Con el bloqueo activo la app no se compone hasta desbloquear: no queda ningún dato en pantalla
                    if (session.lockStatus != LockStatus.UNLOCKED) {
                        LockScreen(
                            showUnlock = session.lockStatus == LockStatus.LOCKED,
                            onUnlock = { requestUnlock() }
                        )
                    } else AppNavigation(
                        shortcutAction = session.pendingShortcut,
                        onShortcutActionHandled = { session.pendingShortcut = null },
                        userPreferences = userPreferences,
                        onboardingViewModel = onboardingViewModel,
                        homeViewModel = homeViewModel,
                        addTransactionViewModel = addTransactionViewModel,
                        transactionsViewModel = transactionsViewModel,
                        budgetViewModel = budgetViewModel,
                        creditsViewModel = creditsViewModel,
                        reportsViewModel = reportsViewModel,
                        settingsViewModel = settingsViewModel,
                        updates = updates
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        checkAutoBackup()
        evaluateLock()
    }

    override fun onResume() {
        super.onResume()
        openingOtherScreen = false
        // Si se abrió con un atajo, la persona va a anotar algo: la sugerencia espera a otra ocasión
        if (session.pendingShortcut == null) updates.checkOnOpen()
    }

    /** Decide si hace falta bloquear al volver a la app; si ya está bloqueada se queda así hasta desbloquear. */
    private fun evaluateLock() {
        if (session.lockStatus == LockStatus.LOCKED) {
            requestUnlock()
            return
        }
        lifecycleScope.launch {
            val enabled = userPreferences.appLockEnabled.first()
            val timeout = userPreferences.appLockTimeoutMinutes.first()
            // Si el teléfono ya no tiene bloqueo de pantalla configurado no se puede pedir nada: se deja entrar
            val canLock = enabled && canUseAppLock(this@MinicashActivity)
            session.onReturn(enabled, canLock, timeout, SystemClock.elapsedRealtime())
            if (session.lockStatus == LockStatus.LOCKED) requestUnlock()
        }
    }

    private fun requestUnlock() {
        if (promptShowing) return
        promptShowing = true
        showAppLockPrompt(
            activity = this,
            title = "Minicash",
            subtitle = AppStrings.get(R.string.lock_prompt_sub),
            onSuccess = {
                promptShowing = false
                session.lockStatus = LockStatus.UNLOCKED
            },
            onFailure = { promptShowing = false }
        )
    }

    // Abrir otra pantalla desde aquí (selector de archivos, instalador) también detiene la actividad
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        openingOtherScreen = true
        super.startActivityForResult(intent, requestCode, options)
    }

    override fun onStop() {
        super.onStop()
        updateAppIcon()
        session.onStop(isChangingConfigurations, SystemClock.elapsedRealtime())
        checkAutoBackup()
        // Al salir de la app los datos pudieron cambiar: se refrescan los widgets de la pantalla de inicio
        updateMinicashWidgets(applicationContext)
    }

    /** El cambio de ícono se hace al salir: Android puede cerrar la app al deshabilitar el alias en uso. */
    private fun updateAppIcon() {
        if (isChangingConfigurations || openingOtherScreen || !::userPreferences.isInitialized) return
        // Lectura bloqueante: debe aplicarse antes de que el sistema congele el proceso en segundo plano
        val icon = runBlocking {
            effectiveIcon(userPreferences.appIcon.first(), userPreferences.seasonalIcon.first(), LocalDate.now())
        }
        applyAppIcon(this, icon)
    }

    private fun checkAutoBackup() {
        if (::db.isInitialized && ::userPreferences.isInitialized) {
            lifecycleScope.launch(Dispatchers.IO) {
                AutoBackupManager.checkAndTriggerAutoBackup(
                    context = applicationContext,
                    database = db,
                    userPreferences = userPreferences
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        session.pendingShortcut = intent.extractShortcutAction()
    }

    private fun Intent?.extractShortcutAction(): String? {
        if (this == null) return null
        return when (action) {
            "com.uramos.minicash.ACTION_NEW_EXPENSE" -> "EXPENSE"
            "com.uramos.minicash.ACTION_NEW_INCOME" -> "INCOME"
            "com.uramos.minicash.ACTION_NEW_TRANSFER" -> "TRANSFER"
            else -> getStringExtra("shortcut_action")
        }
    }
}

@Composable
fun AppNavigation(
    shortcutAction: String? = null,
    onShortcutActionHandled: () -> Unit = {},
    userPreferences: UserPreferences,
    onboardingViewModel: OnboardingViewModel,
    homeViewModel: HomeViewModel,
    addTransactionViewModel: AddTransactionViewModel,
    transactionsViewModel: TransactionsViewModel,
    budgetViewModel: BudgetViewModel,
    creditsViewModel: CreditsViewModel,
    reportsViewModel: ReportsViewModel,
    settingsViewModel: SettingsViewModel,
    updates: UpdateViewModel
) {
    val isOnboardingCompleted by remember { userPreferences.isOnboardingCompleted }
        .collectAsStateWithLifecycle(initialValue = null)
    val userName by remember { userPreferences.userName }
        .collectAsStateWithLifecycle(initialValue = "")

    when (isOnboardingCompleted) {
        null -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        false -> {
            OnboardingScreen(
                viewModel = onboardingViewModel,
                onFinished = {}
            )
        }
        true -> {
            val notificationsNeeded by settingsViewModel.notificationsNeeded.collectAsStateWithLifecycle()
            val notificationPermissionAsked by settingsViewModel.notificationPermissionAsked.collectAsStateWithLifecycle()
            com.uramos.minicash.ui.utils.RequestNotificationPermissionOnce(
                needed = notificationsNeeded,
                alreadyAsked = notificationPermissionAsked,
                onAsked = settingsViewModel::markNotificationPermissionAsked
            )
            MainScreen(
                userName = userName,
                shortcutAction = shortcutAction,
                onShortcutActionHandled = onShortcutActionHandled,
                homeViewModel = homeViewModel,
                addTransactionViewModel = addTransactionViewModel,
                transactionsViewModel = transactionsViewModel,
                budgetViewModel = budgetViewModel,
                creditsViewModel = creditsViewModel,
                reportsViewModel = reportsViewModel,
                settingsViewModel = settingsViewModel
            )
            val context = LocalContext.current
            val suggested by updates.suggested.collectAsStateWithLifecycle()
            suggested?.let { release ->
                UpdateDialog(
                    release = release,
                    onLater = updates::later,
                    onFinished = updates::close,
                    onMessage = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                )
            }
        }
    }
}
