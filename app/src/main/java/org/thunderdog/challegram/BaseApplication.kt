/*
 * This file is a part of Telegram X
 * Copyright © 2014 (tgx-android@pm.me)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 *
 * File created on 05/04/2015 at 08:53
 */
package org.thunderdog.challegram

import android.content.Context
import androidx.work.Configuration
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import org.thunderdog.challegram.core.Background
import org.thunderdog.challegram.push.FirebaseDeviceTokenRetriever
import org.thunderdog.challegram.push.UnifiedPushDeviceTokenRetriever
import org.thunderdog.challegram.service.PushHandler
import org.thunderdog.challegram.telegram.TdlibManager
import org.thunderdog.challegram.unsorted.AppContext
import org.thunderdog.challegram.unsorted.DeviceTokenRetrieverInstance
import org.thunderdog.challegram.unsorted.Settings
import org.thunderdog.challegram.util.text.CodeHighlighter
import tgx.bridge.*
import tgx.extension.TelegramXExtension
import tgx.flavor.TgxApplication

class BaseApplication : TgxApplication(), Configuration.Provider {
  companion object {
    lateinit var scope: CoroutineScope
  }

  override fun onCreate() {
    super.onCreate()
    scope = MainScope()

    PushManagerBridge.initialize(
      scope,

      object : PushManagerFactory {
        override fun onCreatePushManager(): PushManager =
          PushHandler()
      },
      object : DeviceTokenRetrieverFactory {
        override fun onCreateNewTokenRetriever(context: Context): DeviceTokenRetriever {
          if (Settings.instance().isUnifiedPushEnabled) {
            return UnifiedPushDeviceTokenRetriever()
          }
          val defaultTokenRetriever = FirebaseDeviceTokenRetriever()
          if (!BuildConfig.EXPERIMENTAL && (
              Settings.instance().isExperimentEnabled(
                Settings.EXPERIMENT_FLAG_FORCE_ALTERNATIVE_PUSH_SERVICE
              ) || !defaultTokenRetriever.isAvailable(applicationContext)
            )) {
            TelegramXExtension.createNewTokenRetriever(context)
              ?.takeIf { it.isAvailable(applicationContext) }
              ?.let { return it }
          }
          return defaultTokenRetriever
        }
      }
    )

    AppContext.init(applicationContext)

    configurePushProvider()
  }

  fun configurePushProvider() {
    val retriever = DeviceTokenRetrieverInstance.get()
    if (!BuildConfig.EXPERIMENTAL) {
      TelegramXExtension.configure(this, retriever)
    }
    if (BuildConfig.FIREBASE_MESSAGING_ENABLED && FirebaseApp.initializeApp(this) != null) {
      val messaging = FirebaseMessaging.getInstance()
      val enableFirebase = retriever is FirebaseDeviceTokenRetriever
      // Enabling FCM can block on the installation ID. Serialize changes in selection order.
      Background.instance().post {
        if (messaging.isAutoInitEnabled != enableFirebase) {
          messaging.isAutoInitEnabled = enableFirebase
        }
      }
    }
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    TdlibManager.trimMemory(level)
    CodeHighlighter.trimMemory(level)
  }

  override val workManagerConfiguration: Configuration
    get() = Configuration.Builder().build()
}