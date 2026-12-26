"""Keeps the prepared half of YouTube's script puzzle between runs.

yt-dlp has this built in but switched off. On a phone that half takes about 11 seconds of every run, and 1 second when it is kept.
What is kept is YouTube's player script, nothing about a video or an account. Each version of yt-dlp gets its own folder, because another version may
prepare the script differently. Should a later yt-dlp name these things differently, nothing changes and every run solves the puzzle from the start.
"""
try:
    from yt_dlp.extractor.youtube.jsc._builtin.ejs import EJSBaseJCP
    from yt_dlp.version import __version__

    if hasattr(EJSBaseJCP, '_ENABLE_PREPROCESSED_PLAYER_CACHE') and hasattr(EJSBaseJCP, '_CACHE_SECTION'):
        EJSBaseJCP._CACHE_SECTION = f'{EJSBaseJCP._CACHE_SECTION}-{__version__}'
        EJSBaseJCP._ENABLE_PREPROCESSED_PLAYER_CACHE = True
except Exception:
    pass
