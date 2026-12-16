# Android Cross-user Probe

A small Android 12 diagnostic app for testing whether AppList Hider changes cross-user visibility of an app that shares the same appId across Android users.

## What it tests

The app package is `com.personal.crossuserprobe`. Install the exact same APK in Owner and Guest. Android assigns the same appId to both installations, while their full UIDs differ.

When started in Guest, a foreground service records a probe every 2 seconds against Owner (user 0). Each record includes:
- caller full UID, userId, appId and PID;
- whether the package appears in Owner's `getInstalledApplications(0)` result;
- whether direct `getApplicationInfo(packageName, 0)` lookup succeeds;
- the target package's full UID, userId and appId when found;
- exceptions when cross-user access or lookup fails.

Each result is appended immediately to the app-private file `files/cross-user-probe.log`. The log survives process death and can be copied after the package is revealed again. A persistent foreground-service notification indicates monitoring is active.

## Test procedure

1. Install this same APK in Owner and Guest.
2. In Guest, grant `android.permission.INTERACT_ACROSS_USERS` using the established rooted ADB/Termux procedure, if required.
3. Open the app in Guest and tap **Start monitoring**. Confirm entries show caller userId 14 and target userId 0, and that the Owner copy is found.
4. Switch to Owner and add `com.personal.crossuserprobe` to AppList Hider's hidden list.
5. Return to Guest. Do not clear app data. If the service survived, records cover the hidden interval. If Android killed it, earlier records remain; timestamp gaps show the interruption.
6. Reveal the package if needed, reopen it in Guest, tap **Refresh report**, then **Copy complete log**.

## Interpretation

A foreground service improves the chance of surviving a user switch; Android can still stop a process or stop a background user. Missing timestamps are missing observations, not evidence of filtering.

A valid baseline must show caller userId 14, caller appId equal to target appId, and target userId 0. Compare the baseline with records from the hidden interval. Continued successful lookup means the package remained visible. Failure only during the hidden interval is evidence worth investigating, but the exception and both query results must be examined before concluding why.

The app does not use root, modify system state, or contact a network service. The log stays private to the app until copied. `INTERACT_ACROSS_USERS` is privileged and may require the same rooted grant procedure used for the earlier UID Diagnostic test.
