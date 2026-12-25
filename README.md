# KF20 Radar
Client mod for Minecraft Forge 1.8.9 (Java 8): BedWars opponent stats on PikaNetwork.

## Get the JAR with GitHub (nothing to install)
1. Extract the ZIP.
2. On github.com click **+ > New repository**, name it `KF20-Radar`, then **Create repository**.
3. Click **uploading an existing file**, drag in everything **inside** the `KF20 Radar` folder, and **Commit changes**.
4. Check the repository has `.github/workflows/build.yml`. Hidden folders are often skipped. If it is missing,
   choose **Add file > Create new file**, type `.github/workflows/build.yml`, paste that file's contents, and commit.
5. Open **Actions**, wait for a green tick, open the run, and download **KF20-Radar** under Artifacts.
6. Extract it and copy the jar (not one with "dev" in its name) into `.minecraft/mods`.

If the run fails, open the failed step and copy the error.

## First use
1. On PikaNetwork run `/linkaccount`, then `/apikey`.
2. Press **Right Shift** (or type `/bwconfig`), paste the key with Ctrl+V, click **Save & Close**.
3. Try `/stats YourName`. `/stats` alone lists the players found in this game.
   `/stats scan` scans the tab list even if BedWars is not detected.

The key is stored as plain text in `.minecraft/config/kf20radar.cfg`. Do not share it or upload it.

## Settings and buttons
Mod, chat alerts, lobby scan, match scan, HUD, unverified messages, HUD background, position, size and rows,
stats period, game mode, request limit, FKDR thresholds, API key and address. All are saved.
* **Copy Chat**: the last 100 chat messages received.
* **Copy Alerts**: lines like `[KF20 Radar] Player123 | FKDR: 5.42 | High Threat`.

Nothing is ever sent to other players. You paste it yourself.

## Threat levels
Alerts appear for FKDR above 1.0. Low is under 2, Medium 2+, High 5+, Extreme 10+.
The list can include teammates.

## API limitations
* A free personal key is needed; the official limit is 120 requests per minute (default here: 60).
* The request path `/api/profile/{name}/leaderboard?type=bedwars&interval=..&mode=..` and the reply format come
  from community documentation, not the official documentation page, which could not be opened.
  If the format differs, players show as **Unverified**; no numbers are made up.
* **Unverified** covers: no profile, no stats, rate limit, bad key, API error. It never means "nicked".
  Failed lookups may be retried after 30 seconds (next game or `/stats`).
* Only usernames visible in the tab list are used. Some servers hide or scramble names before a game starts.

## Lobby and match detection
Needs a server address containing "pika", "Bed Wars" in the sidebar and at most 16 player names. "waiting" or "starting"
in the sidebar means lobby, otherwise match. These words are assumptions: `/bwconfig debug` prints what the mod sees.
If they differ, edit `detect()` in `Tracker.java`.

## Rules
PikaNetwork lists stats overlays as allowed (checked 25 December 2026). Check again before use:
https://support.pika-network.net/articles/allowed-and-disallowed-modifications

`/stats` replaces the server's own `/stats` command. Remove KF20 Sentinel if installed, as both use these commands.
