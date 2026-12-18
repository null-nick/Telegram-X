package org.thunderdog.challegram.push

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import org.drinkless.tdlib.TdApi
import org.thunderdog.challegram.BaseApplication
import org.thunderdog.challegram.Log
import org.thunderdog.challegram.telegram.CallProblems
import org.thunderdog.challegram.telegram.Tdlib
import org.thunderdog.challegram.telegram.TdlibManager
import org.thunderdog.challegram.telegram.TdlibSettingsManager
import org.thunderdog.challegram.unsorted.AppContext
import org.thunderdog.challegram.unsorted.Settings
import org.unifiedpush.android.connector.UnifiedPush
import tgx.bridge.TokenRetrieverListener

object UnifiedPushHelper {
  enum class Status {
    OFF,
    MISSING_DISTRIBUTOR,
    PENDING,
    READY
  }

  data class UnifiedPushState(
    val status: Status,
    val distributorName: String? = null,
    val distributorPackage: String? = null
  )

  enum class BatteryStatus {
    OPTIMIZED,
    EXEMPT,
    RESTRICTED,
    UNKNOWN
  }

  fun batteryStatus(context: Context, packageName: String?): BatteryStatus {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || packageName.isNullOrEmpty()) {
      return BatteryStatus.UNKNOWN
    }
    return try {
      // Android only exposes the background restriction of the calling app.
      if (packageName == context.packageName && CallProblems.isBackgroundRestricted(context)) {
        return BatteryStatus.RESTRICTED
      }
      val power = context.getSystemService(PowerManager::class.java) ?: return BatteryStatus.UNKNOWN
      if (power.isIgnoringBatteryOptimizations(packageName)) {
        BatteryStatus.EXEMPT
      } else {
        BatteryStatus.OPTIMIZED
      }
    } catch (_: SecurityException) {
      BatteryStatus.UNKNOWN
    }
  }

  const val INSTANCE_ID = "default"
  private val main = Handler(Looper.getMainLooper())
  private val pending = mutableListOf<TokenRetrieverListener>()
  private val timeout = Runnable { handleRegistrationFailed("REGISTRATION_TIMEOUT") }

  fun state(context: Context, tdlib: Tdlib): UnifiedPushState {
    if (!Settings.instance().isUnifiedPushEnabled) {
      return UnifiedPushState(Status.OFF)
    }
    val distributor = UnifiedPush.getSavedDistributor(context)
    if (distributor.isNullOrEmpty() || distributor !in availableDistributors(context)) {
      return UnifiedPushState(Status.MISSING_DISTRIBUTOR)
    }
    val token = tdlib.context().token
    val registered = token is TdApi.DeviceTokenSimplePush &&
      distributor == UnifiedPush.getAckDistributor(context) &&
      TdlibSettingsManager.checkRegisteredDeviceToken(
        tdlib.id(),
        tdlib.myUserId(),
        token,
        null,
        true
      )
    return UnifiedPushState(
      if (registered) Status.READY else Status.PENDING,
      resolveDistributorName(context, distributor),
      distributor
    )
  }

  fun requestRegistration(context: Context, listener: TokenRetrieverListener) {
    // Serialize retrieval with distributor broadcasts and changes made in settings.
    main.post {
      if (!Settings.instance().isUnifiedPushEnabled) {
        listener.onTokenRetrievalError("DISABLED", null)
        return@post
      }
      pending.add(listener)
      if (pending.size > 1) {
        return@post
      }
      try {
        val distributors = availableDistributors(context)
        val selected = UnifiedPush.getSavedDistributor(context)
        if (distributors.isEmpty() || !selected.isNullOrEmpty() && selected !in distributors) {
          handleRegistrationFailed("NO_DISTRIBUTOR")
          return@post
        }
        if (selected.isNullOrEmpty()) {
          UnifiedPush.saveDistributor(context, distributors.first())
        }
        main.postDelayed(timeout, 30_000)
        UnifiedPush.registerApp(context, INSTANCE_ID, ArrayList(), "Telegram X")
      } catch (error: Exception) {
        handleRegistrationFailed("REGISTER_FAILED", error)
      }
    }
  }

  private fun takeListeners(): List<TokenRetrieverListener> {
    main.removeCallbacks(timeout)
    return pending.toList().also { pending.clear() }
  }

  fun handleNewEndpoint(context: Context, endpoint: String) {
    if (!Settings.instance().isUnifiedPushEnabled) {
      return
    }
    val uri = Uri.parse(endpoint)
    if (uri.scheme != "https" || uri.host.isNullOrEmpty() ||
        UnifiedPush.getAckDistributor(context).isNullOrEmpty()) {
      handleRegistrationFailed("INVALID_ENDPOINT")
      return
    }
    val token = TdApi.DeviceTokenSimplePush(endpoint)
    TdlibManager.instance().setDeviceToken(token)
    takeListeners().forEach { it.onTokenRetrievalSuccess(token) }
  }

  fun handleRegistrationFailed(reason: String, error: Throwable? = null) {
    if (Settings.instance().isUnifiedPushEnabled) {
      Log.w("UnifiedPush registration failed: %s", reason)
      changeProvider(AppContext.get(), null, reason, error)
    }
  }

  @JvmOverloads
  fun changeProvider(
    context: Context,
    distributor: String?,
    reason: String = "DISABLED",
    error: Throwable? = null
  ) {
    val application = context.applicationContext
    val listeners = takeListeners()
    val settings = Settings.instance()
    try {
      if (settings.isUnifiedPushEnabled) {
        UnifiedPush.unregisterApp(application, INSTANCE_ID)
      }
      if (distributor != null) {
        UnifiedPush.saveDistributor(application, distributor)
      }
      settings.isUnifiedPushEnabled = distributor != null
    } catch (exception: Exception) {
      Log.e("UnifiedPush distributor change failed", exception)
      settings.isUnifiedPushEnabled = false
    }
    TdlibManager.instance().refreshPushProvider()
    (application as? BaseApplication)?.configurePushProvider()
    listeners.forEach { it.onTokenRetrievalError(reason, error) }
  }

  fun resolveDistributorName(context: Context, packageName: String?): String? {
    if (packageName.isNullOrEmpty()) {
      return null
    }
    return try {
      val info = context.packageManager.getApplicationInfo(packageName, 0)
      context.packageManager.getApplicationLabel(info).toString()
    } catch (_: Throwable) {
      packageName
    }
  }

  fun availableDistributors(context: Context): List<String> = try {
    UnifiedPush.getDistributors(context.applicationContext, ArrayList())
  } catch (t: Exception) {
    Log.e("UnifiedPush getDistributors failed", t)
    emptyList()
  }
}
