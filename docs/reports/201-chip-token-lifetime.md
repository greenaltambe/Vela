# 201 Lifetime of Home chip tokens (T09)

## 1. Summary
Home chip tokens still worked 60 minutes after the Home response that carried them, used for the first time or again, also after a newer Home had handed out different ones. No token was refused or came back empty.
Vela keeps a loaded feed for 30 minutes, so no app change is needed; the existing retry stays as a fallback.

## 2. Verification
One run of `LiveChipLifetimeTest` on 2026-11-29, test account, one machine and network, 24 reads. Home: 21 videos, 19 chips with a token (1 custom feed, 18 topics). All rows verified by running (live).

| Age of the token | Used for the first time | Used before (custom feed; topic) | Page 2 of a chip; of All |
|---|---|---|---|
| 0 min | 24; 41 videos | – | – |
| 10 min | 12; 13 videos | 24; 34 videos | 24; 23 videos |
| 30 min | 24; 24 videos | 24; 37 videos | 24; 23 videos |
| 60 min | 20; 24 videos | 24; 41 videos | 24; 22 videos |

| Check | Result |
|---|---|
| A newer Home at 60 min | 0 of 19 chips kept the same token |
| Two old tokens after that newer Home | 24 and 41 videos, as before |
| Chip answers are filtered, not the unfiltered feed | 0-2 of each answer's videos were also in All's first page |

## 3. Files created/changed
- `innertube-auth/src/liveTest/.../LiveChipLifetimeTest.kt` (new; prints counts only)
- `docs/TODO.md` (T01, T10 and T09 removed)

## 4. Decisions the spec didn't dictate
- Added a 60 minute checkpoint, the next-page tokens and the newer-Home check to the 10 and 30 minutes asked for.
- Each checkpoint used two chips not followed before, so age is measured apart from reuse.
- Offline tests were not rerun: only a live test file was added.

## 5. Known issues / unverified assumptions
- Beyond 60 minutes is unmeasured. The app keeps chips for as long as it runs; a refused token is covered by the retry, but a token that answered with nothing would hide that chip. Neither was seen.
- The topic chip used each time answered with no next page at 10 and 30 minutes and with one at 0 and 60: it varies between answers, and not with age.
- One account, region and day.
- The retry for a refused token still has no automated test (report 136).

## 6. Manual test checklist
1. Nothing to test: the app is unchanged.
