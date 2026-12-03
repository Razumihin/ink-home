<p align="center">
  <img src="docs/icon.svg" width="88" alt="Ink Home icon">
</p>

# Ink Home

A quiet home screen for Boox e-ink tablets. Black on white, two typefaces, nothing that moves.

> **This is a fork** of [YadaCoder/ink-home](https://github.com/YadaCoder/ink-home), changed for one person's Go 10.3. What's different from the original:
>
> - **Frozen apps are listed.** Apps Boox has frozen show greyed out with "· frozen" after the name, instead of vanishing. Tapping one opens Boox's App Management, where App Freeze can unfreeze it.
> - **The mark opens Termux.** Tap the icon on the status line to open Termux. Holding the status line still opens the personalize screen.
> - **The weekday opens the planner.** Tap the weekday at the top to open this year's planner notebook in Boox Notes, the one called `planner.<year>`.
> - **Quick note opens one notebook.** Quick note opens a notebook called Quick Notes instead of making a new notebook each time.
>
> The Termux package and the Quick Notes notebook are set in [`Prefs.java`](src/dev/inkhome/Prefs.java), and the Quick Notes notebook is set by its id, which is different on every tablet. See [Rough edges](#rough-edges) before using this fork on your own device. There are no releases here; build it yourself. Everything below is the original README, updated where these changes make it wrong.

<p align="center">
  <img src="docs/home.png" width="520" alt="Ink Home on a Boox Go 10.3">
</p>

I bought a Go 10.3 for reading and for planning my work. The stock home screen always felt like a phone launcher stretched over paper, and since firmware 4 Boox no longer lets you pick a different one. So I wrote my own, and found a way to put it behind the Home button without root.

## What's on the page

- **The date**, big, with the time next to it. Tap the weekday to open this year's planner notebook (`planner.2026` in 2026).
- **Notes, Library, Quick note.** Quick note opens one notebook, Quick Notes, so quick notes don't pile up as separate notebooks. If that notebook is gone it falls back to a new blank page.
- **Files, Settings, Boox home.** The stock screen is always one tap away.
- **Every installed app**, in alphabetical order. Tap to open, hold for its app info. Apps Boox has frozen are greyed out and marked "frozen"; tapping one takes you to Boox's App Freeze settings.
- **The year so far**, one block per month.
- **A status line** with your name, your title and a small icon, plus uptime, Wi-Fi and battery. Tap the icon to open Termux. Hold the line to change what it says.

No account, no network access, no background service. The first tap on the weekday asks for storage access, which is only used to find the planner notebook. The APK is about 700 KB, most of it fonts.

## Will it work on my Boox?

| Device | Firmware | Status |
| --- | --- | --- |
| Go 10.3 (Gen II) Lumi | 4.2 | Works, this is my daily device |

That's the only one I own. It should behave the same on other models running firmware 4.x, but I can't promise that. If you try it, please [open an issue](https://github.com/YadaCoder/ink-home/issues) with your model and firmware, whether it worked or not, and I'll keep this table honest.

## Install

1. Build the APK (see [Build it yourself](#build-it-yourself)) and install it. This fork has no releases. The [original's releases](https://github.com/YadaCoder/ink-home/releases/latest) don't have the changes listed at the top.
2. Unfreeze it: **Apps → ≡ → App Management → App Freeze**, switch Ink Home to **OFF**. Boox freezes every newly installed app, and a frozen app can't open.
3. Go home the way you normally do. A box asks which app to use. Pick **Ink Home**, then **Always**.
4. Hold the black line at the bottom to add your name.

The [install guide](docs/install.md) has the long version, with a screenshot and what to do when a step doesn't go as described.

## Make it yours

Hold the black status line. You get a screen for your name, your title and one of twelve icons.

<p align="center">
  <img src="docs/personalize.png" width="420" alt="The personalize screen">
</p>

Want different tiles, another font, your own icon in the list, or a different app name? That takes a rebuild, which is one script and about ten seconds. See [customizing](docs/customize.md).

## Going back

Nothing here is permanent.

- Tap **Boox home** whenever you want the stock screen.
- To give the Home button back to Boox: **Apps → ≡ → App Management → App Info → Ink Home → Open by default → Clear default preferences**.
- Or just uninstall it. Home goes straight back to the stock screen.

## Rough edges

- The **Notes** tile sometimes opens the stock screen on whichever tab it was last showing instead of Notes. Roughly one time in four for me. Tap Notes in the sidebar when it happens.
- **Quick Notes is set by id.** Boox Notes doesn't store notebook titles where an app can read them, so the notebook Quick note opens is set by its id in [`Prefs.java`](src/dev/inkhome/Prefs.java) (`quickNoteId`). The id there belongs to one tablet. On yours, create the notebook, find its folder under `/sdcard/.ksync/document/` (the newest one), and put that folder name in `quickNoteId`. Leave it empty to get a new blank note each time, as in the original.
- **The planner is found by its PDF.** The weekday looks for `/sdcard/.ksync/document/<id>/resource/content/planner.<year>.pdf`, so it only finds planners made from a PDF and named `planner.<year>`. Other notebooks won't be found.
- **The mark opens Termux.** The package is `markApp` in [`Prefs.java`](src/dev/inkhome/Prefs.java). Without Termux, tapping the icon just shows a message.
- **Frozen apps can't be unfrozen from Ink Home.** Only Boox can unfreeze them, and Boox's App info screen has no Enable button, so a frozen app's entry sends you to App Management. Switching off auto-freeze for new apps there stops it happening.
- It's laid out for portrait. Landscape works but nobody has made it pretty.
- All of this leans on how firmware 4.2 behaves. A Boox update could break it, and if one does I'll say so here.

## Build it yourself

You need a JDK and the Android SDK. No Gradle, no dependencies.

```sh
./build.sh           # writes build/ink-home-<version>.apk
./build.sh install   # and installs it on the connected tablet
```

More in [building](docs/building.md). With a very new JDK (27 here), the `d8` in build-tools 34 crashes. Build-tools 37 works. If you're curious how an app that isn't allowed to be the launcher ends up behind the Home button anyway, that's in [how it works](docs/how-it-works.md).

## Licence

[MIT](LICENSE). The bundled fonts, [Literata](https://github.com/googlefonts/literata) and [JetBrains Mono](https://github.com/JetBrains/JetBrainsMono), are under the SIL Open Font License. Copies are in [`licenses/`](licenses).

Not affiliated with Onyx or Boox.
