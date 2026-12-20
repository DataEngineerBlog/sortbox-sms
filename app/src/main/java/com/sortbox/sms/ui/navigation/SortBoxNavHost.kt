package com.sortbox.sms.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sortbox.sms.SortBoxApplication
import com.sortbox.sms.ui.collections.ArchivedScreen
import com.sortbox.sms.ui.collections.BlockedSendersScreen
import com.sortbox.sms.ui.collections.OffersScreen
import com.sortbox.sms.ui.collections.SenderRulesScreen
import com.sortbox.sms.ui.collections.StarredScreen
import com.sortbox.sms.ui.compose.ComposeScreen
import com.sortbox.sms.ui.finance.FinanceScreen
import com.sortbox.sms.ui.finance.FinanceViewModel
import com.sortbox.sms.ui.inbox.HomeInboxScreen
import com.sortbox.sms.ui.inbox.InboxViewModel
import com.sortbox.sms.ui.onboarding.OnboardingScreen
import com.sortbox.sms.ui.reminders.RemindersViewModel
import com.sortbox.sms.ui.search.SearchScreen
import com.sortbox.sms.ui.settings.AutoDeleteSettingsScreen
import com.sortbox.sms.ui.settings.BackupScreen
import com.sortbox.sms.ui.settings.PrivacyPolicyScreen
import com.sortbox.sms.ui.settings.SettingsScreen
import com.sortbox.sms.ui.thread.ThreadScreen
import com.sortbox.sms.ui.thread.ThreadViewModel

