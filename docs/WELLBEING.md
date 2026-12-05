# Digital wellbeing: planning

Goal: one "Digital wellbeing" menu in Settings with all related options. Step 1 (this document): the problems people have with YouTube.
No features are decided yet. Researched 2026-11-30.

## How good the evidence is

- **Read:** the text of the paper was read (the parts quoted).
- **Summary:** only a search result's summary was seen; check the source before relying on a number.
- Most research is self-reported and correlational, and much of it is from the US or about teens and students.

## The central finding

People mostly object to losing control, not to watching. In a study of 13 YouTube users, they wanted more control when they came with a
**specific intention** (follow a recipe) and were happy to hand it over when they came to **pass the time** or relax
([Lukoff et al. 2021](https://arxiv.org/abs/2101.11778), read). A design that is strict all the time would work against the second case.

## Problems

### 1. Recommendations pull people off course
- In a survey of 120 users, recommendations were the thing mentioned most (128 mentions), 77 % of them as reducing control. Study of the mobile app. [Lukoff](https://arxiv.org/abs/2101.11778), read.
- Two opposite complaints: irrelevant ones cause scrolling; very relevant ones lead to "just one more" and the rabbit hole. Same source.
- They are everywhere: home, explore, under and after the video. Same source.
- Home and the watch feature dominated what people regretted late in long sessions; search was regretted less than Home (29 Android users, one week). [Cho et al. 2021](https://nmsl.kaist.ac.kr/pdf/CSCW21_Reflect.pdf), read.
- Helped control: search, playlists, subscriptions, watch history and statistics. A playlist's end is "a good place to stop". Lukoff, read.

### 2. Feed controls do not work well
- "Don't recommend channel" stopped 43 % of unwanted recommendations, "remove from history" 29 %, dislike 12 %, "not interested" 11 % ([Mozilla](https://www.mozillafoundation.org/en/research/library/user-controls/report/meager-and-inadequate-a-quantitative-analysis-of-youtubes-user-controls/), summary).
- Users did not know the settings or found them inadequate; there was no way to switch recommendations off. Lukoff, read.

### 3. Autoplay removes the stopping point
- 87 % of autoplay mentions were about less control: the app acts without being asked. Lukoff, read.
- Netflix, not YouTube: in a trial with 76 users, switching autoplay off shortened sessions and daily watching (about 17 to 21 minutes, sources differ); about a third chose to keep it off ([study](https://arxiv.org/html/2412.16040v1), summary).

### 4. Shorts and endless short video
- A review of 71 studies links heavier short-video use to weaker attention (r = -0.38) and self-control (r = -0.41). Correlation, mostly not Shorts alone ([listing](https://psycnet.apa.org/fulltext/2026-89350-001.pdf), summary).
- Recommended bite-sized items invite "just a bit more". Cho, read.
- Users complain that Shorts keep coming back and are hard to switch off ([report](https://piunikaweb.com/2023/09/04/youtube-feed-filled-with-shorts-recommendations-frustrates-some/), summary).

### 5. Sleep and bedtime
- "I always start off thinking I should watch just one short video before bed" and ending up awake late, especially after a day with no free time. Cho, read.
- 711 teens: YouTube use went with later bedtime and sleep (about 11 and 13 minutes) ([Sleep Medicine study](https://doi.org/10.1016/j.sleep.2022.08.004), summary). Correlation.

### 6. Opening out of habit
- Checking again and again with nothing new, then staying anyway ("I just keep spending time there even though I've seen those thumbnails multiple times"), also on Subscriptions. Cho, read.
- Coming for one thing and wandering into the feed next to it. Cho, read.
- Notifications split opinion: 53 % less control, 47 % more (they let people stop checking). Lukoff, read.

### 7. Not knowing where the time went
- Time per feature (feed, watching, search) helped people see what was needless; one total was easy to excuse. Cho, read.
- Watch history and statistics mostly helped control. Lukoff, read.

### 8. Reminders and limits are easy to wave away
- YouTube's Shorts limit for adults ends in a prompt that can be dismissed ([YouTube community post](https://support.google.com/youtube/thread/382356516/a-new-way-to-manage-your-time-on-shorts?hl=en), summary). Break and bedtime reminders are off by default for adults (third-party guides, summary).
- In a study of phone limits on Facebook with an "Ignore Limit" button, only people who already spent more than they wanted cut down (summary; the original source still has to be pinned down).
- Many tools let a limit be snoozed ([Stanford](https://siepr.stanford.edu/news/hooked-your-smartphone)); strict locks work better than notices but frustrate people (summary).
- A short pause before opening an app cut openings by 57 % over six weeks (280 volunteers, no control group, an author founded the app) ([PNAS](https://www.pnas.org/doi/10.1073/pnas.2213114120), summary).

### 9. What is on screen
- Clickbait titles and thumbnails that disappoint. Lukoff, read (6 mentions).
- Social comparison and one-sided attachment to creators: mixed evidence, some of it positive ([Statistics Canada](https://www150.statcan.gc.ca/n1/pub/75-006-x/2025001/article/00007-eng.pdf), summary).
- Comments: no good research found.

### Wider context
- A Los Angeles jury found Meta and YouTube negligent in a social media addiction case on 2026-03-25; both said they would appeal ([CNBC](https://www.cnbc.com/2026/03/25/meta-youtube-los-angeles-california-verdict.html), summary).
- 45 % of US teens say they spend too much time on social media, all platforms ([Pew](https://www.pewresearch.org/short-reads/2025/07/10/10-facts-about-teens-and-social-media/), summary).

## What Vela already has

| Problem | In Vela now | Missing |
|---|---|---|
| Recommendations | Home and Explore can be hidden; channel and keyword blocking | No switch found for related videos under the player, or for comments |
| Autoplay | Off by default | A queue still moves on by itself |
| Shorts | Hide; daily limit of 15, 30 or 60 minutes | The limit offers "5 more minutes" each time |
| Sleep | Sleep timer | No bedtime schedule |
| Breaks | Reminder after 15 to 90 minutes, off by default | "Keep watching" dismisses it |
| Statistics | Watch history with time watched is stored on the device | No statistics screen found |
| Clickbait | DeArrow, off by default | |
| Habit | Choice of tabs; start on Subscriptions when Home is hidden | No pause or intention prompt |

## Reading of this for the planning (not decided)

- Let people choose by intention (a focus way of using Vela and a relaxed one), not only time limits.
- Removing the pull inside the app (feeds, related, autoplay) is where Vela can do what a phone's screen-time tool cannot.
- Statistics fit the privacy rules, as the data stays on the device.
- Strictness should be the viewer's own choice.

## Decisions (owner, 2026-11-30)

1. **Passive viewing counts.** Background listening, with the screen off or Vela out of view, counts towards limits like watching.
2. **The viewer chooses how strict**, separately for each limit.
3. **Incognito time counts.**

## Strictness levels (built, report 238)

| Level | When a limit is reached |
|---|---|
| Remind | A message; carry on with one tap |
| Delay | Playback pauses; a wait comes before more time, longer each time that day |
| Lock | No more until the next day |

With Delay or Lock, loosening or switching off a limit takes effect only the next day; tightening applies at once.

### What counting incognito time needs
- Incognito writes no watch history, so limits need their own counter that holds only time per day: no video, channel or title.
- Proposed: statistics include that time in their totals only, never in late-night details or top channels.

### What counting passive viewing needs
- Time must be counted where the video plays, not by the screens. Today the break reminder and the Shorts limit are counted by the screens, which is
  likely unreliable in the background (read in the code, not tested).
- Out of view, a reached limit has to pause playback and say why in a notification.

## Feature ideas (proposal of 2026-11-30, nothing decided)

Principles: the viewer chooses how strict it is; everything stays on the device; no streaks, scores or badges, which would be one more pull to return.
Size is a guess from knowing the code: S small, M medium, L large.

| ID | Idea | What it does | Problem | Size |
|---|---|---|---|---|
| W1 | Wellbeing menu | One page in Settings; also gathers autoplay, Home, Explore, Shorts, break reminder, DeArrow | all | S |
| W2 | Hide related videos | Nothing recommended under or beside the player, or when a video ends | 1 | S |
| W3 | Hide comments | A switch | 9 | S |
| W4 | Calm Home | Only Continue watching, Watch later and subscriptions on Home | 1 | S |
| W5 | Search first | Vela opens on an empty search page | 1, 6 | S |
| W6 | Focus mode | One switch (or schedule) that applies chosen options from W2 to W5; off for relaxed viewing | central finding | M |
| W7 | Stop after N videos | Playback and the queue stop after 1, 2 or 3 videos, then ask | 3 | S |
| W8 | Caught-up line | Subscriptions marks where new videos end | 6 | S |
| W9 | Pause before the feed | A few seconds' wait, with "never mind", before Home or Shorts open | 6, 8 | S |
| W10 | Intention at start | Optional question: something specific, or relaxing; sets Focus mode and a length | central finding | M |
| W11 | Daily time limit | For all watching, not only Shorts | 8 | M |
| W12 | Strictness | The viewer's choice of Remind, Delay or Lock (see above) | 8 | M |
| W13 | Shorts by count | Stop after a number of Shorts | 4 | S |
| W14 | Bedtime | In chosen hours: reminder, no autoplay, optional Focus mode and sleep timer, "save for tomorrow" | 5 | M |
| W15 | Statistics | Time per day and week, late-night viewing, top channels | 7 | M |
| W16 | Time by place | Statistics split by Home, search, subscriptions, Shorts (new data to record) | 7 | M |
| W17 | Was it worth it? | Rare optional question after a long session, shown in statistics | central finding | M |

### Suggested order
1. **First** (T53 to T57): W1, W2, W3, W7, W15. The main pulls (related videos, no end) plus seeing the time spent; mostly small.
   **Built 2026-12-05** (report 234): Settings > Digital wellbeing, with Watch statistics. W7 counts videos that start by themselves (queue,
   autoplay) after the one the viewer chose; choosing a video starts the count again. Statistics leave incognito out for now (no time-only counter yet).
2. **Second:** W4, W6, W14.
   **Built 2026-12-05** (report 238), with W12 (Remind, Delay, Lock for the break reminder, the Shorts limit and bedtime) and the decisions above:
   time is counted where video plays (Android's playback service too), incognito time counts (a time-only counter, added to the statistics'
   day totals), and loosening a Delay or Lock applies the next day (bedtime: after tonight). Calm Home shows Continue watching, Watch later and
   new videos from subscriptions. Focus mode is a switch or a daily schedule; it hides related videos, comments and the full Home (each optional).
3. **Later, after living with the first two:** W9 to W13, W16, W17.

### Known constraints
- History keeps one row per viewing with the time watched, so daily totals are possible now. The hour is approximate (the row holds the last update), incognito viewing is not recorded, and nothing records where a video was opened from.
- Limits can only cover Vela. A strict lock can still be undone by clearing the app's data or reinstalling.
- Whether a limit counts across synced devices is open.

### Open questions
1. Are there ideas of your own to add?
2. Are the three strictness levels right?
