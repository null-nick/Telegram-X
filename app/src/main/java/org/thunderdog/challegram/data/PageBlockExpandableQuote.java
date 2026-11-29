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
 * File created on 23/11/2026
 */

package org.thunderdog.challegram.data;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import org.drinkless.tdlib.TdApi;

import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.loader.ComplexReceiver;
import org.thunderdog.challegram.loader.Receiver;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.telegram.TdlibUi;
import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.tool.Screen;
import org.thunderdog.challegram.widget.ArticleBodyView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import tgx.td.Td;

public final class PageBlockExpandableQuote extends PageBlockRichText {
  public static final class State {
    public final Set<TdApi.PageBlockExpandableBlockQuote> expanded =
      Collections.newSetFromMap(new IdentityHashMap<>());
    private final Runnable rebuild;

    public State (Runnable rebuild) {
      this.rebuild = rebuild;
    }
  }

  private final State state;
  private final boolean footerOnly;
  private final boolean hasStructuredChildren;
  private boolean expanded;
  private int fullHeight, visibleHeight;
  private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
  public PageBlockExpandableQuote (
    ViewController<?> context,
    TdApi.PageBlockExpandableBlockQuote quote,
    int quoteLevel,
    TdlibUi.UrlOpenParameters parameters,
    State state
  ) {
    super(
      context,
      quote,
      state != null && state.expanded.contains(quote) ? new TdApi.RichTextPlain("") :
        withCredit(joinParagraphs(quote.blocks), quote.credit),
      quoteLevel + 1,
      16f,
      false,
      parameters
    );
    this.state = state;
    footerOnly = state != null && state.expanded.contains(quote);
    boolean structured = false;
    if (quote.blocks != null) {
      for (TdApi.PageBlock child : quote.blocks) {
        if (!(child instanceof TdApi.PageBlockParagraph)) {
          structured = true;
          break;
        }
      }
    }
    hasStructuredChildren = state != null && structured;
    label.setTextSize(Screen.dp(14f));
  }

  private static TdApi.RichText joinParagraphs (TdApi.PageBlock[] blocks) {
    if (blocks == null) {
      return new TdApi.RichTextPlain("");
    }
    List<TdApi.RichText> parts = new ArrayList<>();
    for (TdApi.PageBlock block : blocks) {
      TdApi.RichText part;
      if (block instanceof TdApi.PageBlockParagraph paragraph) {
        part = paragraph.text;
      } else if (block instanceof TdApi.PageBlockBlockQuote quote) {
        part = withCredit(joinParagraphs(quote.blocks), quote.credit);
      } else if (block instanceof TdApi.PageBlockExpandableBlockQuote quote) {
        part = withCredit(joinParagraphs(quote.blocks), quote.credit);
      } else if (block instanceof TdApi.PageBlockPreformatted code) {
        part = new TdApi.RichTextFixed(code.text);
      } else {
        continue;
      }
      if (!parts.isEmpty()) {
        parts.add(new TdApi.RichTextPlain("\n"));
      }
      parts.add(part);
    }
    if (parts.isEmpty()) {
      return new TdApi.RichTextPlain("");
    }
    if (parts.size() == 1) {
      return parts.get(0);
    }
    return new TdApi.RichTexts(parts.toArray(new TdApi.RichText[0]));
  }
  private static TdApi.RichText withCredit (TdApi.RichText text, TdApi.RichText credit) {
    if (Td.isEmpty(credit)) {
      return text;
    }
    return new TdApi.RichTexts(new TdApi.RichText[] {
      text,
      new TdApi.RichTextPlain("\n"),
      new TdApi.RichTextItalic(credit)
    });
  }
  @Override protected int computeHeight (View view, int width) {
    if (footerOnly) {
      return Screen.dp(40f);
    }
    fullHeight = super.computeHeight(view, width);
    visibleHeight = expanded ? fullHeight : Math.min(fullHeight, Screen.dp(120f));
    return visibleHeight + (canToggle() ? Screen.dp(40f) : 0);
  }
  private boolean canToggle () {
    return footerOnly || hasStructuredChildren || fullHeight > Screen.dp(120f);
  }

  @Override
  public void setArticleRtl (boolean rtl) {
    super.setArticleRtl(rtl);
    label.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
  }

  @Override public boolean isClickable () { return true; }
  @Override public boolean handleTouchEvent (View view, MotionEvent event) { return event.getY() < visibleHeight && super.handleTouchEvent(view, event); }
  @Override public boolean onClick (View view, boolean longPress) {
    if (longPress || !canToggle()) {
      return false;
    }
    if (state != null) {
      TdApi.PageBlockExpandableBlockQuote quote = (TdApi.PageBlockExpandableBlockQuote) block;
      if (footerOnly) {
        state.expanded.remove(quote);
      } else {
        state.expanded.add(quote);
      }
      state.rebuild.run();
      return true;
    }
    expanded = !expanded; invalidateHeight(view); currentViews.invalidate();
    ArticleBodyView body = ArticleBodyView.find(view);
    if (body != null) body.relayoutArticle();
    return true;
  }
  @Override public void drawInternal (View view, Canvas canvas, Receiver preview, Receiver receiver, ComplexReceiver icons) {
    if (!footerOnly) {
      int save = canvas.save();
      canvas.clipRect(0, 0, view.getWidth(), visibleHeight);
      super.drawInternal(view, canvas, preview, receiver, icons);
      canvas.restoreToCount(save);
    }
    if (canToggle()) {
      label.setColor(Theme.textLinkColor());
      int labelId = footerOnly || expanded ? R.string.ArticleShowLess : R.string.ArticleReadMore;
      int inset = getQuoteTextInset();
      canvas.drawText(
        Lang.getString(labelId),
        label.getTextAlign() == Paint.Align.RIGHT ? view.getWidth() - inset : inset,
        visibleHeight + Screen.dp(25f),
        label
      );
    }
  }
}
