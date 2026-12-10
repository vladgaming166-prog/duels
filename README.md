# DUELS

Plugin competitiv de dueluri pentru **BlazeMC Network**, construit pentru **Paper 26.2+** si **Java 25**.

DUELS nu este un plugin de baza. Include matchmaking ranked/unranked, provocari, kit editor in-game, backup persistent de inventar, statistici Elo, spectator, GUI-uri configurabile MiniMessage si recuperare dupa crash.

## Cerinte

- Paper 26.2+
- Java 25
- Maven 3.8+ (doar pentru build)
- Soft-depend optionale: PlaceholderAPI, LuckPerms, Vault, WorldGuard, ItemsAdder

## Build

Windows:

```bat
BUILD.bat
```

Linux / macOS:

```bash
JAVA_HOME=/path/to/jdk-25 mvn -B clean package
cp target/DUELS-1.0.0.jar dist/
```

JAR-ul final: `dist/DUELS-1.0.0.jar`

Copiaza JAR-ul in `plugins/` pe serverul Paper si reporneste serverul.

## Comenzi

| Comanda | Descriere |
| --- | --- |
| `/duels` | Meniul principal |
| `/duels queue` | Meniu matchmaking |
| `/duels stats [player]` | Statistici |
| `/duels challenge <player>` | Provocare |
| `/duels accept <player>` | Accepta provocarea |
| `/duels deny <player>` | Refuza provocarea |
| `/duels leave` | Iesire din coada / duel / spectator |
| `/duels spectate <player>` | Spectate |
| `/duels kit` | Meniu kituri |
| `/duels admin` | Panou admin |

Admin:

- `/duels admin createkit <name>`
- `/duels admin deletekit <name>`
- `/duels admin setarena <name>`
- `/duels admin setspawn <arena> <1\|2>`
- `/duels admin reload`
- `/duels admin setlobby`
- `/duels admin stats <player>`
- `/duels admin end <player>`
- `/duels admin createarena <name>`
- `/duels admin deletearena <name>`

## Permisiuni

- `duels.use` — default true
- `duels.queue`, `duels.challenge`, `duels.accept`, `duels.deny`, `duels.leave`, `duels.spectate`, `duels.stats`, `duels.kit`
- `duels.stats.others`
- `duels.admin`, `duels.admin.kit`, `duels.admin.arena`, `duels.admin.reload`, `duels.admin.end`, `duels.admin.stats`
- `duels.bypass.command`

## Kituri custom

Fiecare kit este un fisier YAML in `plugins/DUELS/kits/`.

Poti crea un kit nou fara a edita Java:

1. Tine itemele, armura si offhand-ul dorite in inventar.
2. Ruleaza `/duels admin createkit <nume>`.
3. Editeaza kitul din GUI.
4. Kitul apare automat in meniuri si in coada.

Itemele se salveaza ca **ItemStack complet** (NBT / data components): enchant-uri, atribute, potiuni, custom model data, iteme ItemsAdder.

## Inventar

Inainte de a curata inventarul, DUELS salveaza pe disk:

- inventar, armura, offhand, cursor
- XP, viata, hunger, efecte, gamemode, locatie

Stari backup: `CREATED` → `INVENTORY_CLEARED` → `IN_MATCH` → `RESTORING` → `RESTORED`

Restaurarea se face exact o data. La join, pluginul verifica sesiunile neterminate. La shutdown, restaureaza jucatorii online.

## Structura fisiere

```
plugins/DUELS/
  config.yml
  messages.yml
  menus/
  kits/
  arenas/
  data/
    duels.db
    backups/
    recovery.yml
```

## PlaceholderAPI

- `%duels_wins%`
- `%duels_losses%`
- `%duels_matches%`
- `%duels_winrate%`
- `%duels_elo%`
- `%duels_streak%`
- `%duels_best_streak%`
- `%duels_queue%`
- `%duels_kit%`
- `%duels_opponent%`
- `%duels_in_match%`

## Baza de date

SQLite implicit (`plugins/DUELS/data/duels.db`). MySQL/MariaDB se activeaza din `config.yml`.

Toate operatiunile de baza de date ruleaza asincron.

## Configurare arene

1. `/duels admin createarena arena1`
2. `/duels admin setspawn arena1 1`
3. Du-te la spawn-ul adversarului: `/duels admin setspawn arena1 2`
4. `/duels admin setarena arena1` pentru spectator spawn
5. `/duels admin setlobby`

## Licenta

Proprietar: BlazeMC Network.