@Composable
fun SortBoxNavHost(
    app: SortBoxApplication,
    startInOnboarding: Boolean,
    disclosureAccepted: Boolean,
    isDefaultSms: Boolean,
    isInitialSyncing: Boolean,
    syncProgress: Float,
    pendingThreadId: Long?,
    pendingOpenTab: Int? = null,
    pendingComposeAddress: String?,
    pendingComposeBody: String?,
    onConsumePendingIntent: () -> Unit,
    onAcceptDisclosure: () -> Unit,
    onRequestDefaultSms: () -> Unit
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    val startDestination = if (startInOnboarding) Routes.ONBOARDING else Routes.HOME

    LaunchedEffect(startInOnboarding) {
        if (!startInOnboarding && navController.currentDestination?.route == Routes.ONBOARDING) {
            navController.navigate(Routes.HOME) {
                popUpTo(Routes.ONBOARDING) { inclusive = true }
            }
        }
    }

    LaunchedEffect(pendingThreadId, pendingComposeAddress, pendingComposeBody, startInOnboarding) {
        if (!startInOnboarding) {
            if (pendingThreadId != null && pendingThreadId > 0L) {
                navController.navigate(Routes.thread(pendingThreadId))
                onConsumePendingIntent()
            } else if (!pendingComposeAddress.isNullOrBlank() || !pendingComposeBody.isNullOrBlank()) {
                navController.navigate(Routes.compose(pendingComposeAddress ?: "", pendingComposeBody ?: ""))
                onConsumePendingIntent()
            }
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                disclosureAccepted = disclosureAccepted,
                isDefaultSms = isDefaultSms,
                isSyncing = isInitialSyncing,
                syncProgress = syncProgress,
                onAcceptDisclosure = onAcceptDisclosure,
                onRequestDefaultSms = onRequestDefaultSms,
                onOpenPrivacyPolicy = { navController.navigate(Routes.PRIVACY) }
            )
        }

        composable(Routes.HOME) {
            val inboxVm: InboxViewModel = viewModel(factory = InboxViewModel.Factory(app.repository))
            val remindersVm: RemindersViewModel = viewModel(factory = RemindersViewModel.Factory(app.repository))
            val financeVm: FinanceViewModel = viewModel(factory = FinanceViewModel.Factory(app.repository))
            HomeInboxScreen(
                repository = app.repository,
                inboxViewModel = inboxVm,
                remindersViewModel = remindersVm,
                financeViewModel = financeVm,
                isDefaultSms = isDefaultSms,
                requestedTab = pendingOpenTab,
                onTabRequestHandled = onConsumePendingIntent,
                onRequestDefaultSms = onRequestDefaultSms,
                onOpenThread = { navController.navigate(Routes.thread(it)) },
                onOpenCompose = { navController.navigate(Routes.compose()) },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenFinance = { navController.navigate(Routes.FINANCE) },
                onOpenOffers = { navController.navigate(Routes.OFFERS) },
                onOpenStarred = { navController.navigate(Routes.STARRED) },
                onOpenArchived = { navController.navigate(Routes.ARCHIVED) },
                onOpenBlocked = { navController.navigate(Routes.BLOCKED) },
                onOpenRules = { navController.navigate(Routes.RULES) },
                onOpenAutoDelete = { navController.navigate(Routes.AUTO_DELETE) },
                onOpenBackup = { navController.navigate(Routes.BACKUP) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenPrivacy = { navController.navigate(Routes.PRIVACY) }
            )
        }

        composable(
            route = Routes.THREAD,
            arguments = listOf(navArgument("threadId") { type = NavType.LongType })
        ) { entry ->
            val threadId = entry.arguments?.getLong("threadId") ?: return@composable
            val vm: ThreadViewModel = viewModel(factory = ThreadViewModel.Factory(context, threadId, app.repository))
            ThreadScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onForward = { text -> navController.navigate(Routes.compose(body = text)) }
            )
        }

        composable(
            route = Routes.COMPOSE,
            arguments = listOf(
                navArgument("address") { type = NavType.StringType; defaultValue = "" },
                navArgument("body") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val address = entry.arguments?.getString("address") ?: ""
            val body = entry.arguments?.getString("body") ?: ""
            ComposeScreen(
                repository = app.repository,
                initialAddress = address,
                initialBody = body,
                onBack = { navController.popBackStack() },
                onThreadCreated = { threadId ->
                    navController.popBackStack()
                    navController.navigate(Routes.thread(threadId))
                }
            )
        }

        composable(Routes.SEARCH) {
            SearchScreen(
                repository = app.repository,
                onBack = { navController.popBackStack() },
                onOpenThread = { navController.navigate(Routes.thread(it)) }
            )
        }

        composable(Routes.FINANCE) {
            val financeVm: FinanceViewModel = viewModel(factory = FinanceViewModel.Factory(app.repository))
            FinanceScreen(
                viewModel = financeVm,
                onBack = { navController.popBackStack() },
                onOpenThread = { navController.navigate(Routes.thread(it)) }
            )
        }

        composable(Routes.STARRED) {
            StarredScreen(
                repository = app.repository,
                onBack = { navController.popBackStack() },
                onOpenThread = { navController.navigate(Routes.thread(it)) }
            )
        }

        composable(Routes.ARCHIVED) {
            ArchivedScreen(
                repository = app.repository,
                onBack = { navController.popBackStack() },
                onOpenThread = { navController.navigate(Routes.thread(it)) }
            )
        }

        composable(Routes.BLOCKED) {
            BlockedSendersScreen(
                repository = app.repository,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.OFFERS) {
            OffersScreen(
                repository = app.repository,
                onBack = { navController.popBackStack() },
                onOpenThread = { navController.navigate(Routes.thread(it)) }
            )
        }

        composable(Routes.RULES) {
            SenderRulesScreen(
                repository = app.repository,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                preferences = app.userPreferences,
                repository = app.repository,
                onBack = { navController.popBackStack() },
                onOpenAutoDelete = { navController.navigate(Routes.AUTO_DELETE) },
                onOpenBackup = { navController.navigate(Routes.BACKUP) },
                onOpenRules = { navController.navigate(Routes.RULES) },
                onOpenPrivacy = { navController.navigate(Routes.PRIVACY) }
            )
        }

        composable(Routes.AUTO_DELETE) {
            AutoDeleteSettingsScreen(
                preferences = app.userPreferences,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.BACKUP) {
            BackupScreen(
                backupRepository = app.backupRepository,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.PRIVACY) {
            PrivacyPolicyScreen(onBack = { navController.popBackStack() })
        }
    }
}
