# Veil

Veil is a game launcher (frontend) for Android. It finds the game files on your device, organizes them by console, downloads artwork and game information, and starts each game in an emulator you have installed. Veil is not an emulator and does not include any games.

Contents

1. Requirements
2. Installing
3. First-run setup
4. Preparing your game folders
5. Adding games
6. The home screen
7. Controller reference
8. The game page
9. Themes
10. Display settings
11. Emulators
12. Xbox 360
13. Android games
14. Artwork and game information (scraping)
15. Favorites, recently played, collections and hidden games
16. Deleting and restoring games
17. Backup and shareable configs
18. Using Veil as your home screen
19. In-app tips
20. Troubleshooting
21. For developers


## 1. Requirements

- Android 10 or newer.
- At least one emulator installed for the consoles you want to play. See section 11 for the emulators Veil supports out of the box.
- Your own game files (ROMs, disc images). Veil does not download games.
- Works with touch, a keyboard or a controller. Every screen can be used with a controller alone.
- Designed for handheld gaming devices (Retroid, AYN, Anbernic and similar), and also works on phones and tablets in either orientation.


## 2. Installing

1. Copy the Veil APK file to your device.
2. Open it with a file manager and allow installation from that source if Android asks.
3. Open Veil. If Android asks for permission to show notifications, allow it. Veil uses notifications to show the progress of folder scans and artwork downloads.


## 3. First-run setup

The setup wizard runs the first time you open Veil. It has these steps:

1. Welcome. Choose Quick setup, Choose systems myself, or Skip for now.
2. Emulators. Veil lists the supported emulators it found on the device. You can continue without any and install them later.
3. Systems. Pick the consoles you want. Consoles that have an installed emulator are selected for you. Use the search field to find a console.
4. Folders. Choose your ROM root folder (for example a folder named Roms that contains snes, psx, ps2 and so on). Veil matches each sub-folder to a console by its name and lists the consoles it found, each with a checkbox. All are checked; uncheck any console you do not want to import. Folders it does not recognize are listed so you can assign them later.
5. Theme. Pick one of the four themes. You can change it at any time.

When you finish, Veil scans the folders and, if a scraper is set up, starts downloading artwork in the background.


## 4. Preparing your game folders

Veil works best with one folder per console inside a single root folder. Example:

    Roms/
      snes/
      psx/
      ps2/
      ns/
      xbox360/
        Angry Birds Trilogy/
          DVD.iso

4.1 Folder names

Veil recognizes these folder names (letter case, spaces, dashes and underscores are ignored):

- Nintendo Entertainment System: nes, famicom, fc, nintendo, fds
- Super Nintendo: snes, sfc, supernintendo, superfamicom, supernes
- Nintendo 64: n64, nintendo64
- Nintendo GameCube: gc, gamecube, ngc, gcn
- Nintendo Wii: wii
- Nintendo Wii U: wiiu
- Nintendo Switch: switch, ns, nx, nintendoswitch
- Game Boy: gb, gameboy
- Game Boy Color: gbc, gameboycolor
- Game Boy Advance: gba, gameboyadvance
- Nintendo DS: nds, ds, nintendods
- Nintendo 3DS: 3ds, n3ds, nintendo3ds
- Virtual Boy: virtualboy, vb
- Pokemon Mini: pokemini
- Sony PlayStation: psx, ps1, playstation, playstation1
- Sony PlayStation 2: ps2, playstation2
- Sony PlayStation Portable: psp, playstationportable
- Sony PlayStation Vita: psvita, vita, psv
- Microsoft Xbox: xbox, xbox1
- Microsoft Xbox 360: xbox360, x360
- Sega Genesis / Mega Drive: genesis, megadrive, md, segagenesis
- Sega Master System: mastersystem, sms
- Sega Game Gear: gamegear, gg
- Sega CD / Mega-CD: segacd, megacd
- Sega 32X: sega32x, 32x
- Sega Saturn: saturn, segasaturn
- Sega Dreamcast: dreamcast, dc
- PC Engine / TurboGrafx-16: pcengine, pce, tg16, turbografx16, turbografx
- Neo Geo: neogeo
- Neo Geo Pocket / Color: ngp, ngpc, neogeopocket, neogeopocketcolor
- Arcade (MAME / FBNeo): arcade, mame, fbneo, fba, cps1, cps2, cps3
- WonderSwan / Color: wonderswan, ws, wsc, wonderswancolor
- Atari 2600: atari2600, 2600, atari
- Atari 7800: atari7800, 7800
- Atari Lynx: lynx, atarilynx
- 3DO Interactive Multiplayer: 3do
- MSX / MSX2: msx, msx2

