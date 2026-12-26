# Device verification before public release

Automated tests cover recorded provider data and simulated Android behaviour. Record device, OS version, locale, build hash and result for each field check below. These are outstanding checks, not a list of completed tests.

| Area | Device exercise | Expected behaviour |
| --- | --- | --- |
| Install | Install the signed APK on Android 8, Android 13 and a current Android 16 device | No signature error. First run offers city search and location. |
| Location | Deny access, search manually, then enable approximate and precise in separate trials. Disable location services. | Search remains usable. An allowed fix refreshes the correct area. A failed fix leaves an explanation. |
| Forecast | Compare local time, hourly precipitation, UV and ten days against the provider response for cities across midnight. | Units, city and date labels match. Missing readings remain unavailable. |
| Offline | Save two cities, enter airplane mode, kill the process, reopen and switch between them. | Saved forecasts survive with their timestamps. An uncached search fails gracefully. |
| Map | Open radar, zoom and drag across the dateline. Scrub time, then disconnect and retry. | Tiles and location pin remain aligned. Failures are visible. No cached blank map is presented as clear weather. |
| Alerts | Check a location with a genuine NWS alert, one without and a location outside coverage. | Source, expiry and text agree with the NWS. No unsupported all-clear message appears. |
| Widget | Add, resize and tap the widget. Change location and units, then remove the selected city. | Values follow the selected place. Empty state opens the app. |
| Scheduling | Allow and deny notifications, reboot, wait through a scheduled run, test battery saver. | Notification honours permission. Background refresh uses the stored location. Verify behaviour after Android defers work. |
| Rendering | Test portrait and landscape, a tablet, large font, gesture insets and TalkBack. Record frame timing at 60 Hz and 120 Hz with Perfetto. | Controls remain reachable. Verify frame pacing during storms and long scrolling, and confirm animation pauses in background. |
