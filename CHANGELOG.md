# Changelog

All notable changes to Seenly are documented in this file. The project follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

A release's notes on GitHub are its section here, under the highlights in `docs/releases/v<version>.md` when that file exists (`scripts/release/notes.py`). [CHANGELOG_RU.md](CHANGELOG_RU.md) is the Russian translation; both are edited together.

## [Unreleased]

## [1.0.2] - 2026-12-07

### Fixed

- The status bar's icons no longer turn dark over the dark theme while the phone's own theme is light, after the screen-capture consent or another window over the app.
- A picture opened from Seenly in a remembered search mode (the camera, a picked picture) no longer opens the results in the browser at once: it shows the dots on what Lens found. Settings → Translation → Open search results at once brings the old way back; a picture shared to "Search" opens the results either way.
- Leaving a screen no longer ends with a jump: the page slides off over the one beneath, following the back swipe. A sheet slides away after a language or a layout is picked instead of vanishing.

### Added

- Vibration on presses, with a switch in Settings → Appearance; the icons on the viewer's buttons and the home screen's actions jump when pressed.
- The arrow between the languages swaps them everywhere, the settings too, and also with the source on auto: with the language found in the text, or the second language before anything was read.
- Settings → Translation → Open pictures in: the mode a shot or a picked picture opens in, the last used (as before) or always the same one.
- The home screen's title bar is a plain one, so the actions fit without scrolling.
- The viewer's round buttons over the picture are see-through with a thin rim, and Settings → Appearance → Viewer buttons puts them on the left or the right edge, in any order, or makes them solid again.
- The preview on Overlay & style is pinned at the top while the settings scroll under it (beside them, turned on its side); the pin button lets it scroll away again. Every change washes the new look in over the old one, so even a small difference shows.
- Settings → Appearance → Tabs instead of chips (experimental): the settings' choices between a few values, the overlay preview's samples, the viewer's modes and the translator's engines become a track with a pill that slides to the choice.
- About and updates are one sheet that rises from the bottom, opened from the new ⓘ on the home screen (with a dot while an update waits) and from Settings: Seenly's version and the update right under it (check, download with progress, install, the release page), What's new and GitHub, the update switches, then what goes where and the licences.
- Long explanations in the settings, on About and on the home screen fold to a line or two with an ⓘ; a tap on it, or a long press on a switch's row, unfolds them.
- The text translator is redone. Everything to touch is at the bottom, by the thumb: the engine on a sliding track, the languages, and a large field with Paste, clear and the length; the translation sits right above them and only it scrolls. A translation card names its language and engine and can be copied, shared or translated back (the text goes into the field and the languages swap); other wordings come as chips and the dictionary in a card of its own. Compare, a button of its own beside the engines, asks every enabled engine at once, a card each as it answers. With the field empty, Recent holds the latest translations; a tap brings one back.
- Style in the viewer's translation panel opens a sheet over the page, which stays undimmed: the layout, font, size, outline, how the original is covered, the text's colour and the background behind it change on the picture at once. Presets save the lot under a name (Manga, say) and put it back with a tap; Reset returns to the defaults.
- The screen translator's Game mode, for games whose screen never rests: it translates when something new appears and stays, such as a dialogue box or its next line, and lets animation, flashes and a ticking score go by. A tap on the bubble translates at once.

- The viewer's crop button is there for every picture, the camera's photos too, not only with Only the page in screenshots on: the part framed by hand is what is sent for translation; the setting only decides whether Seenly looks for the page by itself.
- Motion: a translation washes over the page from the top as it comes in, after the band of light that ran down the page while it was read; a translation of typed text, or of a selection, settles out of a shuffle of its own letters; copy buttons turn into a tick for a moment; a history entry pulled to the left crumbles to dust; pulling a side or corner of the translated part shows a loupe over the finger; the camera's brackets lock on to a code with a ping, follow it smoothly and fade when it goes. They move with the theme's springs.
- The `motion` module: these pieces as a small Compose Multiplatform library without Material or anything of Seenly, for other apps to take (see `motion/README.md`).

## [1.0.1] - 2026-12-01

### Fixed

- Barcodes and PDF417 in pictures are found again, and so are Data Matrix and Aztec codes around the middle of a picture, as before 1.0.0: its new QR reader knows only QR codes, and nothing looked for the others. The camera was not affected.
- English texts no longer show a backslash before an apostrophe.
- About names Berkeley SoftFloat, part of the OpenCV built into Seenly, and the APK carries the licence notices.

### Added