A folder with any other name can still be used. Add it to a console by hand (section 5.2).

4.2 File types

Each console only picks up its own file types. For example, Super Nintendo uses sfc, smc, fig, swc, bs, zip and 7z, and Xbox 360 uses iso, xex, zar and xendroid. The full list for each console is shown and can be changed in that console's settings (Settings > Library > Manage platforms > the console > Scanning > File extensions).

4.3 Game titles

Veil turns file names into clean titles. Region and version tags in brackets are removed, underscores become spaces, and names like "Legend of Zelda, The" become "The Legend of Zelda". Example: "Legend of Zelda, The - A Link to the Past (USA) [!].sfc" is shown as "The Legend of Zelda - A Link to the Past".

4.4 One folder per game

Some consoles are usually stored with one folder per game and a fixed file name inside, for example "Angry Birds Trilogy/DVD.iso" or "Halo 3/default.xex". When a file has a generic name and sits in its own sub-folder, Veil uses the folder name as the game title instead. Generic names are: dvd, disc, disk, cd, game, default, image, rom, iso, eboot, main, boot, content and data, with or without a number (for example "Disc 1"). The folder name is also used to look the game up when downloading artwork.

4.5 Multi-disc and multi-file games

- If a folder contains an m3u playlist, the files listed in it are hidden and the playlist is shown as one game.
- If a folder contains a cue or gdi sheet, its bin and raw track files are hidden.

4.6 Folders Veil skips

These folder names are never scanned: bios, saves, save, states, savestates, screenshots, media, images, videos, manuals, cheats, system, _ignore, downloaded_images, thumbnails, covers. Save files, configuration files and images (sav, srm, state, cfg, txt, nfo, jpg, png, xml, dat, db, ini, log, mcr) are never treated as games. You can add your own ignore patterns per console (section 5.2), for example *(beta)*.

4.7 SD cards

Folders on SD cards work the same way as folders on internal storage.


## 5. Adding games

5.1 Bulk import (recommended)

1. Open the sidebar and go to Settings > Library > Bulk import ROM root.
2. Choose the root folder that contains your console folders.
3. Check the list of matched folders and confirm.

Veil creates the consoles, links the folders, and scans them.

5.2 Adding one console by hand

1. Go to Settings > Library > Add a platform, or choose Add platform in the sidebar.
2. Pick the console. Veil selects the best installed emulator for it.
3. On the console's settings page, choose Add folder and pick the folder that holds its games. You can add more than one folder.

The console's settings page also has:

- Display name.
- Default emulator, chosen from the emulators that support the console.
- RetroArch core override (only when RetroArch is the emulator).
- ROM folders, with Add folder, Sync now and Add a single game file.
- Scraping: Scrape missing artwork, and Re-scrape everything.
- Scanning: Scan sub-folders on or off, File extensions, and Ignore patterns (comma separated, * matches anything).
- Appearance: display settings for this console only (section 10), and Reset to global display settings.
- Hide this platform.
- Remove platform. This removes the console and its games from Veil. Your files are not touched.

5.3 Adding a single game file

On the console's settings page, choose Add a single game file and pick the file.

5.4 Keeping the library up to date

Veil scans folders when they are added. To find new or removed files later, use any of these:

