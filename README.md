# Superhelden-Mod (Fabric 1.20.1)

## .jar bauen
Voraussetzungen: **JDK 17 oder neuer** + Internet (beim ersten Mal lädt Gradle Minecraft/Fabric herunter, ~3-5 Min).

Windows:   `gradlew.bat build`
Mac/Linux: `./gradlew build`

Fertige Mod: `build/libs/superhero-1.0.0.jar`  (die `-sources.jar` brauchst du nicht)

## Installieren
Fabric Loader (>= 0.14.21) + **Fabric API 0.92.2+1.20.1** + diese .jar in den `mods`-Ordner.
Für Multiplayer muss die Mod auf Server UND Client liegen.

## Spielen
Superserum craften (Werkbank):
    A D A      A = Amethystsplitter, D = Diamant,
    G B G      G = Goldener Apfel,   B = Glasflasche
    A D A
Trinken -> zufälliger Held. Nochmal trinken -> neuer (anderer) Held.

Tasten (Optionen > Steuerung > Superhelden, frei änderbar):
    R = Kraft 1     G = Kraft 2     H = Heldenmenü

Helden:  Solaris (Flug, Laseraugen) | Phantom (durch Blöcke gehen, Unsichtbarkeit)
         Titan (Bodenschlag, Titansprung) | Blitz (Blitzschritt, Donnerschlag)
         Inferno (Feuerball, Flammenaura)
Jeder hat 2 Passive, Energieleiste (regeneriert sich) und Cooldowns im HUD.

Test-Befehle (OP): /hero set <solaris|phantom|titan|blitz|inferno>   /hero clear

## Ohne Installation bauen (GitHub)
1. Kostenloses Konto auf github.com, neues Repository erstellen.
2. Den kompletten Inhalt dieses Ordners hochladen ("Add file" > "Upload files"; auch den versteckten Ordner .github).
3. Tab "Actions" > Workflow "Build Mod" läuft automatisch (~5 Min).
4. Fertigen Lauf öffnen > unten bei "Artifacts" **superhero-mod** herunterladen > darin liegt die .jar.
