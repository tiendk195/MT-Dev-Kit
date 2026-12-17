package com.jarves.mh

import android.content.Context
import android.os.Bundle
import android.content.ComponentCallbacks2
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.LayoutDirection.Ltr
import androidx.compose.ui.unit.LayoutDirection.Rtl
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarves.mh.ui.AppLock
import com.jarves.mh.ui.AppLockScreen
import com.jarves.mh.ui.AppStrings
import com.jarves.mh.ui.LocaleHelper
import com.jarves.mh.ui.MainViewModel
import com.jarves.mh.ui.PocketDevApp
import com.jarves.mh.ui.RecoveryScreen
import android.content.Intent
import com.jarves.mh.runtime.ApprovalActionBus
import com.jarves.mh.runtime.ApprovalNotifications
import com.jarves.mh.ui.theme.AppThemeMode
import com.jarves.mh.ui.theme.PocketTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var appliedLanguageCode: String? = null

    // Apply the in-app language to the Activity itself, not only to the Compose tree:
    // dialogs, dropdown menus and popups get their own window whose context is the Activity.
    override fun attachBaseContext(newBase: Context) {
        appliedLanguageCode = AppStrings.languageCode(newBase)
        super.attachBaseContext(AppStrings.context(newBase))
    }
    private val mainViewModel: MainViewModel by viewModels()
    private var inRecovery = false

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                if (mainViewModel.appLockEnabled) AppLock.lock()
            }
        })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        CrashGuard.install(this)
        if (savedInstanceState == null) CrashGuard.onLaunch(this)
        super.onCreate(savedInstanceState)
        handleApprovalIntent(intent)
        enableEdgeToEdge()
        if (CrashGuard.shouldShowRecovery(this)) {
            inRecovery = true
            setContent {
                PocketTheme(themeMode = AppThemeMode.DARK) {
                    RecoveryScreen(onTryAgain = {
                        CrashGuard.markHealthy(this)
                        inRecovery = false
                        recreate()
                    })
                }
            }
            return
        }
        setContent {
            LaunchedEffect(Unit) {
                delay(CrashGuard.HEALTHY_AFTER_MILLIS)
                CrashGuard.markHealthy(this@MainActivity)
            }
            val vm = mainViewModel
            val state by vm.state.collectAsStateWithLifecycle()
            LaunchedEffect(state.languageCode) {
                if (state.languageCode != appliedLanguageCode) recreate()
            }
            val context = LocalContext.current
            val localizedContext = remember(state.languageCode, context) {
                LocaleHelper.applyLanguage(context, state.languageCode)
            }
            val localizedConfiguration = localizedContext.resources.configuration
            val layoutDirection: LayoutDirection =
                if (localizedConfiguration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL) Rtl else Ltr
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfiguration,
                LocalLayoutDirection provides layoutDirection,
                LocalActivityResultRegistryOwner provides this,
            ) {
                val appLocked by AppLock.locked.collectAsStateWithLifecycle()
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(
                        baseDensity.density,
                        baseDensity.fontScale * state.appFontScale,
                    ),
                ) {
                    PocketTheme(themeMode = state.themeMode) {
                        Box {
                            PocketDevApp(vm)
                            if (appLocked) AppLockScreen()
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleApprovalIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        ApprovalNotifications.cancel(this)
    }

    private fun handleApprovalIntent(intent: Intent?) {
        when (intent?.getStringExtra(ApprovalNotifications.EXTRA_APPROVAL_ACTION)) {
            "allow" -> ApprovalActionBus.offer(true)
            "deny" -> ApprovalActionBus.offer(false)
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!inRecovery && level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            mainViewModel.releaseMemoryCaches()
        }
    }
}