- The Sync button in the top bar of the home screen (syncs the current console, or everything when All is selected).
- Sync all folders in the sidebar or in Settings > Library.
- Sync now on a console's settings page.

Favorites, play history, custom titles and artwork are kept when you sync.

5.5 Managing consoles

Settings > Library > Manage platforms lists every console. From here you can reorder them (the order is used in the sidebar and for L1/R1), hide them, and open their settings.


## 6. The home screen

What the home screen looks like depends on the theme (section 9). This section describes the default theme (Dark, and Light).

6.1 Top bar

From left to right:

- Menu button. Opens the sidebar.
- Title and game count of the current list.
- Console row. All, then every console that has games, then Android. L1 and R1 move one console left or right; the keys at each end of the row can also be tapped. On a phone held upright the console row moves to its own line under the title.
- Search. Searches the current list by title.
- View. Changes the layout (section 10).
- Sort. Title, Recently played, Recently added, Most played, Release year, Rating or Platform.
- Sync. Scans the current console's folders, or every folder when All is selected.

While a scan or artwork download is running, a progress bar appears under the top bar. Artwork downloads can be cancelled from there.

6.2 Games

Games are shown in the chosen layout, in sort order from left to right and top to bottom. Each card can show box art, the game title, a console badge, a favorite marker, and the year and genre.

6.3 Sidebar

Open it with the Menu button or Start. It contains:

- All Games, Favorites, Recently Played.
- Platforms (can be collapsed). Every console that has games, with its game count. Android games appears here until you add some (section 13). Add platform.
- Collections, if you have any.
- Genres, once games have been scraped.
- Library tools: Sync all folders, Scrape missing artwork.
- Tips.
- Settings.

Pressing left or right closes the sidebar. You can also keep a narrow icon rail on screen at all times (Settings > Appearance > Sidebar > Always show navigation rail).

6.4 Settings

Settings is one screen split into sections: Library, Appearance, Controls, Emulators, Scraper, Backup & configs, and About. On wide screens the sections are listed on the left and the selected section is shown on the right; press right to enter a section. On narrow screens, choose a section to open it.


## 7. Controller reference

On the home screen and in game lists:

- A: open the selected game's page.
- B: back, or close the sidebar or menu.
- X: start the selected game straight away.
- Y: add or remove the selected game from favorites.
- L1 / R1: previous / next console.
- Start: open or close the sidebar (the menu in the Gallery theme).
- Select: open search.
- D-pad: move.

Touch equivalents: tap a game to open its page, long-press to start it.

If your device uses a Nintendo-style layout where the right face button confirms, turn on Settings > Controls > Swap A / B. The list of shortcuts is also shown under Settings > Controls > Shortcuts.


## 8. The game page

Choosing a game opens its page. It shows the artwork, title, console, year, genre, developer, publisher, number of players, rating and description, plus which emulator will be used. Play is selected first, so pressing A twice from a list starts the game.

Actions on the page:

- Play.
- Favorite.
- Edit info: title, release year, genre, developer, publisher, players and description. A title you change yourself is never overwritten by scraping.
- Edit artwork: replace or clear the box art, screenshot, logo and hero image with your own pictures, or re-scrape this game.
- Emulator: use a different emulator for this game only, or go back to the console's default.
- Collections: add the game to collections, or create a new one.
- Hide or Unhide.
- Delete (section 16).
- File: shows the file name and location. Choose Change to point the game at a different file.


## 9. Themes

Change the theme in Settings > Appearance > Theme. There are four:

- Dark (default). Charcoal gray with white text and turquoise accents. Top bar with console row, grid of games, sidebar.
- Light. The same layout with a bright background.
- Gallery. A sideways carousel of consoles. Each console card shows a screenshot from one of its games (or hero art when there is no screenshot), or just the console's name until artwork is downloaded. Left and right (or L1 and R1) move between consoles, A opens a console's game list with a large screenshot and description for the selected game, and B returns to the consoles. There is no sidebar; Start opens a menu with the same options.
- Minimal. Text only, on a black screen. The first list shows your consoles plus Favorites and Recently Played; choosing one lists its games. The selected line is highlighted in a white pill. The only buttons are the menu and, inside a game list, a back arrow, both in the top corner. The game page uses the same plain text style.


