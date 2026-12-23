#!/usr/bin/env python3
"""The app's icon shapes (shared/.../ui/theme/*Shapes.kt).

    python3 tools/icons.py path house.svg ...
        prints a file's paths in the form the shape files hold, to add one icon by hand.

    python3 tools/icons.py generate PHOSPHOR MATERIAL_SYMBOLS FLUENT
        writes the Phosphor, Material Rounded and Fluent shape files again from the unpacked npm packages @phosphor-icons/core,
        @material-symbols/svg-400 and @fluentui/svg-icons. The icons are those of `IconSlot`; a slot with no name below stops the run.
        (MaterialShapes.kt is not generated: it was copied from Google's old icon library.) A selectable icon that a set draws the same off and on gets no
        filled shape, so the app shows Material's pair for it.

Every command and number is written apart: Compose's path reader misreads an arc whose flags are written without separators, as most SVG files do.
"""
import os
import re
import sys

ARGS = dict(M=2, L=2, H=1, V=1, C=6, S=4, Q=4, T=2, A=7, Z=0)
NUMBER = re.compile(r'[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?')
THEME = os.path.join(os.path.dirname(__file__), "..", "shared", "src", "commonMain", "kotlin", "com", "greenaltambe", "vela", "ui", "theme")

# slot -> (Phosphor, Material Symbols, Fluent)
NAMES = {
    "HOME": ("house", "home", "home"), "SUBSCRIPTIONS": ("monitor-play", "subscriptions", "video_clip_multiple"), "LIBRARY": ("books", "video_library", "library"),
    "SETTINGS": ("gear", "settings", "settings"), "SEARCH": ("magnifying-glass", "search", "search"), "BACK": ("arrow-left", "arrow_back", "arrow_left"),
    "CLOSE": ("x", "close", "dismiss"), "MORE": ("dots-three-vertical", "more_vert", "more_vertical"), "PLAY": ("play", "play_arrow", "play"), "PAUSE": ("pause", "pause", "pause"),
    "REWIND": ("rewind", "fast_rewind", "rewind"), "FORWARD": ("fast-forward", "fast_forward", "fast_forward"), "FULLSCREEN": ("corners-out", "fullscreen", "full_screen_maximize"),
    "FULLSCREEN_EXIT": ("corners-in", "fullscreen_exit", "full_screen_minimize"), "VOLUME": ("speaker-high", "volume_up", "speaker_2"), "MUTE": ("speaker-slash", "volume_off", "speaker_mute"),
    "DOWNLOAD": ("download-simple", "download", "arrow_download"), "DOWNLOADED": ("check-circle", "download_done", "checkmark_circle"), "SAVE": ("bookmark-simple", "bookmark", "bookmark"),
    "SHARE": ("share-fat", "share", "share"), "SPEED": ("gauge", "speed", "top_speed"), "TIMER": ("timer", "timer", "timer"), "QUALITY": ("high-definition", "high_quality", "hd"),
    "CAPTIONS": ("closed-captioning", "closed_caption", "closed_caption"), "LIKE": ("thumbs-up", "thumb_up", "thumb_like"), "REFRESH": ("arrow-clockwise", "refresh", "arrow_clockwise"),
    "INFO": ("info", "info", "info"), "CHEVRON_RIGHT": ("caret-right", "chevron_right", "chevron_right"), "CHEVRON_LEFT": ("caret-left", "chevron_left", "chevron_left"),
    "CHEVRON_DOWN": ("caret-down", "keyboard_arrow_down", "chevron_down"), "CHEVRON_UP": ("caret-up", "keyboard_arrow_up", "chevron_up"), "CHECK": ("check", "check", "checkmark"),
    "ADD": ("plus", "add", "add"), "DELETE": ("trash", "delete", "delete"), "EDIT": ("pencil-simple", "edit", "edit"), "HISTORY": ("clock-counter-clockwise", "history", "history"),
    "PLAYLIST": ("playlist", "playlist_play", "text_bullet_list_ltr"), "SHUFFLE": ("shuffle", "shuffle", "arrow_shuffle"), "NOTIFICATIONS": ("bell", "notifications", "alert"),
    "ACCOUNT": ("user-circle", "account_circle", "person_circle"), "PALETTE": ("palette", "palette", "color"), "LOCK": ("lock-simple", "lock", "lock_closed"),
    "SHIELD": ("shield", "shield", "shield"), "FOLDER": ("folder", "folder", "folder"), "TUNE": ("sliders-horizontal", "tune", "options"), "ARROW_UP": ("arrow-up", "arrow_upward", "arrow_up"),
    "ARROW_DOWN": ("arrow-down", "arrow_downward", "arrow_down"), "DISLIKE": ("thumbs-down", "thumb_down", "thumb_dislike"), "LINK": ("link", "link", "link"), "CLOUD": ("cloud", "cloud", "cloud"),
    "INCOGNITO": ("detective", "visibility_off", "incognito"), "SHORTS": ("lightning", "bolt", "flash"), "EXPLORE": ("compass", "explore", "compass_northwest"),
    "SKIP_NEXT": ("skip-forward", "skip_next", "next"), "SKIP_PREVIOUS": ("skip-back", "skip_previous", "previous"), "WATCH_LATER": ("clock", "schedule", "clock"),
    "COMMENT": ("chat-text", "comment", "comment"), "AUDIO_TRACK": ("music-note", "music_note", "music_note_2"), "MENU": ("list", "menu", "navigation"), "DRAG_HANDLE": ("equals", "drag_handle", "re_order"),
    "NOTIFICATIONS_ACTIVE": ("bell-ringing", "notifications_active", "alert_urgent"), "NOTIFICATIONS_OFF": ("bell-slash", "notifications_off", "alert_off"), "CAST": ("screencast", "cast", "cast"),
    "TOPIC_GAMING": ("game-controller", "sports_esports", "games"), "TOPIC_PODCASTS": ("microphone", "podcasts", "mic"), "TOPIC_MUSIC": ("music-notes", "library_music", "music_note_1"),
    "TOPIC_NEWS": ("newspaper", "newspaper", "news"), "TOPIC_SPORTS": ("soccer-ball", "sports_soccer", "sport_soccer"), "TOPIC_MOVIES": ("film-slate", "movie", "movies_and_tv"),
    "TOPIC_LEARNING": ("graduation-cap", "school", "hat_graduation"), "TOPIC_COOKING": ("cooking-pot", "restaurant", "food"), "TOPIC_TECH": ("cpu", "memory", "developer_board"),
    "TOPIC_LIVE": ("broadcast", "sensors", "live"), "WIDE": ("arrows-out-line-horizontal", "width_full", "auto_fit_width"), "PANEL": ("sidebar-simple", "right_panel_open", "panel_right"), "EXPAND": ("arrows-out-simple", "open_in_full", "arrow_maximize"), "STAR": ("star", "star", "star"), "SIGN_OUT": ("sign-out", "logout", "sign_out"), "DOCUMENT": ("file-text", "description", "document_text"),
}
SOLID = {"PLAY", "PAUSE", "REWIND", "FORWARD", "SKIP_NEXT", "SKIP_PREVIOUS"}  # the player's buttons: solid shapes, easier to see on a video
MIRRORED = {"BACK", "PLAYLIST", "COMMENT", "SIGN_OUT"}  # as Material's: these point somewhere


