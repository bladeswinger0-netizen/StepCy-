# Privacy data map
| Data | Where | Why | Removed by |
|---|---|---|---|
| Daily steps, distance estimate, goal | Room `daily_activity` | History | Delete all data / uninstall |
| Last counter value and time | Room `sensor_checkpoint` | Correct deltas | Delete all, pause then resume |
| Unassigned intervals | Room `data_gap` | Disclosure | Delete all |
| Goal, stride, units, theme, optional weight | DataStore | Settings | Delete all; weight can be cleared |

Permissions: ACTIVITY_RECOGNITION, POST_NOTIFICATIONS, FOREGROUND_SERVICE(_HEALTH),
RECEIVE_BOOT_COMPLETED. No INTERNET, location, contacts, camera or microphone.
System backup and device transfer are disabled. Exports are user initiated.
Restore reads only the file the user picks. If the user adds the widget, today's step
count is visible on the home screen.
