# AY+ StepCy Changelog

## 1.4.0

- Establish and commit the exported Room database v1 schema as the migration baseline.
- Make Room schema export compatible with Gradle/KSP build caching.
- Validate the schema version and required tables in GitHub Actions.
- Build both debug and minified release variants in CI.
- Preserve coroutine cancellation in export, backup-restore, and settings operations.
- Report data-deletion failures instead of silently terminating the operation.
- Preserve the existing step-counter reconciliation, history, insights, backup, and export behavior.
