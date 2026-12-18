package org.thunderdog.challegram.push

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.thunderdog.challegram.service.PushProcessor
import org.thunderdog.challegram.unsorted.AppContext
import org.thunderdog.challegram.unsorted.Settings
import org.unifiedpush.android.connector.MessagingReceiver

import tgx.bridge.PushManagerBridge

class UnifiedPushReceiver : MessagingReceiver() {
  override fun onNewEndpoint(context: Context, endpoint: String, instance: String) {
    if (instance == UnifiedPushHelper.INSTANCE_ID) {
      UnifiedPushHelper.handleNewEndpoint(context, endpoint)
    }
  }

  override fun onRegistrationFailed(context: Context, instance: String) {
    if (instance == UnifiedPushHelper.INSTANCE_ID) {
      UnifiedPushHelper.handleRegistrationFailed("REGISTRATION_FAILED")
    }
  }

  override fun onUnregistered(context: Context, instance: String) {
    if (instance == UnifiedPushHelper.INSTANCE_ID) {
      UnifiedPushHelper.handleRegistrationFailed("UNREGISTERED")
    }
  }

  override fun onMessage(context: Context, message: ByteArray, instance: String) {
    if (instance != UnifiedPushHelper.INSTANCE_ID) {
      return
    }
    val application = context.applicationContext
    val pending = goAsync()
    PushManagerBridge.applicationScope.launch(Dispatchers.IO) {
      AppContext.init(application)
      if (Settings.instance().isUnifiedPushEnabled) {
        PushProcessor(application).processSimplePush()
      }
    }.invokeOnCompletion { pending.finish() }
  }
}
