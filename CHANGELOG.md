# Changelog

Format follows [Keep a Changelog](https://keepachangelog.com/).

## [2.0.1] - 2026-12-29

### Fixed

- The real name of a nicked player was still in the name of their scoreboard
  team (`4Willow_KA`), where a modified client can read it, and their place in
  the list followed it. TAB now uses the nick for both, and for everything else
  you make of `%player%` in its configuration. When the nick ends, it is the
  real name again, also for somebody who joined with the nick.
- Without a `customtabname` in TAB's `groups.yml`, the tab list showed the real
  name of nicked players.
- Somebody who joined with a nick was shown with their own rank for up to half a
  second. It is one tick now.

## [2.0.0] - 2026-12-29

### Added

- The settings have names and descriptions in English and German in
  `/admin settings`.
- Says in the console what is wrong when TAB is older than version 6, or
  installed but not running because it does not support the server's
  Minecraft version - instead of a stack trace.

### Changed

- UniversalAdmin 2.0 and newer installs this version on its own over 1.x if
  `update.auto-download` is on. Older ones only announce it: run
  `/admin update` once.
- Built against TAB 6.3.0; runs with TAB 6.0.0 and newer.

### Fixed

- A `/tab reload` at the wrong moment could leave a nicked player with their
  own rank and name in the tab list until the nick changed.
- One player TAB could not update (while it reloads, or while the player
  leaves) kept everyone after them in the list from being updated, with a
  stack trace twice a second.
- Values set before such a problem are given back to TAB when the extension
  stops.

## [1.7.0] - 2026-10-28

### Added

- First release: TAB's tab list and name tags follow UniversalAdmin's nicks
  (an ordinary TAB group and the nick as name), vanish and staff mode
  (markers after the name). Settings `tab.nick-group`, `tab.vanish-marker`,
  `tab.staff-mode-marker` and `tab.markers-on-name-tags` in UniversalAdmin's
  `config.yml`.
- UniversalAdmin's update check covers it.
