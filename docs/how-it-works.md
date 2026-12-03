# How it works

Notes on the three things that weren't obvious. Mostly for anyone who wants to build something similar, or fix this when a firmware update moves the furniture.

Everything here was worked out on a Go 10.3 (Gen II) Lumi, firmware 4.2, Android 15, without root.

## The Home button

The normal Android way to replace a launcher is to declare a `HOME` activity and let the user pick it as default. On this firmware that door is shut:

```
$ adb shell cmd package set-home-activity dev.inkhome/.HomeActivity
$ adb shell cmd role add-role-holder android.app.role.HOME dev.inkhome
```

Both are refused. The Home role stays with `com.onyx`.

But the stock launcher doesn't show its main screen directly. When Home is pressed, a small activity (`com.onyx/.StartupActivity`) fires an *implicit* intent:

```
action: com.onyx.intent.action.MAIN_ACTIVITY
extra:  json = {"action":"OPEN_HOME", ...}
```

Implicit means Android asks "who can handle this?" rather than being told. So Ink Home declares an activity with a filter for that action. Now there are two candidates, Android shows its usual **Complete action using** box, and once you choose **Always** the Home button belongs to Ink Home.

That activity is [`HomeRouter`](../src/dev/inkhome/HomeRouter.java). It has to be careful, because the stock launcher uses the very same intent to jump between its own tabs (`OPEN_NOTE`, `OPEN_LIBRARY`, `OPEN_STORAGE`, `OPEN_APPS`, `OPEN_SETTING`). The router looks at the `json` extra: `OPEN_HOME` goes to Ink Home, anything else is forwarded to the stock screen by explicit component name, untouched.

Two details that took a while to find:

- The router needs its **own task affinity**. Without it, Android sees that Ink Home's task already exists, brings it to the front and never runs the router again. Every tab jump in the stock launcher then lands on Ink Home.
- Ink Home's main activity must **not** declare the `HOME` category. It gains nothing, since the role is refused anyway.

## App Freeze

Not a launcher restriction, just a Boox feature that trips up every sideloaded app. With "Freeze new apps" on, which is the default, a newly installed app is disabled straight away (`enabled=3` in `dumpsys package`). Starting it fails with "Activity class does not exist", which is a confusing way to say "frozen".

Switching the app off in App Management → App Freeze fixes it for good. Updates installed over the top stay unfrozen.

## A blank quick note

In this fork Quick note opens one notebook instead (see the next section). The blank note described here is only the fallback, used when no Quick Notes notebook is set or it has been deleted.

The stock quick-note intent, `com.onyx.intent.action.QUICK_NOTE`, opens a new note on whichever template you last picked. There's no extra that changes that. The template comes from saved state inside the Notes app.

What the stock quick-note screen does next is start the note editor with a description of the note to create, as JSON in a string extra. Ink Home skips the first step and starts the editor itself with a blank background:

```
component: com.onyx.android.note/.note.ui.ScribbleActivity
extras:
  OPEN_NOTE_BEAN        = {"title":"Quick note 28 Nov 13.44","activeScene":0,
                           "pageRect":{"left":0,"top":0,"right":1860,"bottom":2480},
                           "bkGroundRes":{"type":0,"resId":"0","value":"0","visible":true}}
  CREATE_NOTE_INTENT_ID = <32 hex characters, a UUID without dashes>
```

Background type `0` is the blank portrait page and `100` the blank landscape one. Notes are allowed to share a title, so two in the same minute don't collide.

If the editor ever refuses this, the code falls back to the stock intent. You'd get the last template again, but the tile would still do something.

## Opening a particular notebook

This fork's Quick note and planner shortcuts start the same editor, but with the id of an existing notebook:

```
component: com.onyx.android.note/.note.ui.ScribbleActivity
extras:
  OPEN_NOTE_BEAN = {"documentId":"<notebook id>","title":"planner.2026","activeScene":3}
```

That's what the stock launcher sends when you open a notebook from Notes (`activeScene` 3 included). Notes opens it on the page you were last on. Leave out `title` and the editor heads the page "Create notebook", although it does open the right notebook and nothing gets renamed.

The hard part is the id. Notes keeps its notebooks in a private database, but each one also has a folder named after its id under `/sdcard/.ksync/document/`. A notebook made from a PDF keeps that PDF in `resource/content/<title>.pdf`, which is how the weekday finds `planner.<year>`: it looks for the folder that holds `planner.<year>.pdf`. That needs `READ_EXTERNAL_STORAGE`, asked for on the first tap.

A blank notebook has no such file, and its title isn't anywhere an app can read. So the Quick Notes notebook is set by id in `Prefs.java`. The easiest way to find a new notebook's id is to create it and take the newest folder in `.ksync/document/`. Opening a notebook also logs `documentId = <id>` to logcat.

## Frozen apps in the list

A frozen app is a disabled app, and `queryIntentActivities` leaves disabled apps out unless asked with `MATCH_DISABLED_COMPONENTS`. That flag also returns launcher entries apps switch off themselves (setup screens, debug tools such as LeakCanary's "Leaks"), so Ink Home only counts an entry as frozen when the whole app is disabled, and keeps hiding entries whose own activity is disabled. Disabled system apps stay hidden too, because those were switched off on purpose.

Ink Home can't unfreeze anything: enabling another app needs a system permission. Boox's App info screen has no Enable button either, so a frozen entry opens the stock screen with `"action":"OPEN_APPLICATION_MANAGEMENT"`, one tap from App Freeze.

## Jumping to the Notes tab

Library, Files and Settings each have an activity of their own (`com.onyx.action.LIBRARY`, `.STORAGE`, `.SETTING`). Notes doesn't. It only exists as a tab of the stock main screen, reached with the same intent as above and `"action":"OPEN_NOTE"`.

That jump is reliable when the stock screen is already in front. Coming from the background it's ignored about a quarter of the time and you get the last tab instead. Ink Home sends the request a second time a moment later, which helps but doesn't cure it.

Send the full JSON, every field the stock launcher sends itself:

```json
{"action":"OPEN_NOTE","extras":{},"intentFlag":-1,"returnAction":"NOTHING","tabType":-1}
```

A shorter one crashed the stock launcher on me.

## Drawing for e-ink

Nothing clever, just restraint. Pure black and one grey, no shadows, no gradients, no animation, no scrolling unless the app list is long. Icons are line drawings made in code so they're crisp at 300 dpi. Because nothing changes between visits, going home doesn't trigger a full-screen flash.
