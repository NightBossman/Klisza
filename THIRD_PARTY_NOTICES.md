# Licencje zależności

Klisza i Ciemnia są wolnym oprogramowaniem na licencji [GNU GPL 3.0](https://www.gnu.org/licenses/gpl-3.0.html)
lub dowolnej późniejszej wersji (GPL-3.0-or-later). Pełny tekst licencji jest w pliku [LICENSE](LICENSE).
Ten wykaz obejmuje składniki osób trzecich używane w Kliszy, Ciemni oraz w narzędziach projektu.

## Generator danych demonstracyjnych (B1)

Wyłącznie narzędzie `tools/demo-media` używa poniższych kodeków; nie są zależnościami Ciemni ani Kliszy. Bezpośrednie wersje są przypięte w Cargo.toml, przechodnie w Cargo.lock. Istniejące serde, serde_json, ring, png, bytemuck i num-traits zachowują licencje opisane dalej.

| Składnik | Wersja | Licencja i źródło |
|---|---|---|
| image | 0.25.10 | MIT OR Apache-2.0, [źródło](https://docs.rs/crate/image/0.25.10) |
| image-webp | 0.2.4 | MIT OR Apache-2.0, [źródło](https://docs.rs/crate/image-webp/0.2.4) |
| gif | 0.14.2 | MIT OR Apache-2.0, [źródło](https://docs.rs/crate/gif/0.14.2) |
| byteorder-lite | 0.1.0 | Unlicense OR MIT, [źródło](https://docs.rs/crate/byteorder-lite/0.1.0) |
| color_quant | 1.1.0 | MIT, [źródło](https://docs.rs/crate/color_quant/1.1.0) |
| weezl | 0.1.12 | MIT OR Apache-2.0, [źródło](https://docs.rs/crate/weezl/0.1.12) |
| zune-core | 0.5.3 | MIT OR Apache-2.0 OR Zlib, [źródło](https://docs.rs/crate/zune-core/0.5.3) |
| zune-jpeg | 0.5.15 | MIT OR Apache-2.0 OR Zlib, [źródło](https://docs.rs/crate/zune-jpeg/0.5.15) |
| moxcms | 0.8.1 | BSD-3-Clause OR Apache-2.0, [źródło](https://docs.rs/crate/moxcms/0.8.1) |
| pxfm | 0.1.30 | BSD-3-Clause OR Apache-2.0, [źródło](https://docs.rs/crate/pxfm/0.1.30) |
| quick-error | 2.0.1 | MIT OR Apache-2.0, [źródło](https://docs.rs/crate/quick-error/2.0.1) |
| FFmpeg, tylko odtwarzanie wzorców lavfi | N-111584-ga4e616824b-20230722 | GPL-3.0-or-later dla lokalnego buildu z libx264; [FFmpeg](https://ffmpeg.org/legal.html), [rewizja](https://github.com/FFmpeg/FFmpeg/tree/a4e616824b). Binarka nie jest dystrybuowana. |

MP4/WebM w `tools/demo-media/fixtures/` zawierają wyłącznie wzorzec testsrc2 i syntetyczny ton sine. Licencja narzędzia nie obejmuje wygenerowanych mediów; wzorce są własnymi danymi testowymi projektu.

## Android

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
| AndroidX Room: runtime, kompilator, wtyczka Gradle i testy | 2.8.5 | Apache-2.0, [AndroidX](https://developer.android.com/jetpack/androidx/releases/room) |
| AndroidX DataStore Preferences | 1.2.1 | Apache-2.0, [AndroidX](https://developer.android.com/jetpack/androidx/releases/datastore) |
| AndroidX ExifInterface | 1.4.2 | Apache-2.0, [AndroidX](https://developer.android.com/jetpack/androidx/releases/exifinterface) |
| AndroidX Media3 ExoPlayer | 1.11.1 | Apache-2.0, [AndroidX](https://github.com/androidx/media/tree/1.11.1) |
| AndroidX CameraX: Camera2, Lifecycle, View i Core | 1.6.2 | Apache-2.0, [AndroidX](https://developer.android.com/jetpack/androidx/releases/camera#1.6.2) |
| ZXing Core | 3.5.4 | Apache-2.0, [ZXing](https://github.com/zxing/zxing/blob/zxing-3.5.4/LICENSE) |
| ThumbHash, lokalny kod Java | a652ce6ed691242f459f468f0a8756cda3b90a82 | MIT, Copyright (c) 2023 Evan Wallace, [źródło](https://github.com/evanw/thumbhash/tree/a652ce6ed691242f459f468f0a8756cda3b90a82); pełna licencja w `android/core/media/src/main/assets/licenses/ThumbHash-MIT.txt`. Usunięto długie komentarze, algorytm pozostał bez zmian. |
| Kotlin Symbol Processing (KSP), tylko budowanie | 2.3.10 | Apache-2.0, [Google](https://github.com/google/ksp/blob/2.3.10/LICENSE) |
| kotlinx.serialization: core, JSON w kliencie protokołu i w testach migracji Room | 1.8.1 | Apache-2.0, [JetBrains](https://github.com/Kotlin/kotlinx.serialization/blob/v1.8.1/LICENSE.txt) |
| AndroidX Baseline Profile Gradle Plugin, Macrobenchmark | 1.5.0 | Apache-2.0, [AndroidX](https://developer.android.com/jetpack/androidx/releases/benchmark) |
| AndroidX ProfileInstaller | 1.4.1 | Apache-2.0, [AndroidX](https://developer.android.com/jetpack/androidx/releases/profileinstaller) |
| AndroidX Metrics (JankStats), tylko debug i warianty pomiarowe | 1.0.0 | Apache-2.0, [AndroidX](https://developer.android.com/jetpack/androidx/releases/metrics) |
| AndroidX WorkManager: runtime, testing tylko w testach | 2.12.0 | Apache-2.0, [AndroidX](https://developer.android.com/jetpack/androidx/releases/work) |
| AndroidX Test Runner / Ext JUnit / UI Automator | 1.7.0 / 1.3.0 / 2.3.0 | Apache-2.0, [AndroidX Test](https://github.com/android/android-test) |
| JUnit | 4.13.2 | EPL-1.0, [JUnit](https://github.com/junit-team/junit4/blob/r4.13.2/LICENSE-junit.txt) |
| Instrument Sans, zmienny font normalny | 1.000 | SIL OFL-1.1, [Google Fonts](https://github.com/google/fonts/tree/0b58fb370093f9a9f4ff785d94405710b79de67c/ofl/instrumentsans); pełna licencja w `android/core/designsystem/src/main/assets/licenses/InstrumentSans-OFL.txt`, a strona projektu podaje ją w `site/fonts/OFL.txt` |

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

Okno „O programie Ciemnia” korzysta z systemowej kontrolki Rich Edit (Msftedit.dll), dostarczanej z Windows. Ciemnia nie dołącza ani nie pobiera tej biblioteki (R11, D-192).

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
| toml | 1.1.8+spec-1.1.0 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/toml/1.1.8+spec-1.1.0) |
| toml_datetime | 1.1.2+spec-1.1.0 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/toml_datetime/1.1.2+spec-1.1.0) |
| toml_parser | 1.1.5+spec-1.1.0 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/toml_parser/1.1.5+spec-1.1.0) |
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

## GitHub Actions (A5)

Rewizje akcji są przypięte w workflow i w workspace.metadata.ci-actions w Cargo.toml (D-119). Akcje działają wyłącznie podczas budowania; nie są dołączane do aplikacji.

| Składnik | Wersja | Licencja i źródło |
|---|---|---|
| actions/checkout | 7.0.1 | MIT, [źródło](https://github.com/actions/checkout/tree/3d3c42e5aac5ba805825da76410c181273ba90b1) |
| actions/cache | 6.1.0 | MIT, [źródło](https://github.com/actions/cache/tree/55cc8345863c7cc4c66a329aec7e433d2d1c52a9) |
| actions/setup-java | 6.0.1 | MIT, [źródło](https://github.com/actions/setup-java/tree/de7274f081f381c8f8158605e0321c36c376e2e6) |
| actions/upload-artifact | 7.0.2 | MIT, [źródło](https://github.com/actions/upload-artifact/tree/cf430e030ddbb5b0abf93d22962f4752f3646cd9) |
| actions/download-artifact | 8.0.2 | MIT, [źródło](https://github.com/actions/download-artifact/tree/9000827ccba6bdab643e8b6fd33ac0654aef8333) |
| actions/attest | 4.2.2 | MIT, [źródło](https://github.com/actions/attest/tree/1e69f48acb82d1966a394da916b4c1698aa569d6) |
| actions/upload-pages-artifact | 5.0.0 | MIT, [źródło](https://github.com/actions/upload-pages-artifact/tree/fc324d3547104276b827a68afc52ff2a11cc49c9) |
| actions/deploy-pages | 5.0.1 | MIT, [źródło](https://github.com/actions/deploy-pages/tree/368f82528645a54fb793d4d04e342629a3f51346) |
| Eclipse Temurin JDK | 21 | GPL-2.0 z Classpath Exception, [Adoptium](https://adoptium.net/about/) |

Akcje Pages publikują stronę projektu z `site/` (DS-STRONA-1). actions/upload-pages-artifact uruchamia actions/upload-artifact 7.0.0, przypiętą przez jej autorów do rewizji bbbca2ddaa5d8feaa63e36b76fdaad77386f024f.

GitHub-hosted runners dostarczają PowerShell, GitHub CLI, Android SDK i narzędzia systemowe. Nie są kopiowane do dystrybucji Kliszy ani Ciemni.


## Generatory i ikony (A6)

Lucide 1.50.0 (rewizja 9d9418a25d3de4f6511a67848d4e7c76a897ba8e), ISC oraz Feather MIT: [źródła](https://github.com/lucide-icons/lucide/tree/9d9418a25d3de4f6511a67848d4e7c76a897ba8e). Pełne licencje są w assets/lucide/LICENSE i trafiają przez generator do zasobów APK. Zależności usvg/resvg służą wyłącznie narzędziom; nie są linkowane z Ciemnią ani dołączane do APK. Funkcja tekstu usvg składa napisy banerów README i obrazu podglądu wyłącznie fontem Instrument Sans z Kliszy (OFL), bez fontów systemowych. Wersje bezpośrednie przypięto w Cargo.toml narzędzi, przechodnie w Cargo.lock.

| Składnik | Wersja | Licencja | Źródło |
|---|---|---|---|
| adler2 | 2.0.1 | 0BSD OR MIT OR Apache-2.0 | [źródło](https://crates.io/crates/adler2/2.0.1) |
| arrayref | 0.3.9 | BSD-2-Clause | [źródło](https://crates.io/crates/arrayref/0.3.9) |
| arrayvec | 0.7.8 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/arrayvec/0.7.8) |
| autocfg | 1.5.1 | Apache-2.0 OR MIT | [źródło](https://crates.io/crates/autocfg/1.5.1) |
| bitflags | 2.13.2 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/bitflags/2.13.2) |
| bytemuck | 1.25.2 | Zlib OR Apache-2.0 OR MIT | [źródło](https://crates.io/crates/bytemuck/1.25.2) |
| bytemuck_derive | 1.12.1 | Zlib OR Apache-2.0 OR MIT | [źródło](https://crates.io/crates/bytemuck_derive/1.12.1) |
| crc32fast | 1.5.2 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/crc32fast/1.5.2) |
| data-url | 0.3.2 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/data-url/0.3.2) |
| embed-resource | 3.0.11 | MIT | [źródło](https://crates.io/crates/embed-resource/3.0.11) |
| euclid | 0.22.14 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/euclid/0.22.14) |
| fdeflate | 0.3.7 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/fdeflate/0.3.7) |
| flate2 | 1.1.10 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/flate2/1.1.10) |
| float-cmp | 0.9.0 | MIT | [źródło](https://crates.io/crates/float-cmp/0.9.0) |
| font-types | 0.12.7 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/font-types/0.12.7) |
| fontdb | 0.24.0 | MIT | [źródło](https://crates.io/crates/fontdb/0.24.0) |
| harfrust | 0.12.0 | MIT | [źródło](https://crates.io/crates/harfrust/0.12.0) |
| imagesize | 0.15.0 | MIT | [źródło](https://crates.io/crates/imagesize/0.15.0) |
| kurbo | 0.13.1 | Apache-2.0 OR MIT | [źródło](https://crates.io/crates/kurbo/0.13.1) |
| log | 0.4.34 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/log/0.4.34) |
| miniz_oxide | 0.8.9 | MIT OR Zlib OR Apache-2.0 | [źródło](https://crates.io/crates/miniz_oxide/0.8.9) |
| miniz_oxide | 0.9.1 | MIT OR Zlib OR Apache-2.0 | [źródło](https://crates.io/crates/miniz_oxide/0.9.1) |
| num-traits | 0.2.19 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/num-traits/0.2.19) |
| pico-args | 0.5.0 | MIT | [źródło](https://crates.io/crates/pico-args/0.5.0) |
| png | 0.18.1 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/png/0.18.1) |
| polycool | 0.4.0 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/polycool/0.4.0) |
| read-fonts | 0.41.0 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/read-fonts/0.41.0) |
| resvg | 0.48.1 | Apache-2.0 OR MIT | [źródło](https://crates.io/crates/resvg/0.48.1) |
| rgb | 0.8.53 | MIT | [źródło](https://crates.io/crates/rgb/0.8.53) |
| roxmltree | 0.21.1 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/roxmltree/0.21.1) |
| simd-adler32 | 0.3.10 | MIT | [źródło](https://crates.io/crates/simd-adler32/0.3.10) |
| simplecss | 0.2.2 | Apache-2.0 OR MIT | [źródło](https://crates.io/crates/simplecss/0.2.2) |
| siphasher | 1.0.4 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/siphasher/1.0.4) |
| skrifa | 0.44.0 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/skrifa/0.44.0) |
| slotmap | 1.1.1 | Zlib | [źródło](https://crates.io/crates/slotmap/1.1.1) |
| smallvec | 1.16.2 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/smallvec/1.16.2) |
| strict-num | 0.1.1 | MIT | [źródło](https://crates.io/crates/strict-num/0.1.1) |
| svgtypes | 0.16.1 | Apache-2.0 OR MIT | [źródło](https://crates.io/crates/svgtypes/0.16.1) |
| tiny-skia | 0.12.0 | BSD-3-Clause | [źródło](https://crates.io/crates/tiny-skia/0.12.0) |
| tiny-skia-path | 0.12.0 | BSD-3-Clause | [źródło](https://crates.io/crates/tiny-skia-path/0.12.0) |
| unicode-bidi | 0.3.18 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/unicode-bidi/0.3.18) |
| unicode-script | 0.5.9 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/unicode-script/0.5.9) |
| unicode-vo | 0.1.0 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/unicode-vo/0.1.0) |
| usvg | 0.48.1 | Apache-2.0 OR MIT | [źródło](https://crates.io/crates/usvg/0.48.1) |
| version_check | 0.9.5 | MIT OR Apache-2.0 | [źródło](https://crates.io/crates/version_check/0.9.5) |
| xmlwriter | 0.1.0 | MIT | [źródło](https://crates.io/crates/xmlwriter/0.1.0) |
| zlib-rs | 0.6.8 | Zlib | [źródło](https://crates.io/crates/zlib-rs/0.6.8) |

## Kontrakt JSON (P1)

Biblioteki czasu działania rdzenia Ciemni i narzędzi testowych. Wersje bezpośrednie są przypięte w desktop/ciemnia-core/Cargo.toml, przechodnie w Cargo.lock (D-121).

| Składnik | Wersja | Licencja i źródło |
|---|---|---|
| serde | 1.0.229 | MIT OR Apache-2.0, [źródło](https://docs.rs/crate/serde/1.0.229) |
| serde_json | 1.0.151 | MIT OR Apache-2.0, [źródło](https://docs.rs/crate/serde_json/1.0.151) |
| itoa | 1.0.18 | MIT OR Apache-2.0, [źródło](https://docs.rs/crate/itoa/1.0.18) |
| zmij | 1.0.23 | MIT, [źródło](https://docs.rs/crate/zmij/1.0.23) |

Współdzielone serde_core, serde_derive, memchr, proc-macro2, quote, syn i unicode-ident mają wersje i licencje wymienione powyżej. serde_core i memchr są także zależnościami czasu działania; derive oraz jego zależności działają przy kompilacji.

## Serwer i kryptografia (P2)

Wersje bezpośrednie przypięto w Cargo.toml, przechodnie w Cargo.lock (D-122).

| Składnik | Wersja | Licencja i źródło |
|---|---|---|
| asn1-rs | 0.7.2 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/asn1-rs/0.7.2) |
| asn1-rs-derive | 0.6.0 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/asn1-rs-derive/0.6.0) |
| asn1-rs-impl | 0.2.0 | MIT/Apache-2.0, [źródło](https://crates.io/crates/asn1-rs-impl/0.2.0) |
| base64 | 0.23.1 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/base64/0.23.1) |
| bit-vec | 0.9.1 | Apache-2.0 OR MIT, [źródło](https://crates.io/crates/bit-vec/0.9.1) |
| data-encoding | 2.11.1 | MIT, [źródło](https://crates.io/crates/data-encoding/2.11.1) |
| der-parser | 10.0.0 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/der-parser/10.0.0) |
| deranged | 0.5.8 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/deranged/0.5.8) |
| displaydoc | 0.2.7 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/displaydoc/0.2.7) |
| getrandom | 0.2.17 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/getrandom/0.2.17) |
| lazy_static | 1.5.1 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/lazy_static/1.5.1) |
| minimal-lexical | 0.2.1 | MIT/Apache-2.0, [źródło](https://crates.io/crates/minimal-lexical/0.2.1) |
| nom | 7.1.3 | MIT, [źródło](https://crates.io/crates/nom/7.1.3) |
| num-bigint | 0.4.8 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/num-bigint/0.4.8) |
| num-conv | 0.2.2 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/num-conv/0.2.2) |
| num-integer | 0.1.47 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/num-integer/0.1.47) |
| oid-registry | 0.8.1 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/oid-registry/0.8.1) |
| once_cell | 1.21.4 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/once_cell/1.21.4) |
| powerfmt | 0.2.1 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/powerfmt/0.2.1) |
| rcgen | 0.14.10 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/rcgen/0.14.10) |
| ring | 0.17.14 | Apache-2.0 AND ISC, [źródło](https://crates.io/crates/ring/0.17.14) |
| rusticata-macros | 4.1.0 | MIT/Apache-2.0, [źródło](https://crates.io/crates/rusticata-macros/4.1.0) |
| rustls | 0.23.46 | Apache-2.0 OR ISC OR MIT, [źródło](https://crates.io/crates/rustls/0.23.46) |
| rustls-pki-types | 1.15.1 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/rustls-pki-types/1.15.1) |
| rustls-webpki | 0.103.15 | ISC, [źródło](https://crates.io/crates/rustls-webpki/0.103.15) |
| subtle | 2.6.1 | BSD-3-Clause, [źródło](https://crates.io/crates/subtle/2.6.1) |
| syn | 2.0.119 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/syn/2.0.119) |
| synstructure | 0.13.2 | MIT, [źródło](https://crates.io/crates/synstructure/0.13.2) |
| thiserror | 2.0.21 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/thiserror/2.0.21) |
| thiserror-impl | 2.0.21 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/thiserror-impl/2.0.21) |
| time | 0.3.55 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/time/0.3.55) |
| time-core | 0.1.9 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/time-core/0.1.9) |
| time-macros | 0.2.32 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/time-macros/0.2.32) |
| untrusted | 0.9.0 | ISC, [źródło](https://crates.io/crates/untrusted/0.9.0) |
| wasi | 0.11.1+wasi-snapshot-preview1 | Apache-2.0 WITH LLVM-exception OR Apache-2.0 OR MIT, [źródło](https://crates.io/crates/wasi/0.11.1+wasi-snapshot-preview1) |
| windows-sys | 0.52.0 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/windows-sys/0.52.0) |
| x509-parser | 0.18.1 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/x509-parser/0.18.1) |
| yasna | 0.6.0 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/yasna/0.6.0) |
| zeroize | 1.9.1 | Apache-2.0 OR MIT, [źródło](https://crates.io/crates/zeroize/1.9.1) |
| atomic-waker | 1.1.2 | Apache-2.0 OR MIT, [źródło](https://crates.io/crates/atomic-waker/1.1.2) |
| bytes | 1.12.1 | MIT, [źródło](https://crates.io/crates/bytes/1.12.1) |
| futures-core | 0.3.34 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/futures-core/0.3.34) |
| http | 1.5.0 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/http/1.5.0) |
| http-body | 1.1.0 | MIT, [źródło](https://crates.io/crates/http-body/1.1.0) |
| http-body-util | 0.1.5 | MIT, [źródło](https://crates.io/crates/http-body-util/0.1.5) |
| httparse | 1.10.1 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/httparse/1.10.1) |
| httpdate | 1.0.3 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/httpdate/1.0.3) |
| hyper | 1.12.0 | MIT, [źródło](https://crates.io/crates/hyper/1.12.0) |
| hyper-util | 0.1.21 | MIT, [źródło](https://crates.io/crates/hyper-util/0.1.21) |
| mio | 1.2.4 | MIT, [źródło](https://crates.io/crates/mio/1.2.4) |
| pin-project-lite | 0.2.17 | Apache-2.0 OR MIT, [źródło](https://crates.io/crates/pin-project-lite/0.2.17) |
| socket2 | 0.6.5 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/socket2/0.6.5) |
| tokio | 1.53.2 | MIT, [źródło](https://crates.io/crates/tokio/1.53.2) |
| tokio-macros | 2.7.2 | MIT, [źródło](https://crates.io/crates/tokio-macros/2.7.2) |
| tokio-rustls | 0.26.6 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/tokio-rustls/0.26.6) |
| windows-link | 0.2.1 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/windows-link/0.2.1) |
| windows-sys | 0.61.2 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/windows-sys/0.61.2) |

Od P3 narzędzie mock-phone używa także powyższych bibliotek base64, ring, rustls, serde, serde_json, time i httparse w tych samych przypiętych wersjach i na tych samych licencjach.

Od P4 mock-ciemnia korzysta również z powyższych serde, serde_json, base64, ring i time, a jego testy z rustls i httparse, w tych samych przypiętych wersjach i na tych samych licencjach.

Od R7 Ciemnia używa także base64 0.23.1 do kodowania skryptu sprzątania jako UTF-16LE dla systemowego Windows PowerShell, na powyższej licencji.

Od R8 ciemnia-core używa socket2 0.6.5 także bezpośrednio do ustawienia ograniczonych buforów TCP oraz TCP_NODELAY, na powyższej licencji MIT OR Apache-2.0 (D-176).

## Strażnik plików (R1)

NFC używa wersji bezpośredniej przypiętej w Cargo.toml oraz przechodniej przypiętej w Cargo.lock (D-127).

| Składnik | Wersja | Licencja i źródło |
|---|---|---|
| unicode-normalization | 0.1.25 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/unicode-normalization/0.1.25) |
| tinyvec | 1.13.3 | Zlib OR Apache-2.0 OR MIT, [źródło](https://crates.io/crates/tinyvec/1.13.3) |

## Wykrywanie mDNS (R4)

Wersje bezpośrednie są przypięte w Cargo.toml, a nowe przechodnie w Cargo.lock (D-134). Pozostałe zależności współdzielą wersje i licencje z powyższych tabel.

| Składnik | Wersja | Licencja i źródło |
|---|---|---|
| mdns-sd | 0.21.5 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/mdns-sd/0.21.5) |
| if-addrs | 0.15.0 | MIT OR BSD-3-Clause, [źródło](https://crates.io/crates/if-addrs/0.15.0) |
| fastrand | 2.5.0 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/fastrand/2.5.0) |
| flume | 0.12.0 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/flume/0.12.0) |
| futures-sink | 0.3.34 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/futures-sink/0.3.34) |
| lock_api | 0.4.14 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/lock_api/0.4.14) |
| scopeguard | 1.2.0 | MIT OR Apache-2.0, [źródło](https://crates.io/crates/scopeguard/1.2.0) |
| socket-pktinfo | 0.4.1 | MIT, [źródło](https://crates.io/crates/socket-pktinfo/0.4.1) |
| spin | 0.9.9 | MIT, [źródło](https://crates.io/crates/spin/0.9.9) |

## Konfiguracja TOML (R5)

Rdzeń używa toml 1.1.8+spec-1.1.0 jako zależności wykonawczej, przypiętej w Cargo.toml (D-138). Licencja MIT lub Apache-2.0 oraz źródła toml, serde_spanned, toml_datetime, toml_parser, toml_writer i winnow są w tabeli Rust powyżej; wcześniejsze użycie dotyczyło jedynie budowania zasobów. DPAPI i znane foldery używają systemowego Win32, bez nowej biblioteki.

## Okno parowania (R6)

qrcodegen 1.8.0, MIT, Copyright © Project Nayuki, [źródło i licencja](https://github.com/nayuki/QR-Code-generator/tree/v1.8.0/rust). Biblioteka koduje QR bez dodatkowych zależności; renderowanie i okno używają systemowego Win32.

Testy korzystają z quircs 0.10.3, MIT, [źródło i licencja](https://docs.rs/crate/quircs/0.10.3/source/LICENSE), oraz num-derive 0.4.2, MIT OR Apache-2.0, [źródło](https://crates.io/crates/num-derive/0.4.2). Pozostałe zależności dekodera oraz klienta mock-phone mają te same wersje i licencje co w powyższych tabelach. Nie trafiają z tego powodu do binarki Ciemni.
