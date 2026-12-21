# Multi-connection video download

Spoofed non-SABR clients (visionOS, Android VR Downgraded) make the app download `/videoplayback` byte ranges, one request per ~10 s segment. googlevideo limits each request, while concurrent requests for different parts of a range add up. The patch therefore splits a range into chunks, downloads them concurrently and delivers them strictly in order (`docs/adr/0002-split-ranges-over-the-apps-cronet.md`).

## Hook (YouTube 21.35.448)

The UMP media data source (`anmz` in 21.35.448, `alai` in 21.16.256; found by strings `/videoplayback`, `ump`, `range`) wraps media3 `CronetDataSource`. Its open/read/close get a call into `ThreadRipper`; `-2` means "not handled, run the app's code". When handled, the hook still calls BaseDataSource transferInitializing/transferStarted/bytesTransferred so the app's bandwidth meter and ABR see the real transfer. Chunk requests use the app's own `CronetEngine` (HTTP/3), GET with `&range=`; the app's own requests are POST without body.

Not handled (left native): ranges below `min_split_kib`, unknown length, SABR (`sabr=1`, request bodies), live (`sq`, `live=1`), non-googlevideo hosts. If the first response is not 2xx (e.g. 403), the range goes back to the app so its own error handling runs.

Why `anmz` is the same point as `alai` (decompiled 21.35.448 against the 21.16.256 build with our hooks, `.local/yt-src-21.35.448/`, `.local/yt-src-21.16.256-tr/`): it is the only class with all three strings; it `extends der implements dfv` (BaseDataSource, HttpDataSource) and wraps a `dfv` (`this.c = dfv instanceof dhh`, the Cronet data source); `b(dff)` is open (`J`, one parameter, adds `ump=1` and `range=` to `/videoplayback`), `a([BII)I` is read, `f()` is close (the only no-argument void method that writes the opened flag `e`). The method bodies match `alai` line for line apart from names. In `der`, `i(dff)` is transferInitializing, `j(dff)` transferStarted (the one that stores the DataSpec) and `g(int)` bytesTransferred, which is what the patch's structural lookups pick.

## Official Morphe Patches 2.1–2.6 changes on the same path

Checked against Morphe Patches 2.6.0. None of them touches `anmz`; they hook the inner Cronet data source and every Cronet request builder, so they also see our chunk requests.

- `6a8b5a9` (slow in-app downloads), `e85a558` (only shorten ranges of priority data sources): every Cronet `UrlRequest.Builder.build()` is hooked. `isPlainStreamRequest` turns a plain-stream request of a spoofed client into GET without body; ours already are. `limitPlainStreamRange` cuts ranges above 10 MiB, but only on a thread where a priority data source (saved videos) has just opened. Playback is unaffected. Our chunks are 1 MiB by default, so only `chunk_kib` above 10240 on a saved video would get a shortened response, which `Session` retries (`Retry chunk` in the log). No conflict.
- `256dc71`, `29f57c4` (freeze on a SABR error instead of a range): a UMP response whose first part is a SABR error fails with HTTP 503, and the retry is sent without `ump=1`. Our chunk URLs never carry `ump=1`, so this only acts on native ranges. A retried range comes through our open hook again. If it builds its first chunk on the thread that saw the error, the official retry flag is used up on our request; our request already has no UMP, so the result is the same as the official intent. No conflict.
- `a34f78b` (21.46+ native media requests): not on 21.35.448. From 21.46 a server config can make the app start media requests natively, past both the official hooks and ours; the official fix gives the native factory nothing, so the app falls back to its own data sources. Not supported here (only 21.35.448 is a verified target).
- `e1eaba5` (SABR readahead cap): SABR only, which this patch leaves alone. Preload combines with it as with any client (`docs/preload.md`).
- 2.2.0 `369f555` (Android VR player config takes the app's buffering fields): changes the thresholds the app's LoadControl uses, not the hooks (`docs/preload.md`).

To confirm on the phone (`debug.tr.log=true`, logcat tag `ThreadRipper`): `Open itag` lines for spoofed ranges (the hook handles them), `Native` lines with `c=` showing the client, few `First response` lines (a non-2xx first response, such as a 503, hands the range back to the app), `Retry chunk` only rarely.

## Request priority

With equal-priority chunks a slow first segment delayed startup (`docs/measurements.md`, Startup), so `Session` lowers the Cronet priority of each chunk with its distance from the read position: the chunk the player waits for goes first.