- Settings → Translation → Only the page in screenshots (off by default): in a screenshot of a reader, Seenly finds the page and sends only that for translation, without the status bar and the reader's bars. It looks for a block with straight edges on a plain dark background, on the device and without a model; when the background is light (it could be the page's own paper), the edges are not clear, the blocks could be panels or there is other text around, the whole picture is sent. The viewer darkens what was left out, and its crop button changes the frame, sends the whole picture or looks for the page again. A frame set by hand is kept until the app is closed. Visual search, the camera and the screen translator are not affected.
- The google flavor tries ML Kit's scanner on a picture when the open readers find no code. It reads on the device; Google Play services download it when it is first needed.

## [1.0.0] - 2026-11-27

### Added

- A layout for a turned phone and for tablets: the dock becomes a rail at the left edge with the camera at its head; the home screen and text translation get two columns, history a grid, the settings pages two columns of cards; the viewer's controls move into a panel beside the picture, which keeps the whole height; the camera's shutter, torch and gallery stand at the right edge beside the frame.
- Settings → Appearance → Light camera: a light screen around the camera frame with dark buttons, instead of black.
- The camera sleeps when the phone lies still or sees nothing (face down, in a pocket) and wakes when the phone moves, the screen is touched or the shutter pressed.

### Changed

- Turning the phone no longer restarts anything: the camera keeps running through the rotation and every screen keeps its place.
- The camera rises over the screen that opened it and sinks back into it, instead of a black-to-light cross-fade; a back swipe shrinks it with the finger and fades it only near the end.
- Switching the app's language or the system's dark mode happens in place, without the screen going blank; a new theme or colour fades across.

### Fixed