## 10. Display settings

Settings > Appearance applies to every console. Each console can override these settings from its own settings page (Appearance).

- View mode: Default (the theme's layout), Compact grid, Large grid, List, Hero carousel, Bubbles. Also available from the View button on the home screen.
- Artwork shown on cards: Box art, Screenshot, Logo, or Hero / fan art.
- Aspect ratio: Match platform (each console's real box shape), Portrait 2:3, Square, Landscape 16:9.
- Sort.
- Card size.
- Corner radius.
- Overlays: Show titles, Platform badge, Metadata overlay (year and genre), Drop shadows, Platform bar (the console row at the top of the home screen).

In grids, every card sits in a slot of the same size so rows stay even. Boxes with a different shape from the rest keep their real proportions.


## 11. Emulators

11.1 Supported emulators

Veil includes launch profiles for these emulators. When more than one is installed for a console, Veil picks one as the default; you can change it per console or per game.

- Nintendo Switch: Eden, Citron, Sudachi, yuzu (legacy).
- Nintendo DS: melonDS, DraStic.
- Nintendo 3DS: Azahar, Citra and its forks.
- Nintendo 64: M64Plus FZ.
- Nintendo GameCube and Wii: Dolphin.
- Game Boy Advance: Pizza Boy GBA.
- Game Boy and Game Boy Color: Pizza Boy GBC.
- Sony PlayStation: DuckStation.
- Sony PlayStation 2: NetherSX2 / AetherSX2.
- Sony PlayStation Portable: PPSSPP.
- Sony PlayStation Vita: Vita3K.
- Sega Dreamcast: Redream, Flycast. Flycast also covers Arcade (Naomi/Atomiswave).
- Microsoft Xbox 360: Xendroid-Plus (section 12).
- RetroArch: NES, SNES, N64, Game Boy, Game Boy Color, Game Boy Advance, DS, Virtual Boy, Pokemon Mini, PlayStation, PSP, Genesis, Master System, Game Gear, Sega CD, 32X, Saturn, Dreamcast, PC Engine, Neo Geo, Neo Geo Pocket, Arcade, WonderSwan, Atari 2600, Atari 7800, Lynx, 3DO and MSX.
- Ask Android (Open with...). Works for any console. Android shows its app chooser so you can pick the app.

Settings > Emulators lists every profile and whether it is installed. Re-detect installed emulators checks again after you install a new emulator, and fills in a default emulator for any console that has none.

11.2 Emulator notes

- RetroArch and DraStic need a real file path. Veil works out the path from the folder you picked. The emulator must have its own All files access permission to read it.
- RetroArch uses a default core for each console. You can choose a different core on the console's settings page (RetroArch core override), using the core name without "_libretro_android.so".
- Vita3K starts installed games by title ID. Create an empty file named after the ID, for example PCSE00491.psvita, in your Vita folder.

11.3 Adding or changing an emulator

Settings > Emulators > Add a custom emulator works with any app that can open a file through an Android intent. Fill in:

- Name.
- Package names. The app's application ID, or several separated by commas in order of preference. The first one installed is used.
- Platform ids. The consoles it supports, for example snes, psx, or * for all.
- Activity class. The full class name of the screen that opens a game, or a name starting with a dot relative to the package.
- Action, Data and MIME type. Data is usually {rom_uri}.
- Extras. One per line, written as key=value, optionally followed by :TYPE. Types are STRING (default), BOOL, INT, LONG, FLOAT, URI and STRING_ARRAY.
- Flags, for example NEW_TASK, CLEAR_TASK, CLEAR_TOP, NO_HISTORY.

Instead of the fields above you can enter an am start command, which replaces them. Example:

    -n me.magnum.melonds/.ui.emulator.EmulatorActivity --es uri {rom_uri}

Placeholders you can use in any field:

- {rom_uri}: the file's content URI (preferred; works with Android's storage rules).
- {rom_path}: the file's real path, for apps that need one.
- {rom_name}: the file name.
- {rom_stem}: the file name without its extension.
- {rom_dir}: the folder that contains the file.
- {package}: the installed package name.
- {core}: the RetroArch core.
- {title}: the game title.

You can also open a built-in profile and edit it. Your change is saved separately and can be undone with Revert to default.


## 12. Xbox 360

Veil has native support for Xendroid-Plus. Install Xendroid-Plus, then add your Xbox 360 folder (folder name xbox360 or x360). Veil detects Xendroid-Plus automatically, sets it as the default for Xbox 360, and starts each game directly in it. ISO, ZAR, XEX and GOD packages are supported.

Xbox 360 games are often stored one game per folder with a generic file name, for example "Angry Birds Trilogy/DVD.iso". Veil uses the folder name as the title (section 4.4). Files such as DVD.dvd next to the ISO are ignored.

Other Xenia builds for Android can be added by hand:

1. Go to Settings > Emulators > Add a custom emulator.
2. Enter a name, for example Xenia.
3. Enter the Xenia build's package name. You can find it in Android's App info screen or with a package viewer app.
4. Enter xbox360 as the platform id.
5. Enter the activity that opens a game and the way the build expects the game: usually Data set to {rom_uri}, or an extra containing {rom_uri} or {rom_path}. Check the build's documentation for the exact names. You can also enter all of this as one am start command.
6. Save, then select it as the default emulator in Settings > Library > Manage platforms > Microsoft Xbox 360, or per game from the game page (Emulator).

The original Xbox has a console entry but no built-in emulator profile. Add a custom emulator for it the same way.


## 13. Android games

Veil can list games installed on your device next to your other consoles.

1. Choose Android at the end of the console row on the home screen, or Android games in the sidebar.
2. The first time, Veil shows the apps installed on your device. Apps that identify themselves as games are already selected. Select the ones you want and choose Add.
3. Veil returns to the home screen. Android now appears in the console row like any other console, and L1/R1 reach it.

To add more apps later, open Settings > Library > Manage platforms > Android Games > Add installed apps. Artwork for Android games comes from SteamGridDB and IGDB.


## 14. Artwork and game information (scraping)

Veil downloads box art, screenshots, logos, hero images and game information (description, genre, year, developer, publisher, players, rating) from online providers. Downloaded artwork is stored on the device, so it is only downloaded once.

14.1 Providers

Each provider needs its own credentials, entered in Settings > Scraper > Providers. Open a provider to enter its details and choose Save credentials; "Saved" confirms it.

- ScreenScraper. Needs developer credentials (developer ID and password, issued by ScreenScraper to app authors; they may be built into your copy of Veil). A free screenscraper.fr user account is optional and raises your daily limit. Supplies box art, screenshots, logos, fan art and game information. Looks games up by file name and size.
- SteamGridDB. Needs a free API key from steamgriddb.com. Supplies box art, hero images and logos. Does not supply screenshots or game information.
- IGDB. Needs a Twitch client ID and client secret (from dev.twitch.tv). Supplies box art, screenshots, artwork and game information.
- TheGamesDB. Needs an API key. Supplies box art, screenshots, fan art, logos and game information.

For screenshots (used by the Gallery theme and the game page), set up at least one of ScreenScraper, IGDB or TheGamesDB.

14.2 Provider order

The provider at the top is asked first. Providers lower in the list only fill in what is still missing. The default order is SteamGridDB, ScreenScraper, IGDB, TheGamesDB. To change it, drag the handle on a provider. With a controller, select the handle, press A, move with the D-pad, and press A again. Each provider can also be switched off.

14.3 Running a scrape

Settings > Scraper > Scrape:

- Auto-scrape new games. Scrapes games added by a folder scan, in the background.
- Scrape selected platforms. Choose which consoles to scrape, and whether to scrape only games missing artwork or to replace everything.
- Scrape missing artwork (all platforms). Scrapes games that have never been scraped, or are missing box art or a screenshot.
- Re-scrape entire library. Replaces existing information and artwork. Titles you changed yourself are kept.

Scrape missing artwork is also in the sidebar and on each console's settings page. A single game can be re-scraped from its page (Edit artwork). Scraping runs in the background with a notification, and can be cancelled from the home screen.

14.4 Region and language

Settings > Scraper > Preferred region & language sets the preferred box art region (US, EU, JP, World) and description language (EN, FR, DE, ES, IT, PT, JA). If a file name contains a region tag such as (USA) or (Europe), that region is used for that game.


## 15. Favorites, recently played, collections and hidden games

- Favorites. Press Y on a game, or use Favorite on its page. Favorites has its own entry in the sidebar.
- Recently Played. Games you start from Veil, newest first.
- Collections. Your own lists. Create them in Settings > Library > Collections, or from a game's page (Collections > New collection). Collections appear in the sidebar.
- Genres. After scraping, the sidebar lists genres to browse by.
- Hidden games. Hide a game from its page, or a whole console from its settings. Hidden games do not appear in lists or search. Settings > Library > Visibility > Show hidden games shows them again.


## 16. Deleting and restoring games

Delete on a game's page removes the game from Veil. Veil remembers the file so it does not come back on the next scan. The game file itself is never deleted.

To bring deleted games back, use Settings > Library > Restore removed games. They are added again on the next scan.


## 17. Backup and shareable configs

Settings > Backup & configs:

- Export library backup. Saves your consoles, folders, games, favorites, play history, collections, custom emulators and settings to one file. Artwork and passwords are not included.
- Restore library backup. Merges a backup into your current library.
- Export platform & emulator config. Saves console definitions and custom emulator profiles so you can share them.
- Import platform / emulator definitions. Loads a shared config file.


## 18. Using Veil as your home screen

Settings > Controls > Home screen > Use Veil as home screen adds Veil to Android's list of home apps and opens Android's home app settings so you can select it. Turn the switch off to remove it from the list.


## 19. In-app tips

Tips, just above Settings in the sidebar, is a guide inside the app. It covers the controls, adding games, folder layout (including every folder name Veil recognizes), setting up emulators, scraping and troubleshooting.


## 20. Troubleshooting

A game does not start.

- Check that the console's default emulator is installed (Settings > Emulators).
- For RetroArch and DraStic, give the emulator All files access in Android's settings.
- Try Ask Android (Open with...) from the game page (Emulator) to see whether another app can open the file.

A folder is not recognized during bulk import.

- Rename the folder to one of the names in section 4.1, or add it to the console by hand (section 5.2).

Games are missing from a console.

- Check the console's File extensions and Ignore patterns.
- Turn on Scan sub-folders if games are in sub-folders.
- Use Sync now.

A game shows the wrong name.

- Rename it with Edit info on the game page. Veil keeps your title from then on.

No artwork or no screenshots.

- Check that at least one provider has credentials saved and is switched on (Settings > Scraper).
- SteamGridDB has no screenshots. Add ScreenScraper, IGDB or TheGamesDB for screenshots.
- Run Scrape missing artwork.
- "No scraper is configured" means no provider has credentials yet.

A game appears twice.

- For multi-disc games, use an m3u playlist (section 4.5).
- Delete the extra entry from its page (section 16).

Buttons act the wrong way round.

- Use Settings > Controls > Swap A / B.


## 21. For developers

21.1 Building

Requirements: Android Studio with SDK Platform 37.1 installed, and JDK 17 or newer.

    ./gradlew :app:assembleDebug        build the debug APK
    ./gradlew :app:testDebugUnitTest    run the unit tests
    ./gradlew :app:installDebug         install on a connected device

The debug APK is written to app/build/outputs/apk/debug/app-debug.apk.

21.2 ScreenScraper developer credentials

ScreenScraper only accepts requests with developer credentials. To build them into the app, add them to local.properties (this file is not committed):

    screenscraper.devId=YOUR_DEV_ID
    screenscraper.devPassword=YOUR_DEV_PASSWORD

Credentials typed into Settings > Scraper take priority.

21.3 Technology

Kotlin, Jetpack Compose, Material 3, Room, DataStore, WorkManager, Coil 3 and OkHttp. The app uses MVVM with a small manual dependency container (di/AppContainer.kt). Minimum SDK 29.

21.4 Project layout

    domain/model      models: platform and emulator definitions, launch templates, display settings
    domain/usecase    bulk import (ROM root to consoles)
    data/catalog      loads assets/catalog/*.json and user-imported definitions
    data/db           Room database: platforms, ROM folders, games, custom emulators, collections, removed files
    data/prefs        app settings (DataStore)
    data/scan         folder scanner, title cleaning, library sync
    data/launch       intent building, am start parser, installed-app detection
    data/scrape       ScreenScraper, SteamGridDB, IGDB and TheGamesDB clients, and the engine that merges them
    data/work         background scan and scrape workers with progress notifications
    data/repo         repositories, local artwork storage, backup and import
    ui/theme          the four themes
    ui/library        home screens (default, Gallery, Minimal) and the game layouts
    ui/detail         the game page
    ui/shell          navigation, sidebar, routes, controller shortcuts
    ui/onboarding, ui/platforms, ui/settings, ui/tips

Large libraries: the game list loads a small projection of each game, sorting runs off the main thread, the scanner makes one query per folder instead of one per file, and database inserts are done in chunks.

21.5 Emulator profile format

Built-in profiles are in app/src/main/assets/catalog/players.json. Example:

    {
      "id": "myemu",
      "name": "MyEmu",
      "packages": ["com.example.myemu", "com.example.myemu.pro"],
      "platforms": ["snes", "gba"],
      "priority": 80,
      "notes": "Shown in the console's settings when this emulator is selected.",
      "launch": {
        "activity": "com.example.myemu.EmulationActivity",
        "action": "android.intent.action.VIEW",
        "data": "{rom_uri}",
        "extras": [
          { "key": "rom", "value": "{rom_uri}" },
          { "key": "fullscreen", "value": "true", "type": "BOOL" }
        ],
        "flags": ["NEW_TASK", "CLEAR_TASK"]
      }
    }

- packages: application IDs in order of preference.
- platforms: console ids from platforms.json, or "*" for any.
- priority: decides which installed emulator becomes a console's default.
- cores: optional map from console id to RetroArch core name, used by {core}.
- amCommand: optional am start argument string that replaces the launch fields.

Veil passes read/write URI permission with each launch. Android only applies these to an intent's data and ClipData, so every content URI Veil places in an extra is also attached as ClipData. This is what lets emulators that take the game in an extra (DuckStation, melonDS, Dolphin) open it.

21.6 Console definition format

Consoles are defined in app/src/main/assets/catalog/platforms.json. Each entry has an id, name, short name, manufacturer, year, category, file extensions, folder names (folderAliases), scraper ids (screenscraperId, tgdbId, igdbId), box aspect ratio and color. Definitions imported from a config file are stored in app storage and behave like built-in ones.

21.7 Tests

The unit tests cover title cleaning, folder-name matching, generic file names, the am start parser, launch placeholders and scraper helpers. A catalog test reads both JSON files, so a typo or an unknown console id fails the build's tests.

21.8 Debug option

Debug builds have Settings > About > Developer > Preview every Gallery console. It shows a card for every supported console in the Gallery theme, including consoles with no games, to check the layout. It does not exist in release builds.
