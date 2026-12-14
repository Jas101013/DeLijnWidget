# AI's Discription
## De Lijn Halt

Android app + home-screen widget for the next De Lijn departure at a stop you pick. The yellow cards follow the official halt-board look: line badge, destination, live minutes, route, and scheduled time with delay.

## What you get

- Search stops by name or halt number
- Nearby stops (location permission)
- Live doorkomsten from De Lijn Open Data
- Home-screen widget (one next departure, same card design)

## Open in Android Studio

This machine did not have Android Studio / the Android SDK installed when the project was created. On your PC:

1. Install [Android Studio](https://developer.android.com/studio) (includes JDK 17 and the SDK).
2. File → Open → `DeLijnWidget`.
3. Let Gradle sync. If `sdk.dir` in `local.properties` is wrong, Android Studio will rewrite it.
4. Run on a phone or emulator (API 26+).
5. Add the widget: long-press the home screen → Widgets → **De Lijn halte** → pick a stop.

API keys live in `local.properties` (`delijn.primary.key` / `delijn.secondary.key`). That file is gitignored.

## API used

[De Lijn Open Data](https://portal.delijn.be/products)

- `GET https://api.delijn.be/DLZoekOpenData/v1/zoek/haltes/{query}`
- `GET https://api.delijn.be/DLKernOpenData/api/v1/haltes/{entiteit}/{halte}`
- `GET https://api.delijn.be/DLKernOpenData/api/v1/haltes/{entiteit}/{halte}/real-time`
- `GET https://api.delijn.be/DLKernOpenData/api/v1/haltes/indebuurt/{lat},{lon}`
- `GET https://api.delijn.be/DLKernOpenData/api/v1/lijnen/{entiteit}/{lijn}`
- `GET https://api.delijn.be/DLKernOpenData/api/v1/lijnen/{entiteit}/{lijn}/lijnkleuren`

Header: `Ocp-Apim-Subscription-Key`.