def spaced(d):
    i, out, cmd = 0, [], None

    def skip():
        nonlocal i
        while i < len(d) and d[i] in " ,\t\r\n":
            i += 1

    while True:
        skip()
        if i >= len(d):
            return " ".join(out)
        if d[i].isalpha():
            cmd, i = d[i], i + 1
        else:
            if not cmd or cmd.upper() == "Z":
                raise ValueError("a number with no command: " + d[i:i + 20])
            cmd = {"M": "L", "m": "l"}.get(cmd, cmd)  # numbers after a move are lines
        out.append(cmd)
        for k in range(ARGS[cmd.upper()]):
            skip()
            if cmd.upper() == "A" and k in (3, 4):  # a flag is one digit, whatever follows it
                if d[i] not in "01":
                    raise ValueError("not an arc flag: " + d[i:i + 20])
                out.append(d[i])
                i += 1
            else:
                m = NUMBER.match(d, i)
                if not m:
                    raise ValueError("not a number: " + d[i:i + 20])
                out.append(m.group())
                i = m.end()


def paths_of(file):
    """The file's paths, and its view box. Anything but plain, fully filled paths is refused: it would draw differently here."""
    with open(file, encoding="utf-8") as f:
        svg = f.read()
    other = [t for t in re.findall(r'<([a-zA-Z]+)\b', svg) if t not in ("svg", "path")]
    odd = [a for a in re.findall(r'<path[^>]*?\s(fill|fill-rule|opacity|fill-opacity|stroke|transform)=', svg)]
    paths = re.findall(r'<path[^>]*\sd="([^"]+)"', svg)
    box = re.search(r'viewBox="([^"]+)"', svg)
    if other or odd or not paths or not box:
        sys.exit(f"{file}: only plain paths are handled (other elements {other}, path attributes {odd}, {len(paths)} paths)")
    return [spaced(d) for d in paths], box.group(1)


def slots():
    """The names and whether each is selectable, from `IconSlot` itself."""
    with open(os.path.join(THEME, "AppIcons.kt"), encoding="utf-8") as f:
        body = re.search(r'enum class IconSlot\([^)]*\) \{(.*?)\n\}', f.read(), re.S).group(1)
    found = [(m.group(1), bool(m.group(2))) for m in re.finditer(r'\b([A-Z][A-Z_]*)(\(selectable = true\))?', body)]
    missing = [n for n, _ in found if n not in NAMES]
    if missing:
        sys.exit(f"no names for: {missing}")
    return found


def shape(fn, source, slot):
    paths, box = source
    expected = {"phosphor": "0 0 256 256", "symbols": "0 -960 960 960", "fluent": "0 0 24 24"}[fn]
    if box != expected:
        sys.exit(f"{slot}: view box {box}, expected {expected}")
    mirror = ", mirrored = true" if slot in MIRRORED else ""
    return f'{fn}(' + ", ".join(f'"{p}"' for p in paths) + f'{mirror})'


