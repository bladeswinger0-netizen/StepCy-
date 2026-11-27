# Architecture

Compose screens -> ViewModels (StateFlow) -> StepRepository -> Room / DataStore
Sensor -> CounterListener -> bounded channel -> CounterPipeline (one transaction)
StepTrackingService owns the sensor lifecycle only.

## Counting rules
| Situation | Result |
|---|---|
| First reading | Baseline, credits nothing |
| Same listener, counter went up | Credit the event's local date |
| Counter unchanged | Mark "nothing happened up to now" |
| New listener, same local date | Credit the difference |
| Same listener, 500+ steps after 10+ quiet minutes, across midnight | Unassigned gap |
| New listener, different local date | Record an unassigned gap, credit nothing |
| Reboot, or counter went down | New baseline, record a gap |
| Older event than the checkpoint | Ignored |
| User resumes after pause | Checkpoint cleared first, so paused steps are not counted |

The local day is decided when a reading is ingested, in the current zone.
History is never re-bucketed after travel.

## Derived data
Streaks, milestones and insights are computed from saved days and are not stored.
Restore adds missing days, replaces differing days only if chosen, never sums, never
replaces today, and rejects a malformed file as a whole.

## Known limits
- Across midnight, a jump under 500 steps from a sleeping phone still counts on the new day.
- Steps between a reboot and the service restarting are not recovered.
- Force stop and aggressive vendor battery managers can stop tracking.
- "No data" means no sensor reading arrived that day, which includes days with no steps
  and no reading.
