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
 * File created on 25/09/2026
 */
package org.thunderdog.challegram.component.chat;

import android.view.View;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.data.TGMessage;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.ui.MessagesController;
import org.thunderdog.challegram.ui.ShareController;
import org.thunderdog.challegram.util.text.Text;

import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

import tgx.td.ChatId;
import tgx.td.data.MessageWithProperties;

public class MessageTextSelection implements Text.SelectionDelegate {
  private final View anchor;
  private final TGMessage message;
  private final Text text;

  public MessageTextSelection (View anchor, TGMessage message, Text text) {
    this.anchor = anchor;
    this.message = message;
    this.text = text;
  }

  public boolean show (float x, float y) {
    return text.startSelection(anchor, x, y, this);
  }

  public boolean dismiss (boolean animated) {
    return text.dismissSelection(animated);
  }

  @Override
  public boolean canCopy () {
    return message.canCopyText(text);
  }

  @Override
  public boolean canQuote () {
    MessagesController controller = message.messagesController();
    return controller != null && !message.isDestroyed() && canQuoteInChat(controller);
  }

  @Override
  public boolean canReplyInAnotherChat () {
    return !message.isDestroyed() && message.lastMessageProperties().canBeRepliedInAnotherChat;
  }

  @Override
  public boolean canTranslate () {
    return !message.isDestroyed() && message.isTranslatable();
  }

  private boolean canQuoteInChat (MessagesController controller) {
    if (!controller.canWriteMessagesOrWaitingForReply()) {
      return false;
    }
    Tdlib tdlib = controller.tdlib();
    long chatId = controller.getChatId();
    boolean isAllowedToPost = !controller.isChannel() || tdlib.isAdminOrOwner(chatId);
    return isAllowedToPost && !ChatId.isSecret(chatId) && tdlib.canSendBasicMessage(chatId);
  }

  private static TdApi.InputTextQuote newQuote (String quote, int position) {
    return new TdApi.InputTextQuote(
      new TdApi.FormattedText(quote, null),
      new TdApi.RichText[0],
      position
    );
  }

  @Override
  public void onQuoteRequested (String quote, int position) {
    MessagesController controller = message.messagesController();
    if (controller == null || !canQuote()) {
      return;
    }
    controller.showReply(
      new MessageWithProperties(message.getMessage(), message.lastMessageProperties()),
      newQuote(quote, position),
      0,
      "",
      true,
      true
    );
  }

  @Override
  public void onTranslateRequested (String text) {
    MessagesController controller = message.messagesController();
    if (controller != null && canTranslate()) {
      controller.translateText(
        new TdApi.FormattedText(text, null),
        message.getOriginalMessageLanguage()
      );
    }
  }

  @Override
  public void onReplyInAnotherChatRequested (String quote, int position) {
    MessagesController controller = message.messagesController();
    if (controller == null || !canReplyInAnotherChat()) {
      return;
    }
    TdApi.InputTextQuote inputQuote = newQuote(quote, position);
    Tdlib tdlib = controller.tdlib();
    MessageWithProperties source = new MessageWithProperties(
      message.getMessage(),
      message.lastMessageProperties()
    );
    ShareController shareController = new ShareController(controller.context(), tdlib);
    ShareController.ShareProviderDelegate delegate = new ShareController.ShareProviderDelegate() {
      @Override
      public void generateFunctionsForChat (
        long chatId,
        TdApi.Chat chat,
        TdApi.MessageSendOptions sendOptions,
        ArrayList<TdApi.Function<?>> functions
      ) {
        MessagesController.ReplyInfo replyInfo = new MessagesController.ReplyInfo(
          tdlib,
          source,
          inputQuote,
          0,
          ""
        ).withTopic(chatId, null);
        TdApi.DraftMessage draft = new TdApi.DraftMessage(
          replyInfo.toInputMessageReply(),
          (int) tdlib.currentTime(TimeUnit.SECONDS),
          new TdApi.DraftMessageContentText(new TdApi.FormattedText("", null), null),
          0,
          null
        );
        functions.add(new TdApi.SetChatDraftMessage(chatId, null, draft));
      }

      @Override
      public CharSequence generateErrorMessageForChat (long chatId) {
        return null;
      }
    };
    shareController.setArguments(new ShareController.Args(delegate).setNeedOpenChat(true));
    shareController.show();
  }

  @Override
  public boolean canSelect () {
    return !message.isDestroyed() && message.canSelectText(text) &&
      anchor instanceof MessagesManager.MessageProvider &&
      ((MessagesManager.MessageProvider) anchor).getMessage() == message;
  }

  @Override
  public float getOffsetX () {
    return message.getTextSelectionOffsetX();
  }
}
