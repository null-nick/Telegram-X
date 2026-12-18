package org.thunderdog.challegram.push

import android.content.Context
import tgx.bridge.DeviceTokenRetriever
import tgx.bridge.TokenRetrieverListener

class UnifiedPushDeviceTokenRetriever : DeviceTokenRetriever("unifiedpush") {
  override fun isAvailable(context: Context) = true

  override fun performInitialization(context: Context) = true

  override fun fetchDeviceToken(context: Context, listener: TokenRetrieverListener) {
    UnifiedPushHelper.requestRegistration(context, listener)
  }
}
