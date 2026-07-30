# Jobs+ Requirement Tooltips 1.0.0

[English version](README.md)

Kliencki mod NeoForge, który pokazuje wymagania Jobs+ i Item Restrictions
w podpowiedziach przedmiotów.

## Zgodność

- Minecraft 1.21.1
- NeoForge 21.1.244 lub nowszy z gałęzi 1.21.1

Mod odczytuje pliki restrykcji z datapacków aktywnego świata:

```text
data/<namespace>/itemrestrictions/restrictions/*.json
```

Może pokazywać wymagania craftingu, używania, zakładania, naprawiania
i enchantowania.

## Obecne ograniczenie

Wersja 1.0.0 działa w:

- singleplayer
- świecie singleplayer udostępnionym przez LAN, na komputerze gospodarza

Nie odbiera jeszcze restrykcji datapacka z serwera dedykowanego. Gracz na
serwerze dedykowanym nie zobaczy więc w tej wersji wymagań istniejących
wyłącznie na serwerze, chociaż serwer nadal może je egzekwować przez Item
Restrictions.

## Instalacja

Skopiuj `jobsrequirementtooltips-1.0.0.jar` do folderu `mods` klienta.

## Kompilacja ze źródeł

Wymagane jest JDK 21. Dołączony Gradle Wrapper pobierze właściwą wersję Gradle:

```powershell
.\gradlew.bat build
```

W Windows można też uruchomić dwuklikiem `build_mod.bat`. Gotowy plik JAR
pojawi się w `build/libs`.

## Powiązane projekty

- [Jobs Generator](https://github.com/Pyra00PL/jobs-generator)
- [Jobs+ Armor Restrictions](https://github.com/Pyra00PL/jobs-armor-restrictions)

## Licencja

MIT. Jest to niezależny dodatek, niepowiązany z autorami Jobs+ ani Item
Restrictions.

TO NIE JEST OFICJALNY PRODUKT MINECRAFT. PROJEKT NIE JEST ZATWIERDZONY ANI
POWIĄZANY Z MOJANG LUB MICROSOFT.
