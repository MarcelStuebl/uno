# Contributing

**UNO** ist ein internes ITP-Schulprojekt der HTBLA Steyr.  

---

## Projektteam

| Name | Zuständigkeiten | Kontakt |
|---|---|---|
| Marcel STÜBL | Server, Backend, Docker, Docs | mstuebl@htl-steyr.ac.at |
| Moritz RASCHKO | Game Rules, Frontend, Backend, Design, Docs | mraschk1@htl-steyr.ac.at |
| Jonas FÜRLINGER | Game Rules, Backend, Frontend, Docs | jfuerlin@htl-steyr.ac.at |
| Manuel HORETH | Logic, Backend, Frontend, Docs | mhoreth@htl-steyr.ac.at |

---

## Interne Entwicklungsregeln

### Branches

- `master` — **kein direktes Pushen**
- Vor dem Merge in `master` sollte mindestens ein anderes Teammitglied reviewen
- Pull Requests von außerhalb des Teams **muss** ein Teammitglied reviewen

### Sicherheit

- Alle Teammitglieder verwenden Zwei-Faktor-Authentifizierung für GitHub und SignPath
- Wer Releases zum Signieren freigibt, steht in der [Code signing policy](README.md#code-signing-policy)

### Commits

- Commit-Messages kurz und auf Englisch oder Deutsch
- Format: `<typ>: <beschreibung>` — z. B. `feat: Kartenlogik implementiert` oder `fix: Draw-Two-Bug behoben`
- Typen: `feat`, `fix`, `docs`, `refactor`, `test`, `chore`

### Was nie ins Repository darf

- Passwörter, API-Keys oder Tokens (`.env`-Dateien in `.gitignore` eintragen)
- Persönliche Daten von Dritten
- Unnötige Build-Artefakte oder `node_modules`

---

*HTBLA Steyr – ITP-Projekt „UNO"*
