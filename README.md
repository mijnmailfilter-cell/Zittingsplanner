# Zittingsplanner ⚖️

Android-app om per zitting bij te houden welke stappen al gedaan zijn.

## Uiterlijk
Licht ontwerp met pastelkaarten (lila, roze, mint, zand — om de beurt) die als een kaartenbak
over elkaar liggen. Per kaart: weekdag, datum, dagdeel (hele dag / ochtend / middag),
percentage gereed en de volgende stap. Bovenaan een maandkiezer (‹ DEC ›) die naar de
eerste zitting van die maand springt en tijdens scrollen meeloopt.
Lettertype: Inter (SIL Open Font License, zie `licenses/`).

## Nieuwe zitting
1. Tik op de ronde **+** rechtsboven en kies de datum.
2. Kies het aantal zaken (1–10).
3. Tik per zaak de eerste letter aan (met **‹ Terug** herstel je een vergissing). Boven de letters kun je
   optioneel een korte omschrijving typen (bijv. *hond geslagen*); die verschijnt achter het letterrondje.
4. Kies per zaak **Inhoudelijk** of **Proforma**.
5. Kies **Hele dag**, **Ochtend** of **Middag** (agenda-zittingen krijgen dit automatisch).


## Uit je agenda
De app leest (na toestemming) de agenda **WERK** op je telefoon. Elke komende afspraak
waarvan de titel met **MK** begint (MK, MKC1, …) wordt automatisch een zitting, met datum,
tijd en titel. Zaken vul je daarna in bij **Appointeren**. Verplaatst de afspraak, dan
schuift de zitting mee. Een verwijderde agenda-zitting komt niet terug.

## PR, PR gedetineerd en Kanton
Afspraken in de WERK-agenda die beginnen met **PR** (ook "PR gedetineerd", getoond als PR) of **Kanton** worden
een smalle kaart: *ma 18 jan | PR* met rechts het dagdeel. MK-zittingen hebben dezelfde smalle kaart (*ma 18 jan | MK*). Open je die, dan staat er één afvinklijst:
appointering ontvangen, griffier check notitie, griffier voorbereid, zelf voorbereid,
AMV's ontvangen, PV's ontvangen, AMV's nagekeken, PV's nagekeken, getekend, ingeleverd.
Met **+** kies je na de datum zelf het soort: MK, PR of Kanton.

## Wijzigen
- **✎ Bewerken** (bij Appointeren): letter wijzigen (tik op de letter), omschrijving wijzigen (tik op de tekst), inhoudelijk/proforma omzetten,
  zaak verwijderen (✕ → Zeker?) of zaak toevoegen. De vinkjes schuiven netjes mee.
- **Categorievinkje** rechts in de kop vinkt alle zaken in die categorie in één keer af (of uit).
- **Zitting afgerond** (in de kop en op de kaart in het overzicht) vinkt de zitting als geheel
  af zonder de categorieën te veranderen. Afgeronde zittingen staan grijs onder **Afgerond**.

## De lijst
| Stadium | Wat |
|---|---|
| Appointeren | zaken invullen (aantal, letters, inhoudelijk/proforma); klaar zodra ingevuld |
| Verdelen | naam per zaak |
| Wensen uitgevraagd? | alleen proforma's |
| Voorbereid door griffier | alle zaken |
| Zelf voorbereid | alle zaken |
| Behandeld op zitting | alle zaken |
| Wie doet uitspraak | één naam (alleen als er een inhoudelijke zaak is) |
| Vonnis gemaakt door griffier | alleen inhoudelijk |
| PV gemaakt door griffier | alleen proforma's |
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
