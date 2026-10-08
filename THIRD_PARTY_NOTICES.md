# Licencje zależności

Wersje bezpośrednich zależności Androida są przypięte w `android/gradle/libs.versions.toml`.
Biblioteki Compose dziedziczą dokładne wersje z BOM. Kolejne zależności dochodzą wraz z etapami, które ich używają.

| Składnik | Wersja | Licencja i źródło |
|---|---|---|
| Gradle, wrapper | 9.3.1 | Apache-2.0, [Gradle](https://github.com/gradle/gradle/blob/v9.3.1/LICENSE) |
| Android Gradle Plugin | 9.1.1 | Apache-2.0, [Android Tools](https://android.googlesource.com/platform/tools/base/) |
| Kotlin, Kotlin Gradle Plugin, kompilator Compose | 2.2.10 | Apache-2.0, [JetBrains](https://github.com/JetBrains/kotlin/blob/v2.2.10/license/LICENSE.txt) |
| AndroidX Compose UI, Foundation i testy | BOM 2026.03.00 | Apache-2.0, [AndroidX](https://android.googlesource.com/platform/frameworks/support/+/androidx-main/LICENSE.txt) |
| AndroidX Material 3 | 1.5.0-alpha15 | Apache-2.0, [AndroidX](https://developer.android.com/jetpack/androidx/releases/compose-material3) |
| AndroidX Activity | 1.12.3 | Apache-2.0, [AndroidX](https://developer.android.com/jetpack/androidx/releases/activity) |
| AndroidX Lifecycle | 2.10.0 | Apache-2.0, [AndroidX](https://developer.android.com/jetpack/androidx/releases/lifecycle) |
| kotlinx.coroutines | 1.10.2 | Apache-2.0, [JetBrains](https://github.com/Kotlin/kotlinx.coroutines/blob/1.10.2/LICENSE.txt) |
| AndroidX Baseline Profile Gradle Plugin, Macrobenchmark | 1.5.0 | Apache-2.0, [AndroidX](https://developer.android.com/jetpack/androidx/releases/benchmark) |
| AndroidX ProfileInstaller | 1.4.1 | Apache-2.0, [AndroidX](https://developer.android.com/jetpack/androidx/releases/profileinstaller) |
| AndroidX Test Runner / Ext JUnit / UI Automator | 1.7.0 / 1.3.0 / 2.3.0 | Apache-2.0, [AndroidX Test](https://github.com/android/android-test) |
| JUnit | 4.13.2 | EPL-1.0, [JUnit](https://github.com/junit-team/junit4/blob/r4.13.2/LICENSE-junit.txt) |
| Instrument Sans, zmienny font normalny | 1.000 | SIL OFL-1.1, [Google Fonts](https://github.com/google/fonts/tree/0b58fb370093f9a9f4ff785d94405710b79de67c/ofl/instrumentsans); pełna licencja w `android/core/designsystem/src/main/assets/licenses/InstrumentSans-OFL.txt` |

Font pobrano z rewizji `0b58fb370093f9a9f4ff785d94405710b79de67c`.
SHA-256 pliku `instrument_sans.ttf`: `b24f1812584816958afcf22e22d08e44318c5e51651e25d2438efdde389b33b1`.
Nie zmodyfikowano pliku fontu. Licencje dołączane przez zależności pozostają w artefaktach ich dystrybucji.

## Rust i Windows (A3)

Wersje Rust i bezpośrednich zależności są przypięte w Cargo.toml; rust-toolchain.toml wybiera ten sam kompilator, a Cargo.lock utrwala zależności przechodnie.

| Składnik | Wersja | Licencja i źródło |
|---|---|---|
| Rust, Cargo i biblioteka standardowa | 1.98.1 | MIT / Apache-2.0, [Rust](https://github.com/rust-lang/rust/tree/1.98.1) |
| embed-resource (tylko budowanie) | 3.0.11 | MIT, [embed-resource](https://docs.rs/crate/embed-resource/3.0.11) |

MSVC i Windows SDK są narzędziami lokalnego środowiska budowania na licencji Microsoft; ich instalatory nie są dołączane. Biblioteka CRT jest linkowana statycznie zgodnie z CI-PLATFORMA-2.

Zależności przechodnie embed-resource (wyłącznie budowanie, wersje z Cargo.lock):

| Składnik | Wersja | Licencja | Źródło |
|---|---|---|---|
| cc | 1.6.0 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/cc/1.6.0) |
| cfg-if | 1.0.5 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/cfg-if/1.0.5) |
| equivalent | 1.0.2 | Apache-2.0 OR MIT | [źródło](https://crates.io/crates/equivalent/1.0.2) |
| find-msvc-tools | 0.1.14 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/find-msvc-tools/0.1.14) |
| hashbrown | 0.17.1 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/hashbrown/0.17.1) |
| indexmap | 2.14.2 | Apache-2.0 OR MIT | [źródło](https://crates.io/crates/indexmap/2.14.2) |
| libc | 0.2.190 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/libc/0.2.190) |
| memchr | 2.8.3 | Unlicense OR MIT | [źródło](https://crates.io/crates/memchr/2.8.3) |
| proc-macro2 | 1.0.107 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/proc-macro2/1.0.107) |
| quote | 1.0.47 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/quote/1.0.47) |
| rustc_version | 0.4.1 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/rustc_version/0.4.1) |
| semver | 1.0.28 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/semver/1.0.28) |
| serde_core | 1.0.229 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/serde_core/1.0.229) |
| serde_derive | 1.0.229 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/serde_derive/1.0.229) |
| serde_spanned | 1.1.2 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/serde_spanned/1.1.2) |
| shlex | 2.0.1 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/shlex/2.0.1) |
| syn | 3.0.6 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/syn/3.0.6) |
| toml | 1.1.7+spec-1.1.0 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/toml/1.1.7+spec-1.1.0) |
| toml_datetime | 1.1.2+spec-1.1.0 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/toml_datetime/1.1.2+spec-1.1.0) |
| toml_parser | 1.1.4+spec-1.1.0 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/toml_parser/1.1.4+spec-1.1.0) |
| toml_writer | 1.1.3+spec-1.1.0 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/toml_writer/1.1.3+spec-1.1.0) |
| unicode-ident | 1.0.26 | (MIT OR Apache-2.0) AND Unicode-3.0 | [źródło](https://crates.io/crates/unicode-ident/1.0.26) |
| vswhom | 0.1.0 | MIT | [źródło](https://crates.io/crates/vswhom/0.1.0) |
| vswhom-sys | 0.1.3 | MIT | [źródło](https://crates.io/crates/vswhom-sys/0.1.3) |
| windows_aarch64_gnullvm | 0.52.6 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/windows_aarch64_gnullvm/0.52.6) |
| windows_aarch64_msvc | 0.52.6 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/windows_aarch64_msvc/0.52.6) |
| windows_i686_gnu | 0.52.6 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/windows_i686_gnu/0.52.6) |
| windows_i686_gnullvm | 0.52.6 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/windows_i686_gnullvm/0.52.6) |
| windows_i686_msvc | 0.52.6 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/windows_i686_msvc/0.52.6) |
| windows_x86_64_gnu | 0.52.6 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/windows_x86_64_gnu/0.52.6) |
| windows_x86_64_gnullvm | 0.52.6 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/windows_x86_64_gnullvm/0.52.6) |
| windows_x86_64_msvc | 0.52.6 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/windows_x86_64_msvc/0.52.6) |
| windows-sys | 0.59.0 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/windows-sys/0.59.0) |
| windows-targets | 0.52.6 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/windows-targets/0.52.6) |
| winnow | 1.0.4 | MIT | [źródło](https://crates.io/crates/winnow/1.0.4) |
| winreg | 0.55.0 | MIT | [źródło](https://crates.io/crates/winreg/0.55.0) |
