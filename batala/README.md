# Batala CBG: the live panel of the Batala CBG plant (Gujarat Gas)

Made by Greenedge Biogas Consulting. Website: `index.html` here (https://karanveersheoran-ops.github.io/Daepl/batala/), Android app: `BatalaCBG.apk`, source in `android/`.

- Live values come from the plant's Automated SCADA (the Batala V-Box `batalajain`, V-IEC cloud share link of the project "Batala-Gujarat Gas"). The share link's password is not in the page: each device is asked for it once.
- The gas day runs 06:00 to 06:00. Sold figures are worked out from the V-Box's 5-minute log (group `Batala_5Min`): the steel pipeline meter's Vb at the first row after 06:00, against its reading now.
- The MDPE line's RPD meter is not on the V-Box yet. When it is, give its tags the names `MDPE_Vb`, `MDPE_Vm`, `MDPE_Qb`, `MDPE_Qm` on the SCADA page, add `MDPE_Vb` and `MDPE_Qb` to the log group, and put their log ids into `LOGCOLS` in `index.html` (the two `id: null` lines). Nothing else needs changing.
- While the analyser's RS485 link to the PLC is down, CO2/O2/H2S/GCV/NCV/density read exactly 0 in the PLC. The panel then says "No analyser signal" and gives no kg figure, rather than showing 0.00 % as a reading.
- The Android app (package `app.greenedge.batala`) fetches `index.html` from this website when it starts and every 6 hours, with the copy built in as a fallback, so a change here reaches every phone and TV without a new install. `android/build.sh` builds it with Ubuntu's `aapt`, `dalvik-exchange`, `zipalign`, `apksigner` and `android-sdk-platform-23`. The signing key is not in this repository.