- QR codes in pictures, such as one photographed off a monitor, are found again and framed where they are: Seenly reads them with WeChat's open QR decoder, built from source with the part of OpenCV it needs (about 3 MB per APK, 2 MB on 32-bit ARM), in both flavors.
- The camera no longer goes dark when the phone is turned.
- A QR code's frame stays on the picture after its card is closed; tapping the code brings the card back.
- The status bar's icons follow the app's theme (and the camera's background while it is open), also right after starting and after a language or theme change, instead of vanishing on a dark screen.

## [0.6.1] - 2026-11-27

### Changed

- Google account (experimental): Lens requests are now signed the way Chrome's “identity delegation” signs them: the account's cookies, its address in the hash, and Google's own host for signed requests. Signing in inside the app finds the account's address by itself; with pasted cookies Seenly asks Google for it and, if Google does not say, asks you. The account page says whether requests can be signed. If Google refuses the session in the middle of a search, the search starts over anonymously instead of failing.

## [0.6.0] - 2026-11-27

### Added

- Settings → Translation: “Search in the Google app”. Visual search hands the picture, or the part you circled or tapped, to Google Lens in the Google app instead of Seenly's own search; a picture Lens may not take is converted to JPEG first, and without the app Seenly searches itself. Off by default; Ask AI stays in Seenly.

### Changed

- Releases come as one APK per processor type (arm64-v8a, armeabi-v7a, x86, x86_64) plus a universal one, for both flavors. The google APK for a typical phone is 22 MB instead of 35, the foss one 5 MB instead of 9; the in-app updater downloads the APK for the phone's own processor.

### Fixed

- 0.5.2 could crash when coming back to Seenly: the stale connections were let go on the main thread.

## [0.5.2] - 2026-11-27

### Added

- Settings → Translation: open links (search results, Ask AI, codes) in a sheet over Seenly, a full tab, or the browser app.

### Changed

- Visual search: the first tap on a dot frames the area that would be searched, with a “Search this” button; a second tap on the dot or the button opens the search.
- A failed search shows at the top and hides itself after a few seconds.
- A picture shared from another app, opened with Seenly or sent by the assistant goes back to that app when you close it, instead of leaving you in Seenly's home screen.
- Opened to search (the share sheet's Search, or the camera's remembered mode), the picture's search opens by itself instead of only showing the tappable dots.

### Fixed

- Back in front after a while away, Seenly's first requests could hang for minutes on connections dropped in the meantime (the search then never opened); stale connections are let go on return, dead ones are found within seconds, and a Lens request left unanswered for 25 seconds is sent once more before it fails.
- Opening a picture in the Search mode could open the search sheet and then a separate browser, or nothing when Seenly was already running; it now waits until Seenly is in front, retries a dropped connection once, and one picture uploads once.
- Taps on the picture behind an open search sheet opened a separate browser, and closing a shared picture there did not go back to the app it came from.
- The second language: results are no longer reused after it is changed or turned off, screen translation forgets screens translated with the old one, and text engines that report “already in this language” now translate into it.
- Reading codes no longer decodes big photos at full size and skips folders and history.
- Reopening Seenly from Recents no longer opens an old shared picture again.
- Share-sheet entries are labelled in the newly chosen language right away.

## [0.5.1] - 2026-11-27

### Fixed

- When the second language took over, the language buttons still showed the target from the settings. They now show what the page or text really is: the detected language in place of “Auto”, and the language it went into, both with an “auto” mark.
- Pictures picked from the camera screen or by holding the camera button now open in the camera's remembered mode too; before, only shots did, so the mode seemed to reset.

### Changed

- Viewer: rotate, the eye and folding the panel stand in a column at the right edge, so the language buttons get the whole width.

## [0.5.0] - 2026-11-26

### Added

- Quick entries in the system share sheet for pictures: Translate, Get text, Search and Ask AI, each opening the picture straight in that mode. Each can be turned off in Settings → Translation.
- QR codes and barcodes are read in pictures from the gallery and shared ones too, with the same card as the camera's (open, copy, Wi-Fi password).
- Second language (English by default): with the source on auto, text that is already in your target language is translated into the second one instead. Works for pictures, screen translation and typed text; can be turned off in Settings → Translation.
- Hold the camera button in the dock to pick pictures from the gallery without opening the camera.
- Camera: a shot opens in the mode you last picked for one (translation, text or search).
- Screen translation: an “Open Seenly” button in the bubble’s menu.
- Screen translation: “Translate right away” can be turned off, so turning it on, picking a mode or “Done” waits for a tap on the bubble.
- Screen translation: how dark the screen goes behind the menu and behind a “This screen” translation, in Settings → Screen translation.

### Changed

- Updates: when Seenly may not install apps yet, the system page to allow it opens by itself, and the install goes on when you come back with it allowed.

## [0.4.0] - 2026-11-25

### Added

- A proxy for the app's own requests, in Settings → Network: none, the system's, HTTP or SOCKS5, with an optional user name and password and a "Test connection" button that makes one small request through what is on screen and reports the time or the error. It covers Lens scans and search, the text translators and the updater, and takes effect without a restart. Not covered, and the page says so: Google's sign-in page inside the app, on-device model downloads and links opened in the browser. A proxy that is set but cannot be reached fails requests instead of letting them out directly. The password is kept with the other secrets (encrypted on Android) and goes into a settings export only when asked.
- A live preview on the overlay page: a made-up sign and a manga panel drawn with the current layout and style, by the same code as real pages.
- Viewer gallery: a grid of a folder's or a set's pictures with marks for translated and failed pages, and a strip of thumbnails under the picture to jump or scrub through pages.
- Pull a picture down to put it away: it follows the finger and lands in its thumbnail. The system back gesture draws it back with its progress.
- Hold a picture for quick actions (copy, share, save, translate again); hold the eye to peek at the original.
- The viewer's panel folds down to one row (languages, rotate, the eye) with the arrow beside the eye, and stays folded until unfolded. With every control hidden by a tap, a small see-through eye stays in the corner to switch the translation on and off.
- Share the translated picture, the text, or both; save the translated picture to the gallery.
- Pages read before open without a request, also offline. The next pages of a folder are translated ahead, and a folder reopens at the page it was left at.
- Screen translation: copy the translated text or the original from the bubble menu.
- Screen translation: the bubble tucks itself against the screen edge when left alone and steps out of the picture while "This screen" captures, so text under it is translated too.
- Screen translation: a notification with a way back when the system ends the screen capture or the accessibility service is switched off; with the accessibility service, the bubble returns by itself after the system kills the app.

### Changed

- Settings is no longer one long list. The tab opens on a card that says what Seenly is set to do (languages, layout, theme, AMOLED, on-device mode, proxy, colour) and changes most of it in place, over a grid of tiles for Translation, Overlay & style, Screen translation, Appearance, Network, Updates, App and Experimental; each tile shows what is set inside and opens its own page. Choices between a few values are chips instead of radio lists, and every page has its current state under the title.
- Documents, screenshots and photos of screens are typeset as a page: running text is re-wrapped in its own paragraph on the original's lines, with its alignment and indent, and text that was one size in the original is one size in the translation.
- A translated line that needs more room runs on only into space the picture shows to be empty; lines are no longer enlarged over neighbouring text, icons or the picture's edge.
- Manga: columns of one bubble that Lens returns as separate pieces are put back together; text keeps clear of small side lettering Lens did not read and of the bubble's outline, and bubbles on a page share one size. Erasing in a bubble uses the bubble's own colour and stops at its outline.
- Long strips (webtoons, long screenshots) are shown at the screen's width, sharp, and scrolled.
- "Copy" and "All text" follow the reading order of a manga page.
- Auto and Area: the translation is hidden the moment a finger touches the screen, and after a scroll the lines already translated go back up at once where they are now, while the rest is being translated.
- Auto and Area: parts of the screen that never hold still (a spinner, a GIF, a video in a corner) no longer block or hide the translation.
- Auto and Area use less battery: nothing is captured while paused, in the menu or with the screen off, and a still screen is looked at less often.
- The area remembers its place separately for portrait and landscape.

### Fixed

- Auto with the accessibility service sent a request for every frame of a scroll and then waited up to three seconds before translating the page it stopped on.
- With no connection, Auto showed a "couldn't translate" message over and over; it is shown once, and the bubble turns red.
- With screen recording, Auto could do nothing after un-pausing or closing the menu until the screen moved.
- A picture shared while another was open showed the previous one.
- Memory grew with every page of a long chapter.
- A page could stay on "Recognising text…" for good after a cancelled request.

## [0.3.0] - 2026-11-25

### Added

- Colour presets in Settings → Appearance: from the wallpaper (Android 12+), violet, blue, teal, green, amber, red, pink or monochrome; the screen-translation menu follows them.
- AMOLED black: a pure black background in the dark theme.
- Three line-by-line refinements in Settings → Style, each Auto, On or Off: one text size per paragraph, widening a line from its aligned edge instead of both sides, and setting body-text paragraphs as one block. Auto decides for each paragraph from its shape (line sizes, a common edge, line spacing).

### Changed

- The Google account moved to Settings → Experimental and says what is known: Lens refuses cookie-signed requests (HTTP 401, it wants Chrome's own sign-in), so requests stay anonymous either way.

### Fixed

- Camera: the viewfinder showed a tighter frame than the photo it took; it now shows the whole 4:3 frame.
- Google account: when Google refuses the session, the app now shows Google's own reason on the account page and in the notice.

## [0.2.0] - 2026-11-25

### Added

- In-app updates: the app checks GitHub for a newer release on start (at most twice a day; can be turned off) and from Settings, shows the release notes, downloads the APK for your build, verifies it against the release's SHA256SUMS and hands it to the system installer. Betas are offered only if you ask for them.
- "What's new": after an update the app shows the changes of the new version once, in the interface language; it is also in Settings.
- The `google` build now has on-device recognition and translation (Google ML Kit): an automatic fallback when Lens cannot be reached or refuses, an "always on-device" mode in which images never leave the phone, and an "On-device (ML Kit)" text translator. Language models are downloaded on demand (over Wi-Fi only, if you wish) and can be deleted. A page scanned this way is marked, since it reads and translates less well than Lens.
- Optional Google account: sign in inside the app, or import cookies exported from a browser, and Lens requests go out signed in. The cookies are stored encrypted on the device, sent only to Google, and left out of a settings export unless you tick the box. If Google refuses the session, the app goes back to anonymous requests and says so once.

### Changed

- The `foss` build is checked on release to contain no ML Kit, Google Play services or Firebase code. Until now the two builds were the same.

## [0.1.0] - 2026-11-24

### Added

- Translate an image in place: share it into the app, open several from the gallery, or open a folder and swipe through it. Signs and screenshots are translated line by line; manga bubbles are re-flowed and shaped to the bubble.
- Tall images (webtoons, long screenshots) are scanned in full-resolution bands cut at plain rows, not through panels.
- Screen translation from a floating bubble over any app: This screen, Auto (translates whenever the picture stops moving and remembers screens it has already seen) and Area (inside a frame you place).
- Optional accessibility service: an opaque translation over the screen and no screen-recording consent; it reads no events and no window content.
- Text selection on the image: copy the original or the translation, translate or search the selection; export the translated picture.
- Visual search: circle something, or tap a dot Lens found.
- Text translators for typed and selected text — Google, Bing, Yandex, DeepL, LibreTranslate, OpenAI-compatible and more — in your order, with fail-over.
- Rotate a photo taken sideways; the rotated page is scanned again.
- Camera: tap to focus and meter, long press to lock, an exposure slider and a "screen" preset for photographing monitors.
- History, settings export and import (translator keys included), light and dark themes.
- English interface with a Russian translation; the app's language can be chosen apart from the system's.
