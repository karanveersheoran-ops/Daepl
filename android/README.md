# Dushyant's Demeter: the Android app

A small WebView app for phones, tablets and Android TVs (package `app.demeter.plantpanel`).

- The panel itself is `../index.html`, the page on this website. The app fetches it when it starts and every 6 hours,
  keeps the last copy it got, and falls back to the copy built in (`assets/panel.html`, a copy of `index.html` at build time)
  when the website can't be reached. So a change to `index.html` reaches every phone and TV without a new install.
- The page runs on the base address `https://web.asean.v-iec.com/plant-panel`, as the V-IEC cloud expects.
- The plant SCADA (share-link) password is not in the app or on this website: the page asks for it once on each device.
- `Android.saveFile / openFile / shareFile`: the only things the page can ask of the phone (the data-log Excel sheet).

Building: `build.sh` (Ubuntu's `aapt`, `dalvik-exchange`, `zipalign`, `apksigner`, `android-sdk-platform-23` packages).
Put `index.html` into `assets/panel.html` first. The signing key is **not** in this repository; the owner keeps it.
An APK signed with another key can't update an installed one: the old app has to be uninstalled first.

- Home screen widget (v4.1): `Widget` draws it, `WidgetJob` runs the panel page out of sight about every 15 minutes and the page hands its figures over through `Android.widget(json)`, so the widget and the app show the same numbers.
