# Font Licenses

## Bundled Fonts (`app/src/main/res/font/`)

All fonts bundled in the APK under `app/src/main/res/font/` are licensed under the **SIL Open Font License, Version 1.1** (`SIL OFL 1.1`) and include full Latin and Devanagari script support. Full license texts are stored under [`docs/font_licenses/`](font_licenses/).

| Font Family | Resource Files | Copyright / Source | License File |
|---|---|---|---|
| **Poppins** | `poppins_regular.ttf`, `poppins_bold.ttf` | Copyright 2020 The Poppins Project Authors (https://github.com/itfoundry/Poppins) | [`poppins_OFL.txt`](font_licenses/poppins_OFL.txt) |
| **Hind** | `hind_regular.ttf`, `hind_bold.ttf` | Copyright (c) 2014, Indian Type Foundry (info@indiantypefoundry.com) | [`hind_OFL.txt`](font_licenses/hind_OFL.txt) |
| **Martel Sans** | `martel_sans_regular.ttf`, `martel_sans_bold.ttf` | Copyright (c) 2014 Dan Reynolds; Copyright (c) 2014 Mathieu Réguer | [`martel_sans_OFL.txt`](font_licenses/martel_sans_OFL.txt) |
| **Vesper Libre** | `vesper_libre_regular.ttf`, `vesper_libre_bold.ttf` | Copyright (c) 2007, Robert Keller (www.motaitalic.com) | [`vesper_libre_OFL.txt`](font_licenses/vesper_libre_OFL.txt) |
| **Yantramanav** | `yantramanav_regular.ttf`, `yantramanav_bold.ttf` | Copyright 2014, Erin McLaughlin; Copyright 2010, Google Inc. | [`yantramanav_OFL.txt`](font_licenses/yantramanav_OFL.txt) |

**Bundled binary size:** 1,833,696 bytes (~1.75 MB).

---

## Downloadable Google Fonts (`assets/font_catalog.json`)

Optional font families listed in the in-app **Choose Font** picker are downloaded on demand over HTTPS from the `google/fonts` repository pinned at commit `38f49ace70adb7c6cfa5953562eba3fd59a01cb7` and stored locally on the device (`filesDir/fonts/`).

- **Downloaded fonts keep their own upstream licenses** (`OFL-1.1`, `Apache-2.0`, or `UFL-1.0`), as indicated beside each font in the picker and recorded per entry in `app/src/main/assets/font_catalog.json`.
- Custom `.ttf`/`.otf` font files imported by the user remain governed by whatever license accompanies those user-provided font files.
