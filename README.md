# Salary Hike Calculator

A single-screen Android app that turns three salary figures into a **take-home hike** and an **estimated new CTC**, using the Indian split between take-home pay and cost-to-company.

- Package `com.salaryhike.calculator` · minSdk 21 (Android 5.0) · targetSdk 34
- No third-party libraries and **no permissions**: it cannot use the network, and it stores nothing. What you type stays on the phone and is gone when you close the app.
- The maths lives in one plain class, [`HikeCalculator.java`](src/com/salaryhike/calculator/HikeCalculator.java), with no Android dependency, so it is tested on a normal JVM.

## Inputs

| Field | Period |
|---|---|
| Previous take-home salary | monthly |
| Present take-home salary | monthly |
| Previous CTC | annual |
| Employer cost loading *(Advanced, optional)* | default 16.81% |

## Outputs and how they are derived

**Monthly increment** and **take-home hike %** are plain arithmetic:

```
increment      = present take-home − previous take-home
take-home hike = increment / previous take-home × 100
```

**New CTC** is *not* `previous CTC × (1 + take-home hike %)`. That treats CTC as a fixed multiple of take-home, but the extra take-home also carries employer-side cost that never reaches the bank account. So the app grosses the increment up first:

```
annual increment = increment × 12
employer cost    = annual increment × (1 + loading / 100)     loading = 16.81%
                                                              (PF 12% + gratuity 4.81%)
CTC increase     = round(employer cost / 1000) × 1000         CTC moves in ₹1,000 steps
new CTC          = previous CTC + CTC increase
CTC hike         = CTC increase / previous CTC × 100
```

Rounding the *increase* rather than the *total* means a zero increment always leaves CTC exactly unchanged.

### Worked example

| | |
|---|---|
| Previous take-home | ₹25,000 /month |
| Present take-home | ₹31,000 /month |
| Previous CTC | ₹3,40,000 /year |
| **Monthly increment** | **₹6,000** |
| **Take-home hike** | **24.00%** |
| **New CTC** | **₹4,24,000** |
| **CTC hike** | **24.71%** |

Working: `6,000 × 12 = 72,000` → `× 1.1681 = 84,103.20` → rounds to `84,000` → `3,40,000 + 84,000 = 4,24,000`.
The naive model would have given ₹4,21,600, which is ₹2,400 short.

> **This is an estimate.** The 16.81% loading is a simplifying assumption (employer PF at 12% plus gratuity at 4.81%, applied to the whole increment). Real salary structures allocate benefits differently, so treat the CTC figure as a planning aid, not payroll, tax or financial advice. The take-home figures are exact. The loading is editable under **Advanced settings**.

## Validation

Empty, non-numeric, zero and negative amounts are rejected inline on the offending field. A previous CTC below the previous annual take-home is rejected as impossible. The loading factor is limited to 0–100. A pay *cut* is accepted and shown in red rather than blocked.

## Install

1. Download `SalaryHikeCalculator.apk` from the repository's **Releases** page and copy it to the phone.
2. Open it from the file manager. Android asks to allow installs from that app. Allow it, then confirm.
3. Play Protect may warn that the developer is unknown, because this is a self-signed build. Choose **Install anyway**.

## Build from source

You need a **JDK 17 or newer** and an **Android SDK** with at least one platform and one build-tools folder (the newest of each is used). No Gradle and no Android Studio:

```bash
export ANDROID_HOME=/path/to/Android/Sdk      # Git Bash on Windows works too
./test.sh                                     # maths checks on a plain JVM; needs only the JDK
./build.sh                                    # build/SalaryHikeCalculator.apk
```

`build.sh` runs `aapt2 → javac → d8 → zipalign → apksigner`. Without any signing settings it generates a throw-away **debug key**, which is fine for trying the app. Each such build has a different key, so Android will not update one over another. To sign with your own key:

```bash
KEYSTORE=/path/to/my.jks KEY_ALIAS=myalias KEYSTORE_PASS=... ./build.sh
```

Never commit a keystore; `.gitignore` already excludes `*.jks`, `*.keystore` and `keystore/`.

## Layout

```
AndroidManifest.xml
res/                       layouts, drawables, colours, strings, launcher icons
src/com/salaryhike/calculator/
    HikeCalculator.java    pure maths and INR formatting, zero Android dependencies
    MainActivity.java      UI wiring and validation, plain Java 7 style
test/CalcTest.java         plain-JVM checks, including the worked example above
build.sh                   SDK command-line build and signing
test.sh                    compiles and runs CalcTest
```

## License

[MIT](LICENSE)
