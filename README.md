# Jobs+ Requirement Tooltips 1.0.0

[Polska wersja](README_PL.md)

Client-side NeoForge mod that displays Jobs+ and Item Restrictions requirements
in item tooltips.

## Compatibility

- Minecraft 1.21.1
- NeoForge 21.1.244 or newer in the 1.21.1 line

The mod reads restriction JSON files from active world datapacks:

```text
data/<namespace>/itemrestrictions/restrictions/*.json
```

It can display crafting, usage, equipment, repair and enchanting requirements.

## Current limitation

Version 1.0.0 works in:

- singleplayer
- a singleplayer world shared over LAN, on the host computer

It does not yet receive datapack restrictions from a dedicated server. A
dedicated-server player therefore cannot see server-only requirements in this
version, although the server can still enforce them through Item Restrictions.

## Installation

Copy `jobsrequirementtooltips-1.0.0.jar` to the client's `mods` folder.

## Build from source

JDK 21 is required. The Gradle wrapper downloads the correct Gradle version:

```powershell
.\gradlew.bat build
```

On Windows you can also double-click `build_mod.bat`. The compiled JAR is
written to `build/libs`.

## Related projects

- [Jobs Generator](https://github.com/Pyra00PL/jobs-generator)
- [Jobs+ Armor Restrictions](https://github.com/Pyra00PL/jobs-armor-restrictions)

## License

MIT. This project is an independent add-on and is not affiliated with the
authors of Jobs+ or Item Restrictions.

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG
OR MICROSOFT.
