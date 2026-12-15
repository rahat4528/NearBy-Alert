## Summary
<!-- Describe what this PR changes and why -->

## Related Issue / Task
<!-- Link issue or milestone -->

## Non-Negotiable Reliability Checklist
- [ ] Core promise preserved: alarm still fires on **any route**, with **screen locked**, and with **no internet**.
- [ ] Privacy-first preserved: no user location trail is uploaded; any network feature is optional.
- [ ] Pure logic resides in plain Kotlin classes with unit tests written first.
- [ ] Significant architectural decisions recorded in `DECISIONS.md`.
- [ ] No invented metrics (any unmeasured device metric marked `[MEASURE ME]`).

## Verification Run Locally
- [ ] `./gradlew ktlintCheck lintDebug testDebugUnitTest assembleDebug`
- [ ] Tested on physical device / mock GPS (if touching location, service, or alarm code)
