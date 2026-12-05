# 242 · Channel sort with members-only videos; share link without time; History search

## 1. Summary
- **Channel Videos tab, channel with members-only videos:**
  - **Before:** it showed only "Latest, Members only, Public". Popular and Oldest were missing, and "Latest" did nothing after a filter.
  - **Cause:** YouTube sends "Latest" as a dropdown chip whose menu holds Latest / Popular / Oldest, beside the toggles Members only / Public.
    Vela read the dropdown as one plain chip.
  - **Now:** the sorts are their own group and the filters another. Each shows YouTube's selection, and the two combine.
- **Share sheet:** "Start at" is off by default.
- **History search:** the button now scrolls to the top and puts the cursor in the field. In a scrolled list it used to open the field out of
  sight, so it seemed to do nothing.

## 2. Verification
| Check | Result | How |
|---|---|---|
| Which channels have the members chips (Videos tab of 12 channels) | 1 of 12 (Linus Tech Tips: `Latest` is `CHIP_VIEW_MODEL_DISPLAY_TYPE_DROP_DOWN` with a 3-entry menu; `Members only`, `Public` are toggles). The other 11 send three plain chips Latest / Popular / Oldest | run (live, 2026-12-05) |
| How the parts relate (raw responses for the page and each chip) | the menu's tokens carry the current filter; the selected toggle's token turns it off; the menu marks the current sort with `isSelected` | run (live, same day) |
| Live flow on Linus Tech Tips: start, Members only, Popular, Members only again, Oldest | sort group Latest*/Popular*/Oldest* and filter Members only*/none at each step; members+popular lists members-only videos; turning the filter off keeps Popular | run (live scratch test, deleted) |
| Same on Marques Brownlee (no members chips) | Latest / Popular / Oldest as before, Popular works | run (same) |
| Parser: dropdown menu becomes a "Sort by" group with tokens and selection, toggles stay chips | passes | run (`ChannelBrowseTest`, 25 of 25) |
| UI: sort and filter chosen independently; tapping the chosen filter turns it off; back to Latest | passes; failed until the bar trusted YouTube's marks across all groups | run (`ChannelMembersSortUiTest`) |
| Existing channel tab tests | 13 of 13 pass | run (`ChannelTabsNativeUiTest`) |
| Share: at 1:35 the link has no time; switching "Start at" on gives `?t=95` | passes | run (`ShareSheetUiTest`) |
| History: scrolled down, the search button brings the field into view, focused; typing filters the list | passes | run (`HistorySearchUiTest`) |
| All suites: shared jvm 981, shared Android host 683, desktop 349, innertube 199, androidApp 47 (Android main compiles) | all pass | run |
| Android | not run | compile-only |

## 3. Files created/changed
- `innertube-auth/.../ChannelBrowse.kt` (`parseFilters`: a dropdown chip's menu is a sort group; its sheet is not read twice).
- `shared/.../ui/screens/ChannelScreen.kt` (`SortAndFilterBar`: selection from YouTube's marks, a divider between groups).
- `shared/.../ui/screens/ShareSheet.kt` ("Start at" off by default).
- `shared/.../ui/screens/HistoryScreen.kt` (scroll to the field and focus it).
- **Tests:**
  - `ChannelBrowseTest.kt` (+1).
  - `desktopApp/.../ChannelMembersSortUiTest.kt`, `ShareSheetUiTest.kt` and `HistorySearchUiTest.kt` (new).

## 4. Decisions the spec didn't dictate
- **Layout:** the sorts show as pills, like on other channels, not as a dropdown, followed by a thin divider and the filter pills.
- **Selection:** when YouTube marks any choice, its marks decide every group, so a filter group with nothing marked shows nothing chosen. Only an
  answer without any marks (other tiers) falls back to the last option clicked.
- **Share:** "Start at" is not remembered between openings; it starts off each time.

## 5. Known issues / unverified assumptions
- Only one channel with members chips was found and measured. Other filter chips YouTube may put in that bar are handled the same way, but untested.
- The NewPipe tier (when the native tier fails) has no members chips; its sort works as before.
- Android is compile-only.

## 6. Manual test checklist
1. Open Linus Tech Tips > Videos: Latest, Popular and Oldest are pills, then a divider, then Members only and Public.
2. Tap Members only: only members videos, Latest and Members only both highlighted. Tap Popular: the most viewed members videos.
3. Tap Members only again: all videos, still by Popular. Tap Latest: newest first.
4. A channel without members videos (Marques Brownlee): Latest / Popular / Oldest work as before.
5. On a video at, say, 1:35, tap Share: "Start at 1:35" is off and the link has no time. Switch it on: the link ends in `?t=95`.
6. Library > History, scroll down, tap the search icon: the list jumps to the top with the cursor in the search field; typing filters.
