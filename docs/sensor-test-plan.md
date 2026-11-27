# Device test plan (not yet run)
1. Walk 200 counted steps with the app open, then with the screen off. Note the error.
2. Pause, walk 100, resume. The 100 must not appear.
3. Swipe the app away; keep walking. Notification and total should continue.
4. Force stop, walk, reopen the same day. The difference should be added once.
5. Reboot. Old totals stay; tracking restarts; a restart gap is listed.
6. Walk across midnight, screen on and screen off.
7. Revoke activity permission, reopen, grant again. Nothing from the revoked time is added.
8. Change time zone and set the clock back. No negative or duplicated totals.
9. Deny notification permission. Tracking still works.
10. Phone without a step counter shows the unsupported message and no zero.
11. Add the widget; check it updates while walking and shows a dash on a new day.
12. Export JSON, delete all, restore. History must match. Restore twice; nothing doubles.
13. Overnight battery use. TalkBack, large fonts, dark theme, remove animations.
