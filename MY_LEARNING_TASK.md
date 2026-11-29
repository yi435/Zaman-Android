# My Learning Task: Weekly Study-Goal Progress Calculator

This repository deliberately leaves one self-contained, pure-Kotlin domain feature for you to implement: **calculating weekly study-goal progress**.

Everything around it is already wired and green:
- Actual weekly study minutes are already calculated from saved Room sessions via `computeActualWeeklyMinutes(...)`.
- The Statistics screen already reads `WeeklyGoalProgress` from `HistoryViewModel` and automatically hides the progress bar while the calculator returns `WeeklyGoalProgress.NotImplemented`, then renders your computed progress once it returns `WeeklyGoalProgress.Computed`.
- Your code sits in `domain/` with zero Android dependencies, so unit tests run in milliseconds on the JVM.

---

## 1. Files You Will Work In

- **Contract & stub to implement**:
  `app/src/main/java/com/studytimer/app/domain/learning/WeeklyGoalProgressCalculator.kt`
- **Unit tests to expand**:
  `app/src/test/java/com/studytimer/app/domain/learning/WeeklyGoalProgressCalculatorTest.kt`
- **Where it is wired into the app (read-only context)**:
  - `app/src/main/java/com/studytimer/app/StudyTimerApplication.kt` (instantiates `DefaultWeeklyGoalProgressCalculator()`)
  - `app/src/main/java/com/studytimer/app/ui/history/HistoryViewModel.kt` (passes `WeeklyGoalInput` into `weeklyGoalCalculator.calculate(...)`)
  - `app/src/main/java/com/studytimer/app/ui/history/StatsComponents.kt` (renders `WeeklyGoalProgress.Computed` when returned)

---

## 2. Exact Contract (Inputs & Outputs)

Inspect `WeeklyGoalProgressCalculator.kt` directly. The public types are:

```kotlin
data class WeeklyGoalInput(
    val actualWeeklyMinutes: Int,
    val targetWeeklyMinutes: Int,
)

sealed interface WeeklyGoalProgress {
    data class NotImplemented(val actualWeeklyMinutes: Int) : WeeklyGoalProgress

    data class Computed(
        val actualWeeklyMinutes: Int,
        val targetWeeklyMinutes: Int,
        val percentComplete: Int,
        val remainingMinutes: Int,
        val isGoalMet: Boolean,
    ) : WeeklyGoalProgress
}

interface WeeklyGoalProgressCalculator {
    fun calculate(input: WeeklyGoalInput): WeeklyGoalProgress
}
```

Currently, `DefaultWeeklyGoalProgressCalculator.calculate(...)` returns `WeeklyGoalProgress.NotImplemented(...)`.

---

## 3. Specification & Exercise Boundaries

**Goal**: Replace the stub body inside `DefaultWeeklyGoalProgressCalculator.calculate(input: WeeklyGoalInput)` (or introduce your own `WeeklyGoalProgressCalculator` implementation wired in `StudyTimerApplication.kt`) so it returns a valid `WeeklyGoalProgress.Computed` for all inputs without throwing.

Think through and enforce these domain rules:
1. **Sanitize negative inputs**: Negative `actualWeeklyMinutes` should never produce negative progress, and zero/negative `targetWeeklyMinutes` must **never** cause a divide-by-zero (`ArithmeticException`). Decide what a sensible `0` target means (e.g., `percentComplete = 0`, `remainingMinutes = 0`, `isGoalMet = false`, or document your explicit choice and assert it in tests).
2. **Percentage calculation & clamping**:
   - Compute completion percentage from sanitized `actual` and `target` without integer-overflow or premature integer-division truncation (e.g., `150 / 300` in integer math is `0`, not `50`!).
   - Decide whether `percentComplete` should be clamped to `0..100` (recommended for progress bars) and how fractional percentages round (floor vs. nearest integer).
3. **Remaining minutes**:
   - Should count down toward `0` as `actual` approaches `target`, and **never** go negative when `actual > target`.
4. **`isGoalMet`**:
   - Should be `true` when `target > 0` and `actual >= target`, and `false` otherwise.
5. **Boundaries — do NOT change**:
   - Keep `computeActualWeeklyMinutes(...)` intact so regular weekly totals remain unchanged.
   - Keep `domain/learning/` free of any `android.*` imports.
   - Keep the existing `WeeklyGoalInput` and `WeeklyGoalProgress` signatures intact so `HistoryViewModel` and `StatsComponents` compile without breaking.

---

## 4. Progressive Hints

<details>
<summary>Hint 1 — Guarding edge cases first</summary>

Start by normalizing both inputs with `.coerceAtLeast(0)`. Then handle `safeTarget == 0` in an early `if` branch before doing any division.

</details>

<details>
<summary>Hint 2 — Avoiding integer division pitfalls</summary>

In Kotlin, `actual / target * 100` drops the fraction first (`30 / 60 * 100 == 0`). Use floating-point arithmetic (`(safeActual.toDouble() / safeTarget.toDouble()) * 100.0`) or `Long` multiplication (`(safeActual * 100L) / safeTarget`) and convert cleanly with `.roundToInt()` or `.toInt()`, then clamp with `.coerceIn(0, 100)`.

</details>

<details>
<summary>Hint 3 — Designing strong unit tests</summary>

Update `WeeklyGoalProgressCalculatorTest.kt` to cover:
- Normal partial progress (e.g., `150` of `300` min -> `50%`, `150` remaining, `isGoalMet = false`)
- Exact target met (`300` of `300` -> `100%`, `0` remaining, `isGoalMet = true`)
- Exceeding target (`420` of `300` -> clamped `100%`, `0` remaining, `isGoalMet = true`)
- Zero actual study (`0` of `300` -> `0%`, `300` remaining, `isGoalMet = false`)
- Zero or negative target (`50` of `0`, `50` of `-10`) -> no exception, safe fallback
- Negative actual (`-20` of `300`) -> sanitized to `0`
- Fractional rounding case (e.g., `1` of `3` min -> `33%`, `2` of `3` min -> `67%` if rounding to nearest)

</details>

---

## 5. How to Run & Verify Your Solution

Run only the learning test class while iterating:

```bash
JAVA_HOME="$HOME/Applications/android-studio/jbr" \
ANDROID_HOME="$HOME/Android/Sdk" \
./gradlew testDebugUnitTest --tests "com.studytimer.app.domain.learning.WeeklyGoalProgressCalculatorTest" --no-daemon
```

Then run the full test suite and assemble the debug APK:

```bash
JAVA_HOME="$HOME/Applications/android-studio/jbr" \
ANDROID_HOME="$HOME/Android/Sdk" \
./gradlew testDebugUnitTest assembleDebug --no-daemon
```

Finally, install the updated APK on your Pixel 7 emulator, log a study session (or add a manual session in **Stats**), and verify your weekly goal progress appears cleanly on the Statistics screen.
