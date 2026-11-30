# Feasibility report

Verdict: feasible, with caveats. The platform pieces below are documented Android APIs, but I could not compile
or run this project in my environment (no Android SDK, no network, no devices). Treat the "reliability" notes as
things to confirm with the testing checklist on your real phones.

## 1. Can the Client detect an incoming cellular call with the app closed?

| Mechanism | Needs | Caller number | Works when app is closed | Verdict |
|---|---|---|---|---|
| `CallScreeningService` (ROLE_CALL_SCREENING) | User grants the role once | Yes, from `Call.Details.getHandle()` | Yes, system binds the service | Best for the number |
| Manifest receiver `ACTION_PHONE_STATE_CHANGED` | READ_PHONE_STATE; READ_CALL_LOG for the number (API 28+) | Only with READ_CALL_LOG, often in a 2nd broadcast, deprecated extra | Yes (exempt from implicit-broadcast limits) | Fallback + call-end detection |
| `TelephonyCallback.CallStateListener` (API 31+) / `PhoneStateListener` | READ_PHONE_STATE | **No number** on API 31+ | Only while a process/service is alive | Used by the optional always-on service for call end |
| Default dialer / InCallService | Becoming the default phone app | Yes | Yes | Rejected: too invasive |

Recommended: **CallScreeningService as primary, PHONE_STATE receiver as fallback, optional always-on foreground
service for reliability.** The role is needed because since Android 9/10 the platform restricts caller numbers
(privacy), and the screening role is the sanctioned way for a non-dialer app to see them. The service answers
`respondToCall()` in a `finally` block with a default "allow" response, so it cannot block or delay a legitimate call.

## 2. Restrictions that apply, and the closest working behavior

* **Silent / Vibrate -> Normal.** `AudioManager.setRingerMode()` and `setStreamVolume()` throw `SecurityException`
  when Do Not Disturb is active unless the app has Notification Policy Access (Android 6+). The app requests it
  through the settings screen. Without it, the app still rings: the alarm plays on `STREAM_ALARM`, which is not
  controlled by the ringer mode, and the app sets the alarm volume to maximum.
* **Do Not Disturb "Total silence" / "Alarms only" off:** an alarm can still be muted by Total Silence. With DND
  access the app lifts the filter and restores it afterwards. Some OEM "Silent" implementations are stricter;
  I cannot confirm every vendor.
* **Foreground service start from background (Android 12+).** Starting `AlarmService` from a screening/receiver
  callback can be refused. Exemptions that apply to this app: an already-running foreground service (the optional
  always-on mode), the "display over other apps" permission, and the battery-optimization exemption. If it is still
  refused, `AlarmController` catches the exception and plays in-process plus posts a full-screen notification.
  Whether the screening-service callback itself is exempt on your Android version is something I could not verify:
  test it.
* **Foreground service types (Android 14+).** `mediaPlayback` for the alarm, `specialUse` (with the subtype
  property) for the always-on listener; both need their own permissions, which are declared.
* **Full-screen intent (Android 14+).** Non-calling/alarm apps must be granted it by the user. The setup screen links to it.
* **Notifications (Android 13+).** POST_NOTIFICATIONS is a runtime permission.
* **Caller ID can be hidden or spoofed.** A hidden number gives no number. The policy menu decides: strict (ignore),
  ring on hidden numbers, or ring on any call. Caller IDs can be spoofed by a determined third party, so this is
  not a security boundary; the worst case is your own phone ringing loudly.
* **Cost / voicemail:** the Master's call is a real call and may be billed. If the Target phone is off, busy, or has
  call-forwarding, it may never ring. If you ring it repeatedly, the carrier may route to voicemail after ~20-30 s;
  with "Reject the call" enabled the Client rejects the call at once and keeps the alarm going.
* **Android 10-16.** minSdk 29, targetSdk 36. The APIs used all exist from API 29, with `Build.VERSION` branches for
  31 (TelephonyCallback) and 34 (FGS types, full-screen intent). OEM battery managers (Xiaomi, Huawei, Samsung, etc.)
  may still kill background apps: use the battery exemption and each vendor's "autostart" setting.

## 3. Master side

* `ACTION_DIAL`: opens the dialer with the number, no permission, user taps call. `ACTION_CALL`: places the call
  immediately, needs CALL_PHONE. The app uses `TelecomManager.placeCall()` (same permission) to choose the SIM,
  and falls back to `ACTION_DIAL` if direct calling is not allowed or the "confirm in dialer" switch is on.
* STOP uses `TelecomManager.endCall()` (ANSWER_PHONE_CALLS). Status shows the call state (idle / dialing or in call)
  and cellular service state; Android does not tell an app that the remote phone is ringing.

## 4. Privacy

Neither app declares INTERNET, uses Firebase, or sends any data. The authorized number is in app-private
SharedPreferences. There is no background recording, just a call-state check and a permanent notification in
always-on mode.
