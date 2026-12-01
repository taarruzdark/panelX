# Third-party software

Kumanda itself is released under the [MIT license](LICENSE). The Mac app and the tablet app also ship the
components below, each under its own license. They are included unmodified.

## Mac app (Kumanda.app)

Kumanda.app carries a Python runtime for Apple Silicon and Intel in `Contents/Resources/runtime/`, with these
packages installed from PyPI (see `agent/requirements.txt` and `agent/requirements-wifi.txt`).

| Component | Version | License | Source |
| --- | --- | --- | --- |
| CPython | 3.12 | Python Software Foundation License 2.0 | https://www.python.org |
| python-build-standalone | 20261124 | MPL-2.0 | https://github.com/astral-sh/python-build-standalone |
| cryptography | 48.0.1 | Apache-2.0 OR BSD-3-Clause | https://github.com/pyca/cryptography |
| cffi | 2.1.1 | MIT-0 | https://github.com/python-cffi/cffi |
| pycparser | 3.12 | BSD-3-Clause | https://github.com/eliben/pycparser |
| ifaddr | 0.2.0 | MIT | https://github.com/ifaddr/ifaddr |
| psutil | 7.2.2 | BSD-3-Clause | https://github.com/giampaolo/psutil |
| qrcode | 8.2 | BSD-3-Clause (parts from pyqrnative under MIT) | https://github.com/lincolnloop/python-qrcode |
| zeroconf | 0.154.0 | LGPL-2.1-or-later | https://github.com/python-zeroconf/python-zeroconf |
| pip | 26.3 | MIT | https://github.com/pypa/pip |

CPython’s runtime links libraries such as OpenSSL, SQLite, libffi, zlib, bzip2, xz and expat. Their license texts
are in `lib/python3.12/LICENSE.txt` inside each runtime folder. Every package keeps its own license file in its
`*.dist-info` folder under `lib/python3.12/site-packages/`.

zeroconf is used as a separate, unmodified library; it can be replaced with another build of the same version
by swapping its folder in `site-packages`.

## Tablet app (Kumanda.apk)

| Component | Version | License | Source |
| --- | --- | --- | --- |
| ZXing core | 3.5.3 | Apache-2.0 | https://github.com/zxing/zxing |

ZXing reads the pairing QR code with the tablet’s camera. Its license text travels inside the APK as
`assets/licenses/ZXing-LICENSE.txt` and is also at https://www.apache.org/licenses/LICENSE-2.0.

## Data services

| Service | Used for | Terms |
| --- | --- | --- |
| [Open-Meteo](https://open-meteo.com) | Weather widget: forecast and city search, requested by the Mac only while a weather widget is on a page | Data under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/); the widget shows “Open-Meteo” as its source |

## Build tools (not shipped)

The Android SDK, its build tools and a JDK are used to build the APK and are not part of either app.

## Trademarks

Mac, macOS, MacBook Pro, Touch Bar, Finder, Safari, Music and Keynote are trademarks of Apple Inc. Claude and
Claude Code are trademarks of Anthropic. Codex and ChatGPT are trademarks of OpenAI. Other product names belong
to their owners. They are named only to describe compatibility; Kumanda is an independent project and is not
affiliated with or endorsed by any of these companies.
