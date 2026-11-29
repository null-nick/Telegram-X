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

package org.thunderdog.challegram.data.article;

import org.drinkless.tdlib.TdApi;

import java.util.ArrayList;
import java.util.Set;

/** Opens enclosing sections and quotes on a display copy, keeping the saved document unchanged. */
public final class ArticleNavigation {
  private ArticleNavigation () { }

  public static boolean revealAnchor (TdApi.RichMessage display, String name) {
    return revealAnchor(display, name, null);
  }

  public static boolean revealAnchor (
    TdApi.RichMessage display,
    String name,
    Set<TdApi.PageBlockExpandableBlockQuote> expanded
  ) {
    if (name == null) {
      return false;
    }
    ArrayList<TdApi.PageBlock> parents = new ArrayList<>();
    ArrayList<Integer> depths = new ArrayList<>();
    boolean[] found = {false};
    ArticleCodec.visit(display, (value, depth) -> {
      if (found[0]) {
        return;
      }
      while (!depths.isEmpty() && depths.get(depths.size() - 1) >= depth) {
        depths.remove(depths.size() - 1);
        parents.remove(parents.size() - 1);
      }
      if (value instanceof TdApi.PageBlockDetails ||
          (expanded != null && value instanceof TdApi.PageBlockExpandableBlockQuote)) {
        parents.add((TdApi.PageBlock) value);
        depths.add(depth);
      }
      if ((value instanceof TdApi.PageBlockAnchor block && name.equals(block.name)) ||
          (value instanceof TdApi.RichTextAnchor anchor && name.equals(anchor.name)) ||
          (value instanceof TdApi.RichTextReference reference && name.equals(reference.name))) {
        found[0] = true;
        for (TdApi.PageBlock parent : parents) {
          if (parent instanceof TdApi.PageBlockDetails details) {
            details.isOpen = true;
          } else {
            expanded.add((TdApi.PageBlockExpandableBlockQuote) parent);
          }
        }
      }
    });
    return found[0];
  }
}
