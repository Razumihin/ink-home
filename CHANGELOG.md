# Changelog

## 1.1.0

- Apps frozen by Boox now show in the list, greyed out with "frozen" after the name. Tapping one opens Boox's App Management, where App Freeze can unfreeze it.
- Tapping the mark on the status line opens Termux. Holding it still opens the personalize screen.
- Tapping the weekday opens this year's planner notebook in Boox Notes (the notebook called planner.<year>). Needs storage access, asked for on first tap.
- Quick note opens one notebook (Quick Notes, set by id in Prefs) instead of making a new notebook each time. Falls back to a new blank note if that notebook is gone.

## 1.0.0

First public release.

- Home screen: date and time, Notes / Library / Quick note, Files / Settings / Boox home, app list, year bar, status line.
- Takes over the Home button on firmware 4.2 without root.
- Quick note opens a blank page instead of the last used template.
- Personalize screen for name, title and one of twelve icons. Hold the status line to open it.
- App icon.

Tested on a Go 10.3 (Gen II) Lumi, firmware 4.2.