def pack(name, doc, rows):
    body = "\n".join(rows)
    return f'''{doc}
internal val {name}: IconPack by lazy {{
    IconPack(
        mapOf(
{body}
        ),
    )
}}
'''


def write(file, header, helper, packs):
    text = f"""{header}
// Written by tools/icons.py. Do not edit by hand.
package com.greenaltambe.vela.ui.theme

import com.greenaltambe.vela.ui.theme.IconSlot.*

{helper}

""" + "\n".join(packs)
    with open(os.path.join(THEME, file), "w", encoding="utf-8") as f:
        f.write(text)


def generate(phosphor, symbols, fluent):
    wanted = slots()
    alike = []  # selectable icons a set draws the same off and on: left without a filled shape, so the app takes Material's pair

    def filled_if_different(where, slot, ordinary, filled):
        if ordinary != filled:
            return ", " + filled
        alike.append(f"{where} {slot}")
        return ""

    def p(weight, slot):
        suffix = "" if weight == "regular" else "-" + weight
        return paths_of(os.path.join(phosphor, "assets", weight, NAMES[slot][0] + suffix + ".svg"))

    # The fill weight is shared by every Phosphor pack: written once.
    solid = [f"    private val {s.lower()} by lazy {{ {shape('phosphor', p('fill', s), s)} }}" for s, sel in wanted if sel or s in SOLID]
    packs = ["/** Phosphor's fill weight: the selected shape of what can be selected, and the player's buttons in every weight. */\nprivate object Fill {\n" + "\n".join(solid).replace("    private val", "    val") + "\n}\n"]
    for weight, name in (("regular", "PhosphorShapes"), ("thin", "PhosphorThinShapes"), ("light", "PhosphorLightShapes"), ("bold", "PhosphorBoldShapes")):
        rows = []
        for s, selectable in wanted:
            ordinary = f"Fill.{s.lower()}" if s in SOLID else shape("phosphor", p(weight, s), s)
            forms = ordinary
            if selectable:
                same = s not in SOLID and p(weight, s) == p("fill", s)
                forms += "" if same else f", Fill.{s.lower()}"
                if same:
                    alike.append(f"{name} {s}")
            rows.append(f"            {s} to IconPair({forms}),")
        packs.append(pack(name, f"/** Phosphor's {weight} weight. */", rows))
    write("PhosphorShapes.kt", "// Shapes from Phosphor Icons (@phosphor-icons/core 2.1.1), MIT License, Copyright (c) 2023 Phosphor Icons: see THIRD_PARTY_NOTICES.md.",
          "private fun phosphor(vararg paths: String, mirrored: Boolean = false) = IconShape(256f, paths.toList(), mirrored)", packs)

    for fn, name, file, header, helper, doc, one in (
        ("symbols", "MaterialRoundedShapes", "MaterialRoundedShapes.kt",
         "// Shapes from Google's Material Symbols, rounded, weight 400 (@material-symbols/svg-400 0.49.0), Apache License 2.0: see THIRD_PARTY_NOTICES.md.",
         "// The set draws above the baseline: its grid starts at y = -960.\nprivate fun symbols(vararg paths: String, mirrored: Boolean = false) = IconShape(960f, paths.toList(), mirrored, lift = 960f)",
         "/** Material Symbols' rounded style. */",
         lambda s, filled: paths_of(os.path.join(symbols, "rounded", NAMES[s][1] + ("-fill" if filled else "") + ".svg"))),
        ("fluent", "FluentShapes", "FluentShapes.kt",
         "// Shapes from Microsoft's Fluent UI System Icons (@fluentui/svg-icons 1.1.347), MIT License, Copyright (c) 2020 Microsoft Corporation: see THIRD_PARTY_NOTICES.md.",
         "private fun fluent(vararg paths: String, mirrored: Boolean = false) = IconShape(24f, paths.toList(), mirrored)",
         "/** Fluent's regular and filled styles at size 24. */",
         lambda s, filled: paths_of(os.path.join(fluent, "icons", f"{NAMES[s][2]}_24_{'filled' if filled else 'regular'}.svg"))),
    ):
        rows = []
        for s, selectable in wanted:
            forms = shape(fn, one(s, s in SOLID), s)
            if selectable:
                forms += filled_if_different(name, s, forms, shape(fn, one(s, True), s))
            rows.append(f"            {s} to IconPair({forms}),")
        write(file, header, helper, [pack(name, doc, rows)])
    print(f"wrote {len(wanted)} icons per set; the same off and on, so taken from Material: {alike or 'none'}")


if len(sys.argv) >= 3 and sys.argv[1] == "path":
    for name in sys.argv[2:]:
        paths, box = paths_of(name)
        print(f"{name}  view box {box}")
        print(", ".join(f'"{p}"' for p in paths))
elif len(sys.argv) == 5 and sys.argv[1] == "generate":
    generate(*sys.argv[2:])
else:
    sys.exit(__doc__)
