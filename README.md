# De Lijn Wiget app
*Disclaimer* : Ik heb deze app gevibecode. Deze app is waarschijnlijk niet goed geoptimaliseerd en dat weet ik. Als je tegen vibe coden bent begrijp ik dat ook.
## Screenshots
<img width="236" height="136" alt="image" src="https://github.com/user-attachments/assets/24521147-61e3-4534-85d0-359afaaf95c8" />
<img width="236" height="136" alt="image" src="https://github.com/user-attachments/assets/ab4a17f7-e4b5-447d-9b62-c93382065efe" />

Ik wou hier een afbeelding zetten van wanneer het te vroeg is maar ja dat gebeurt niet bij de lijn

<img width="238" height="142" alt="image" src="https://github.com/user-attachments/assets/cd36cbf0-5230-4886-aff0-7ce23aca1f43" />
<img width="242" height="145" alt="image" src="https://github.com/user-attachments/assets/40bba0be-5df4-4d43-9ab0-16050446c1d2" />

## Functies

### Halte wiget
- Toont de volgende bus van de halte
- Optinoneel:
    - Herlaad knop
    - Digitaal openstappen
    - Ik zit er op (stuurt bericht)
    - Pijltjes knop (Voor als je stacked wigets hebt)
### Route wiget
- Toont een progress bar
- Toont hoeveel min. het nog is
- Welke route je hebt
- Je kunt een route kiezen

## Hoe API key te krijgen

1. Ga naar https://data.delijn.be/signup
2. Maak een acount en volg de instruties om een acount te maken
3. Klik op products rechtboven
<img width="550" height="57" alt="image" src="https://github.com/user-attachments/assets/607c6570-b568-4f1f-8a2f-fe65dff74588" />

4. Klik op Open Data Free Subscribe Here

<img width="431" height="220" alt="image" src="https://github.com/user-attachments/assets/513d1621-d651-492c-85f5-99da9a89080e" />

5. Geef de api key een naam zoals "De lijn wiget", klik op i agree to terms of service en klik dan subscribe
<img width="432" height="145" alt="image" src="https://github.com/user-attachments/assets/6d042e79-99e3-4295-b759-a46e7b06227d" />

6. Nu zie je je api key. Klik op het oogje kopieër ze en zet ze in het juiste vak in mijn app.
<img width="881" height="181" alt="image" src="https://github.com/user-attachments/assets/f4e7e802-c702-42c5-ae86-b576475389f8" />

<br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br><br>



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
