# DUELS

Plugin competitiv de dueluri pentru **BlazeMC Network**, construit pentru **Paper 26.2+** si **Java 25**.

DUELS include matchmaking ranked/unranked, sistem de rankuri BRONZE → NEMESIS, nametag deasupra capului, provocari, kit editor, backup persistent de inventar, statistici Elo, spectator, GUI-uri MiniMessage, protectie arena/gheata si recuperare dupa crash.

## Cerinte

- Paper 26.2+
- Java 25
- Maven 3.8+ (doar pentru build)
- Soft-depend optionale: PlaceholderAPI, LuckPerms, Vault, WorldGuard, ItemsAdder, TAB

## Build

```bash
JAVA_HOME=/path/to/jdk-25 mvn -B clean package
cp target/DUELS-1.2.0.jar dist/
```

JAR-ul final: `dist/DUELS-1.2.0.jar`

Copiaza JAR-ul in `plugins/` pe serverul Paper si reporneste serverul.

## Rankuri

Ordine: **BRONZE → SILVER → GOLD → PLATINUM → DIAMOND → ONYX → NEMESIS**

Toate pragurile Elo, prefixele RGB, iconitele, comenzile de recompensa si regulile de promovare/retrogradare sunt in `config.yml` la `ranks:`.

Rank-ul apare deasupra capului ca **TextDisplay** (nu echipe scoreboard), ca sa nu intre in conflict cu TAB. Dupa promovare, demotare, join, reconnect si schimbare de lume se actualizeaza imediat.

## Ranked vs Unranked

- Ranked: matchmaking pe Elo, gain/loss, statistici ranked, promovare.
- Unranked: aceleasi kituri si arene, **fara** schimbare de Elo sau rank.
- Inventarul propriu si coada random raman unranked.

## Comenzi

| Comanda | Descriere |
| --- | --- |
| `/duels` | Meniul principal |
| `/duels queue [ranked\|unranked] [kit]` | Matchmaking |
| `/duels ranked` | Profil ranked |
| `/duels rematch` | Rematch |
| `/duels stats [player]` | Statistici |
| `/duels challenge <player>` | Provocare |
| `/duels accept <player>` | Accepta provocarea |
| `/duels deny <player>` | Refuza provocarea |
| `/duels leave` | Iesire din coada / duel / spectator |
| `/duels spectate <player>` | Spectate |
| `/duels kit` | Meniu kituri |
| `/duels announce` | Opt-out anunturi primite |
| `/duels announceown` | Opt-out anunturi proprii |
| `/duels admin` | Panou admin |
| `/simpleduelmenu` | Meniu simplu |

Admin:

- `/duels admin createkit <name>`
- `/duels admin deletekit <name>`
- `/duels admin setarena <name>`
- `/duels admin setspawn <arena> <1|2>`
- `/duels admin reload`
- `/duels admin setlobby`
- `/duels admin stats <player>`
- `/duels admin setelo <player> <elo>`
- `/duels admin setrank <player> <rank>`
- `/duels admin resetstats <player>`
- `/duels admin matches`
- `/duels admin queues`
- `/duels admin arenas`
- `/duels admin instances`
- `/duels admin lobbycheck`
- `/duels admin recovery`
- `/duels admin end <player>`
- `/duels admin createarena <name>`
- `/duels admin deletearena <name>`

## Permisiuni

- `duels.use` — default true
- `duels.queue`, `duels.challenge`, `duels.accept`, `duels.deny`, `duels.leave`, `duels.spectate`, `duels.stats`, `duels.kit`, `duels.ranked`, `duels.rematch`, `duels.simplemenu`
- `duels.stats.others`
- `duels.admin`, `duels.admin.kit`, `duels.admin.arena`, `duels.admin.reload`, `duels.admin.end`, `duels.admin.stats`
- `duels.bypass.command`

## PlaceholderAPI

- `%duels_rank%`
- `%duels_rank_display%`
- `%duels_rank_color%`
- `%duels_elo%`
- `%duels_rank_progress%`
- `%duels_next_rank%`
- `%duels_wins%`
- `%duels_losses%`
- `%duels_winrate%`
- `%duels_streak%`
- `%duels_matches%`
- `%duels_best_streak%`
- `%duels_queue%`
- `%duels_kit%`
- `%duels_opponent%`
- `%duels_in_match%`
- `%duels_mode%`

## TAB

Daca TAB este instalat:

1. DUELS **nu** scrie pe sidebar-ul TAB. Scoreboard-ul intern se dezactiveaza automat.
2. Rank-ul deasupra capului ramane un TextDisplay separat.
3. Pentru nametag TAB, adauga placeholder-ul in config-ul TAB:

```
%duels_rank_display%
```

Exemplu nametag:

```
above: "%duels_rank_display%"
```

Fara PlaceholderAPI, TAB nu poate citi rank-ul DUELS. Instaleaza PlaceholderAPI si verifica `/papi parse me %duels_rank%`.

## Anunturi coada

Implicit la **30 de secunde**. Se anunta doar jucatorii care au intra efectiv in matchmaking, grupati pe kit+mod, cu mesaj clickabil. Opt-out: `/duels announce` (primire) si `/duels announceown` (publicare).

## Protectie arena si gheata

`arena-protection` in `config.yml`:

- blocheaza break/place, explozii, foc, fluide, galeti
- opreste topirea ICE / PACKED_ICE / BLUE_ICE / FROSTED_ICE in regiuni DUELS si in lumile `duel_*`
- kiturile cu `allow-block-break: true` raman functionale
- nu modifica lumile din afara DUELS

## Lobby

Dupa meci, jucatorii sunt trimisi la `lobby.world` + coordonate. Daca lumea configurata nu este incarcata, pluginul **nu** cade silentios pe `world`. Verifica cu `/duels admin lobbycheck`. Loguri: prefix `[TELEPORT]`.

## Inventar

Inainte de a curata inventarul, DUELS salveaza pe disk:

- inventar, armura, offhand, cursor
- XP, viata, hunger, efecte, gamemode, locatie

Stari backup: `CREATED` → `INVENTORY_CLEARED` → `IN_MATCH` → `RESTORING` → `RESTORED`

Restaurarea se face exact o data. Backup-ul nu este sters inainte de restaurare confirmata.

## Baza de date

SQLite implicit (`plugins/DUELS/data/duels.db`). MySQL/MariaDB se activeaza din `config.yml`.

Tabele: `duels_stats`, `duels_history`, `duels_ranked`, `duels_season_ranks`, `duels_backups`, `duels_prefs`.

Operatiunile ruleaza asincron.

## Configurare arene

1. `/duels admin createarena arena1`
2. `/duels admin setspawn arena1 1`
3. Du-te la spawn-ul adversarului: `/duels admin setspawn arena1 2`
4. `/duels admin setarena arena1` pentru spectator spawn
5. `/duels admin setlobby`

Pentru o arena live (ex. `DuelArena`), pune `world: DuelArena` in `plugins/DUELS/arenas/<id>.yml` si `instances.enabled: false` daca nu folosesti copii izolate.

## Limba

`language: ro-ascii` este stilul implicit pentru mesaje (romana fara diacritice).

## Licenta

Proprietar: BlazeMC Network.
