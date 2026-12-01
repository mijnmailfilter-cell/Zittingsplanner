# Zittingsplanner ⚖️

Android-app om per zitting bij te houden welke stappen al gedaan zijn.

## Nieuwe zitting
1. Tik op **＋ Nieuwe zitting**.
2. Kies het aantal zaken (1–10).
3. Tik per zaak de eerste letter aan (met **‹ Terug** herstel je een vergissing).
4. Kies per zaak **Inhoudelijk** of **Proforma**.

De zitting krijgt de datum van vandaag; tik bovenaan op de datum om die te wijzigen.

## De lijst
| Stadium | Wat |
|---|---|
| Appointeren | één vinkje |
| Verdelen | naam per zaak |
| Voorbereid door griffier | alle zaken |
| Zelf voorbereid | alle zaken |
| Behandeld op zitting | alle zaken |
| Wie doet uitspraak | één naam |
| Vonnis / PV gemaakt door griffier | alle zaken |
| Nagekeken door jongste | alleen inhoudelijk |
| Nagekeken door oudste | alleen inhoudelijk |
| Zelf nagekeken | alle zaken |
| Definitief gemaakt | alle zaken |
| Uitgesproken | alleen inhoudelijk |
| Gepubliceerd | alleen inhoudelijk |

- Tik op een kop om een stadium in of uit te klappen; afgeronde stadia staan ingeklapt en worden groen.
- In het overzicht zie je per zitting de voortgang en de volgende stap.
- Lang drukken op een zitting in het overzicht = verwijderen.

## Installeren
Elke push naar `main` bouwt automatisch een nieuwe versie. Open op je telefoon
**Releases** → nieuwste versie → `Zittingsplanner.apk`. Updates installeer je gewoon
over de oude heen; je zittingen blijven bewaard.

Ondertekening: zelfde versleutelde sleutel en secret `SIGNING_PASSWORD` als de andere apps.
Het icoon wordt gemaakt met `python3 tools/make_icon.py`.
