# geomarks_backend

Backend for [https://github.com/narlotl/geomarks](Narlotl/GeoMarks). Runs on Firebase.

## Running

`./gradlew run --args="STATE [PRODUCTION]"`
- `STATE`: Two-letter state code of datasheet to download.
- `PRODUCTION` (optional): If included, writes to production database instead of emulators. Will write to emulators if not present.
