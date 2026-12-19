#!/usr/bin/env bash
# Runs the instrumented tests, then prints diagnostics from logcat. Fails if the tests failed.
gradle :app:connectedDebugAndroidTest -PtestAbi=x86_64 --stacktrace
rc=$?
adb logcat -d -s LOGIN_DIAG:I E2E:I TT_DIAG:I | cut -c1-900
exit $rc
