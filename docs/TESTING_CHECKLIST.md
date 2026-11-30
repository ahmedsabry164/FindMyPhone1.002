# Real-device testing checklist

Use two real phones with SIMs. Emulators cannot do this.

## Setup
- [ ] Build and install `client` on the Target phone, `master` on the Master phone.
- [ ] Turn off Wi-Fi and mobile data on both phones (airplane mode OFF, SIM calls only). Everything must still work.
- [ ] Client: grant steps 1-6 on the setup screen; all rows show a tick (or note which Android refused).
- [ ] Client: save the Master's number in a different format than the Master shows (e.g. `0101...` vs `+20101...`).
- [ ] Master: grant permissions, pick a SIM (dual-SIM) and enter the Target number.

## Detection
- [ ] Target silent, screen locked, app swiped away: press RING MY PHONE -> alarm sounds within ~2 s of ringing.
- [ ] Target in Vibrate. Target in DND (priority only). Target in DND (total silence).
- [ ] Target idle for 30+ minutes (Doze), then call. Repeat with always-on mode ON and OFF.
- [ ] Reboot Target, do not open the app, call (always-on mode ON).
- [ ] Call from a third phone (not authorized) -> NO alarm and the call rings normally and can be answered.
- [ ] Master with caller ID hidden -> behavior matches the chosen policy.
- [ ] Screening role revoked -> fallback receiver path still works (check with READ_CALL_LOG granted).

## Audio
- [ ] Before the test note ringer mode and ring/notification/alarm volumes; after STOP they are restored.
- [ ] Alarm audible at full volume, vibrates, keeps playing 2+ minutes with screen off.

## Stop behavior
- [ ] "Stop when call ends": Master presses STOP -> alarm stops on the Target.
- [ ] Answering the call on the Target stops the alarm.
- [ ] "Reject call" ON: call ends immediately, alarm continues until STOP on the lock screen / notification / app.
- [ ] STOP from lock-screen full-screen activity, from the notification, from the app.

## Master
- [ ] Direct call, "confirm in dialer" mode, permission denied -> falls back to dialer.
- [ ] Dual-SIM: the selected SIM is used. STOP button hangs up the call.
- [ ] No service (airplane mode) shows "NO SERVICE".

## Compatibility matrix
Record: device, Android version, result for each of the above. Aim for one phone on 10-11, one on 12-13, one on 14-16.
