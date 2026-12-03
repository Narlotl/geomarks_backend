# geomarks_backend

Backend for [Narlotl/GeoMarks](https://github.com/narlotl/geomarks). Runs on Firebase.

## Running

`./gradlew run --args="STATE [PRODUCTION]"`
- `STATE`: Two-letter state code of datasheet to download.
- `PRODUCTION` (optional): If included, writes to production database instead of emulators. Will write to emulators if not present.

## Using

Get markers:
`GET https://surveymarkers.eliasfretwell.com/getMarkers?<args>`
| Parameter | Description | Required |
| --- | --- | --- |
| lat | Center of search latitude. | `true` |
| lon | Center of search longitude. | `true` |
| radius | Search radius (default 5, max 50) | `false` |

Get images:
`GET https://surveymarkers.eliasfretwell.com/getImages?pid=<PID>`
| Parameter | Description | Required |
| --- | --- | --- |
| pid | PID of marker to get images for. | `true` |
