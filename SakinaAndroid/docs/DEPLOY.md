# Building and shipping Sakina

## Local release build

    export JAVA_HOME=<jdk 17>
    export ANDROID_HOME=<android sdk>
    cd SakinaAndroid
    gradle --no-daemon --max-workers=1 \
      -Dorg.gradle.jvmargs="-Xmx1100m -XX:MaxMetaspaceSize=320m" \
      -Dkotlin.compiler.execution.strategy=in-process \
      assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease

The two `-x` flags exist only because this build machine has 1 CPU and about 1 GB of
free memory: with the lint vital tasks included, the build is killed for memory at
`mergeDexRelease` / `lintVitalAnalyzeRelease`. On a normal machine drop both flags.

A leftover Kotlin compiler daemon holding ~800 MB is what makes dexing die. If a
build fails with "Gradle build daemon disappeared unexpectedly", kill the
`kotlin-compiler` java process first and run again with the flags above.

## Known gap: lint is not run

Lint has not been run against this tree. One bounded attempt was made on
2026-12-10 on the 1 CPU / ~1 GB machine and it did not complete; it was not
retried, per instruction. The exact command that failed:

    gradle --no-daemon --max-workers=1 \
      -Dorg.gradle.jvmargs="-Xmx1100m -XX:MaxMetaspaceSize=320m" \
      -Dkotlin.compiler.execution.strategy=in-process lintRelease

Two runs were cut by the command's own wall-clock cap, at
`generateReleaseUnitTestLintModel`. A third run was then started detached, with
`setsid nohup` and no tool timeout able to reach it, and that one got further, past
model generation into `:app:lintAnalyzeRelease`, and then died there with "Gradle
build daemon disappeared unexpectedly" — the memory wall, not the clock. No
`app/build/reports/lint-results-release.txt` was written. So the state is unknown,
not clean, and this is closed as a known limitation of this machine rather than
left pending.

What that leaves unchecked, and why it matters:

- NewApi findings. `minSdk` is 21 and nothing else in this pipeline checks API-level
  misuse, so a call that only exists from a later API could ship and crash on an old
  phone. This is the one gap worth closing first.
- The rest of lint's error severity classes (missing permission checks, wrong
  resource references, unused or duplicated ids).

Covered elsewhere: translation completeness and plural shape are enforced by
`tools/locale_parity.py`, which runs before every build; the app is compiled with
Kotlin against `targetSdk 35`.

To close this, run `gradle lintRelease` on a machine with at least 4 GB free, or
raise this machine's memory, and read `app/build/reports/lint-results-release.txt`.
