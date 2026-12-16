# Java Strike 🎯

**En hurtig multiplayer shooter i Java** - bygget med ren Java og Swing.

## 🎮 Spilfunktioner

- **Multiplayer支持**: Vær vært eller joined spil via LAN
- **To spiltilstande**:
  - **Deathmatch**: Dødskamp til 60 sekunder. Flest drab vinder! Døde spillere respawner efter 3 sek.
  - **Bomb Defusal**: Team-baseret bombefjernelse (Terrorister vs Counter-Terrorister)
- **Spawn-sites**: Faste spawn-punkter, valgt uden for fjendens synsfelt, med 2,5 sek. spawn-beskyttelse mod spawn-camping
- **Realistisk gameplay**: Bevægelige forhindringer, spawn-zoner, mållinje
- **FPS-overvågning**: Se din framerate i live

## 🚀 Hurtig Start

Kør spillet med følgende kommando:

```bash
java -jar java_strike.jar
```

**Systemkrav:**
- Java 11+ installeret
- Ca. 50MB ledig plads

## 🧭 Startmenu

Ved opstart vælger du navn, om du vil **hoste** eller **joine** (IP), spiltilstand, antal **bots** (0-8) og om **fog of war** skal være slået til. Dine valg huskes til næste gang.

## 🎯 Game Controls

| Key/Action | Beskrivelse |
|------------|-------------|
| **WASD** | Bevægelse |
| **Mouse** | Sigte |
| **Left Click** | Skyd |
| **E** | Interaktion (plant/defuse bombe) |
| **F** | Slå fog of war til/fra (kun host) |
| **B** | Tilføj en bot (kun host) |
| **R** | Reload (12 rounds, 1.5 s reload, 0.25 s between shots) |
| **F5** | Restart match (host) |
| **ESC** | Afslut |

## 🔧 Teknisk Information

**Arkitektur:**
- Ren Java Swing rendering
- TCP/IP netværk med 60 TPS server tick
- Single-threaded render loop
- Buffered rendering for optimal ydeevne

**Netværk:**
- Port: 4890 (konfigurerbar)
- 60 ticks per second server-side
- Client prediction og interpolation

## 📊 Ydelsesoptimeringer

Spillet er optimeret til høj FPS med:
- Disable antialiasing for maksimal ydeevne
- Simple rektangulær rendering i stedet for rounded corners
- Elimineret glow og shadow effekter
- Pre-cached colors og fonts
- Minimal objektoprettelse under gameplay

## 🛠 Byg

Byg projektet med Maven eller bygg dit jar direkte:

```bash
# From project root
mvn package

# Kør tests
mvn test

# Or run directly with javac/jar
```

## 📝 License

Privat projekt - alle rettigheder forbeholdes.

---

**Spil godt og hyggeligt!** 🎮
