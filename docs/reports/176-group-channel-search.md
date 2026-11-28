# 176: Channel search in the New group / Edit group dialog

## 1. Summary
The group editor has a search field that filters your subscribed channels by name. Ticks are kept while searching, "Select shown" acts only on what is shown, and a group's channels are listed first.
Built from `docs/plans/later-group-channel-search.md`. Offline tests and the Android compile pass. The owner reported that it works (2026-11-28).

## 2. Verification
| check | result | verified-by |
|---|---|---|
| Name filter ignores case and outer spaces; select acts on shown channels only, hidden members stay | pass | running (`SubscriptionGroupsTest`) |
| 360×640, 44 channels: search narrows the list, ticks kept, "Select shown", no-match text, Save stores the two ticked, members listed first on Edit | pass; screenshot looked at | running (`GroupEditorSearchUiTest`, desktop harness) |
| `./gradlew allTests test :androidApp:compileDebugKotlin` | pass (a first run failed in the new test's screenshot step, fixed in the test) | running |
| The feature in the real app | "works" (platforms and checklist steps not reported) | owner, by running |
| Real desktop window | not reported | compile-only |
| Android, including the on-screen keyboard over the sheet | not run | compile-only |
| Smoothness with several hundred channels | not measured | not run |

## 3. Files created/changed
- Shared: `feed/SubscriptionGroups.kt` (`matchingChannels`, `selectShown`), `ui/screens/SubscriptionGroupsUi.kt`, `ui/components/SearchField.kt` (`tag` parameter).
- Tests: `SubscriptionGroupsTest`, `GroupEditorSearchUiTest` (new).
- Docs: `CHANGELOG.md`, the plan's status, this report.

## 4. Decisions the spec didn't dictate
- The Name field stays first and nothing takes focus by itself.
- Members are listed first as they were when the editor opened; a row does not move when ticked.
- While searching the button reads "Select shown" / "Unselect shown"; with no match it is hidden.
- With more than five channels the list keeps one height while searching; it shrinks first when room is short, so Save and Cancel stay.
- No "show selected only" toggle (optional in the plan).
- Enter in the search field only drops the focus.

## 5. Known issues / unverified assumptions
- The search matches the name as written: "pokemon" does not find "Pokémon".
- That the sheet stays above the Android keyboard is assumed from the layout (`imePadding`, shrinking list).

## 6. Manual test checklist
1. Subs > New group: type part of a channel's name, tick it, change the search, tick another, clear: both stay ticked.
2. With a search typed, press "Select shown": only those channels are ticked.
3. Edit that group: its channels are at the top.
4. On the phone, with the keyboard open: the search field, some rows, Save and Cancel are visible.
5. On desktop, with all your subscriptions: scrolling and typing are smooth.
